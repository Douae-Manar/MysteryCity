# test-ws-avance.ps1 — Vérifie WS notifications push + historique chat + invitation
# Usage : powershell -ExecutionPolicy Bypass -File scripts/test-ws-avance.ps1

$ErrorActionPreference = "Continue"
$base = "http://localhost:8080/mystery-city"
$PASS = 0; $FAIL = 0

function Check($nom, $ok, $detail = "") {
    if ($ok) { $script:PASS++; Write-Output "PASS  $nom" }
    else     { $script:FAIL++; Write-Output "FAIL  $nom  $detail" }
}

function Connect-WS($path, $jsession) {
    $ws = New-Object System.Net.WebSockets.ClientWebSocket
    if ($jsession) { $ws.Options.SetRequestHeader("Cookie", "JSESSIONID=$jsession") }
    $cts = New-Object Threading.CancellationTokenSource 6000
    try {
        $ws.ConnectAsync([Uri]"ws://localhost:8080/mystery-city$path", $cts.Token).Wait()
        return $ws
    } catch { return $null }
}

function Receive-WS($ws, $timeoutMs = 6000) {
    $buf = New-Object byte[] 65536
    $seg = [ArraySegment[byte]]::new($buf)
    $cts = New-Object Threading.CancellationTokenSource $timeoutMs
    try {
        $res = $ws.ReceiveAsync($seg, $cts.Token).Result
        if ($res.MessageType -eq [System.Net.WebSockets.WebSocketMessageType]::Close) { return "__CLOSE__" }
        return [Text.Encoding]::UTF8.GetString($buf, 0, $res.Count)
    } catch { return $null }
}

function Send-WS($ws, $json) {
    $bytes = [Text.Encoding]::UTF8.GetBytes($json)
    $ws.SendAsync([ArraySegment[byte]]::new($bytes), [System.Net.WebSockets.WebSocketMessageType]::Text, $true, [Threading.CancellationToken]::None).Wait()
}

# ---------- 1. Deux joueurs ----------
$stamp = Get-Date -Format "HHmmss"
$hoteBody = @{ username = "hote$stamp"; email = "hote$stamp@test.local"; password = "Test1234!" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" -ContentType "application/json" -Body $hoteBody -SessionVariable sessH | Out-Null
Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" `
    -Body (@{ username = "hote$stamp"; password = "Test1234!" } | ConvertTo-Json) -WebSession $sessH | Out-Null
$hote = Invoke-RestMethod -Method Get -Uri "$base/api/me" -WebSession $sessH

$inviteBody = @{ username = "invite$stamp"; email = "invite$stamp@test.local"; password = "Test1234!" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" -ContentType "application/json" -Body $inviteBody -SessionVariable sessI | Out-Null
$invite = Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" `
    -Body (@{ username = "invite$stamp"; password = "Test1234!" } | ConvertTo-Json) -WebSession $sessI

$jarH = $sessH.Cookies.GetCookies([Uri]$base) | Where-Object { $_.Name -eq "JSESSIONID" }
$jarI = $sessI.Cookies.GetCookies([Uri]$base) | Where-Object { $_.Name -eq "JSESSIONID" }
$ckH = $jarH.Value; $ckI = $jarI.Value
Check "sessions hote+invite" ($ckH -and $ckI -and $invite.id -gt 0)

# ---------- 2. L'invité connecte son WS notifications AVANT l'invitation ----------
$wsNotif = Connect-WS "/ws/notifications/$($invite.id)" $ckI
Check "WS notifications connecté" ($null -ne $wsNotif -and $wsNotif.State -eq "Open")

# ---------- 3. Hôte crée room + invite ----------
$room = Invoke-RestMethod -Method Post -Uri "$base/api/rooms" -ContentType "application/json" `
    -Body (@{ game = "ESCAPE_ROOM"; maxPlayers = 4; fillWithBots = $true } | ConvertTo-Json) -WebSession $sessH
$code = $room.code
Check "room créée" ($null -ne $code) "code=$code"

$inv = Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/invite" -ContentType "application/json" `
    -Body (@{ userId = $invite.id } | ConvertTo-Json) -WebSession $sessH
Check "invitation envoyée" ($inv -ne $null) "resp=$($inv | ConvertTo-Json -Compress)"

# ---------- 4. Push WS notification reçu par l'invité ----------
$notifMsg = Receive-WS $wsNotif 8000
$notifOk = ($null -ne $notifMsg) -and ($notifMsg -match '"type"\s*:\s*"notification"')
Check "push WS notification reçu" $notifOk "msg=$($notifMsg.Substring(0,[Math]::Min(150,$notifMsg.Length)))"
if ($wsNotif -and $wsNotif.State -eq "Open") { $wsNotif.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure,"done",[Threading.CancellationToken]::None).Wait(); $wsNotif.Dispose() }

# REST fallback : la notif doit aussi être en base
$notifs = Invoke-RestMethod -Method Get -Uri "$base/api/notifications" -WebSession $sessI
$nbGameInv = @($notifs | Where-Object { $_.type -eq "GAME_INVITATION" }).Count
Check "notification GAME_INVITATION en REST" ($nbGameInv -ge 1) "count=$nbGameInv"

# ---------- 5. Historique chat : envoi → déconnexion → reconnexion ----------
# L'invité rejoint la room et reste connecté : l'historique n'est purgé
# que quand le DERNIER joueur WS quitte (comportement voulu).
Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/join" -ContentType "application/json" -Body '{}' -WebSession $sessI | Out-Null
$wsKeep = Connect-WS "/ws/rooms/$code" $ckI
$keepState = Receive-WS $wsKeep 8000
Check "invité connecté en room (room_state)" ($null -ne $keepState -and $keepState -match 'room_state')

$ws1 = Connect-WS "/ws/rooms/$code" $ckH
$msg1 = Receive-WS $ws1 6000   # room_state initial
Check "room_state initial" ($null -ne $msg1 -and $msg1 -match 'room_state')
Send-WS $ws1 (@{ type = "chat"; text = "historique-test-123" } | ConvertTo-Json -Compress)
$diffuse = Receive-WS $ws1 5000   # le chat diffusé (écho ou broadcast)
$ws1.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure,"done",[Threading.CancellationToken]::None).Wait()
$ws1.Dispose()
Check "chat envoyé avant déco" ($null -ne $diffuse)

Start-Sleep -Milliseconds 500
$ws2 = Connect-WS "/ws/rooms/$code" $ckH
$msg2 = Receive-WS $ws2 8000   # room_state avec messages
$histOk = ($null -ne $msg2) -and ($msg2 -match 'messages') -and ($msg2 -match 'historique-test-123')
Check "historique chat restauré (room_state.messages)" $histOk "msg=$($msg2.Substring(0,[Math]::Min(200,$msg2.Length)))"
if ($ws2 -and $ws2.State -eq "Open") { try { $ws2.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure,"done",[Threading.CancellationToken]::None).Wait() } catch {} ; $ws2.Dispose() }
if ($wsKeep -and $wsKeep.State -eq "Open") { try { $wsKeep.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure,"done",[Threading.CancellationToken]::None).Wait() } catch {} ; $wsKeep.Dispose() }

Write-Output "`n===== RÉSULTAT : $PASS PASS / $FAIL FAIL ====="
if ($FAIL -gt 0) { exit 1 } else { exit 0 }
