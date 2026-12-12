# test-ws.ps1 — Tests WebSocket Mystery City (zone non couverte par Postman)
# Usage : powershell -ExecutionPolicy Bypass -File scripts/test-ws.ps1
# Couvre : /ws/rooms/{code} (auth cookie, room_state, rejet sans cookie)
#          /ws/leaderboard (connexion authentifiée)
# Prérequis : WildFly démarré, API sur http://localhost:8080/mysterycity

$ErrorActionPreference = "Continue"
$base = "http://localhost:8080/mysterycity"
$PASS = 0; $FAIL = 0

function Check($nom, $ok, $detail = "") {
    if ($ok) { $script:PASS++; Write-Output "PASS  $nom" }
    else     { $script:FAIL++; Write-Output "FAIL  $nom  $detail" }
}

# ---------- 1. Compte de test + session ----------
$stamp = Get-Date -Format "HHmmss"
$body = @{ username = "wstest$stamp"; email = "wstest$stamp@test.local"; password = "Test1234!" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" -ContentType "application/json" -Body $body -SessionVariable sess | Out-Null
$login = Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" `
    -Body (@{ username = "wstest$stamp"; password = "Test1234!" } | ConvertTo-Json) -WebSession $sess
Check "login REST" ($login.id -gt 0) "id=$($login.id)"

# Cookie JSESSIONID tel qu'envoyé par le navigateur (avec suffixe de route)
$uri = [Uri]$base
$jar = $sess.Cookies.GetCookies($uri)
$jsession = ($jar | Where-Object { $_.Name -eq "JSESSIONID" }).Value
Check "cookie JSESSIONID présent" ($null -ne $jsession) ""

# ---------- 2. Room de test ----------
$roomBody = @{ game = "ESCAPE_ROOM"; maxPlayers = 4; fillWithBots = $true } | ConvertTo-Json
$room = Invoke-RestMethod -Method Post -Uri "$base/api/rooms" -ContentType "application/json" -Body $roomBody -WebSession $sess
$code = $room.code
Check "création room" ($null -ne $code) "code=$code"

# ---------- 3. Helpers WebSocket ----------
function Connect-WS($path, $withCookie) {
    $ws = New-Object System.Net.WebSockets.ClientWebSocket
    if ($withCookie) { $ws.Options.SetRequestHeader("Cookie", "JSESSIONID=$jsession") }
    $cts = New-Object Threading.CancellationTokenSource 15000
    try {
        $ws.ConnectAsync([Uri]"ws://localhost:8080/mysterycity$path", $cts.Token).Wait()
        return $ws
    } catch {
        $e = $_.Exception
        while ($e.InnerException) { $e = $e.InnerException }
        Write-Host ("  [debug] Connect-WS $path : " + $e.GetType().Name + " " + $e.Message)
        return $null
    }
}

function Receive-WS($ws, $timeoutMs = 5000) {
    $buf = New-Object byte[] 65536
    $seg = [ArraySegment[byte]]::new($buf)
    $cts = New-Object Threading.CancellationTokenSource $timeoutMs
    try {
        $res = $ws.ReceiveAsync($seg, $cts.Token).Result
        if ($res.MessageType -eq [System.Net.WebSockets.WebSocketMessageType]::Close) { return "__CLOSE__" }
        return [Text.Encoding]::UTF8.GetString($buf, 0, $res.Count)
    } catch { return $null }
}

# ---------- 4. WS room SANS cookie → rejet ----------
$wsBad = Connect-WS "/ws/rooms/$code" $false
$msgBad = if ($wsBad) { Receive-WS $wsBad 4000 } else { $null }
$rejected = ($null -eq $wsBad) -or ($msgBad -match "non_authentifie") -or ($wsBad.State -ne "Open")
Check "WS room sans cookie rejeté" $rejected "msg=$msgBad state=$($wsBad.State)"
if ($wsBad -and $wsBad.State -eq "Open") { $wsBad.Dispose() }

# ---------- 5. WS room AVEC cookie → room_state ----------
$ws = Connect-WS "/ws/rooms/$code" $true
$msg = if ($ws) { Receive-WS $ws 6000 } else { $null }
$okState = ($null -ne $msg) -and ($msg -match '"type"\s*:\s*"room_state"') -and ($msg -match "`"code`":`"$code`"")
Check "WS room_state reçu (auth cookie)" $okState "msg=$($msg.Substring(0, [Math]::Min(120, $msg.Length)))"

# Envoi d'un message client→serveur (chat) — doit être acquitté ou diffusé
if ($ws -and $ws.State -eq "Open") {
    $chat = (@{ type = "chat"; message = "test ws" } | ConvertTo-Json -Compress)
    $bytes = [Text.Encoding]::UTF8.GetBytes($chat)
    $ws.SendAsync([ArraySegment[byte]]::new($bytes), [System.Net.WebSockets.WebSocketMessageType]::Text, $true, [Threading.CancellationToken]::None).Wait()
    $reply = Receive-WS $ws 4000
    Check "WS chat accepté" ($null -ne $reply) "reply=$reply"
    $ws.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure, "done", [Threading.CancellationToken]::None).Wait()
    $ws.Dispose()
}

# ---------- 6. WS leaderboard ----------
# NB : /ws/leaderboard n'envoie rien à la connexion (push seulement à chaque gain d'XP).
# On vérifie juste que le handshake est accepté — PAS de ReceiveAsync avec timeout
# (l'annulation avorte le socket .NET).
$wsLb = Connect-WS "/ws/leaderboard" $true
$lbState = if ($wsLb) { $wsLb.State.ToString() } else { "null" }
Check "WS leaderboard connecté" ($null -ne $wsLb -and $wsLb.State -eq "Open") "state=$lbState"
if ($wsLb -and $wsLb.State -eq "Open") {
    $wsLb.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure, "done", [Threading.CancellationToken]::None).Wait()
    $wsLb.Dispose()
}

# ---------- 7. Minutes/état REST (filet de secours /etat) ----------
$etat = Invoke-RestMethod -Method Get -Uri "$base/api/rooms/$code/etat" -WebSession $sess
Check "REST /etat cohérent avec room_state" ($etat.code -eq $code -and $etat.game -eq "ESCAPE_ROOM") ""

Write-Output "`n===== RÉSULTAT : $PASS PASS / $FAIL FAIL ====="
if ($FAIL -gt 0) { exit 1 } else { exit 0 }
