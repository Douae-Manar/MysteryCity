# test-ws-spectateur-simple.ps1 — Vérifie le chat spectateur avec exclusion forcée en BDD
# Plus rapide : on crée une room, on force un joueur en EXCLUDED via UPDATE SQL,
# puis on teste que son chat devient "spectator_chat" (vu par lui seul).
# Usage : powershell -ExecutionPolicy Bypass -File scripts/test-ws-spectateur-simple.ps1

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

function Send-WS($ws, $json) {
    $bytes = [Text.Encoding]::UTF8.GetBytes($json)
    $ws.SendAsync([ArraySegment[byte]]::new($bytes), [System.Net.WebSockets.WebSocketMessageType]::Text, $true, [Threading.CancellationToken]::None).Wait()
}

# ---------- 1. Six joueurs ----------
$stamp = Get-Date -Format "HHmmss"
$users = @()
for ($i = 0; $i -lt 6; $i++) {
    $u = "spec${i}$stamp"
    Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" -ContentType "application/json" `
        -Body (@{ username = $u; email = "$u@t.l"; password = "Test1234!" } | ConvertTo-Json) -SessionVariable sess | Out-Null
    Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" `
        -Body (@{ username = $u; password = "Test1234!" } | ConvertTo-Json) -WebSession $sess | Out-Null
    $jar = $sess.Cookies.GetCookies([Uri]$base) | Where-Object { $_.Name -eq "JSESSIONID" }
    $users += [pscustomobject]@{ name = $u; sess = $sess; ck = $jar.Value }
}
Check "6 joueurs connectés" ($users.Count -eq 6 -and $users[0].ck)

# ---------- 2. Room Traître + WS ----------
$room = Invoke-RestMethod -Method Post -Uri "$base/api/rooms" -ContentType "application/json" `
    -Body (@{ game = "TRAITOR"; maxPlayers = 10; fillWithBots = $false } | ConvertTo-Json) -WebSession $users[0].sess
$code = $room.code
Check "room Traître créée" ($null -ne $code)

for ($i = 1; $i -lt 6; $i++) {
    Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/join" -ContentType "application/json" -Body '{}' -WebSession $users[$i].sess | Out-Null
}

# On connecte seulement 2 WS (exclu + vivant) pour tester la diffusion sélective
$ws = @()
$ws += ,(Connect-WS "/ws/rooms/$code" $users[0].ck)
$ws += ,(Connect-WS "/ws/rooms/$code" $users[1].ck)
Check "2 WS connectés (exclu + vivant)" (@($ws | Where-Object { $_ -and $_.State -eq "Open" }).Count -eq 2)

# Tous ready + start pour activer le moteur de phases (rafraîchit room_state)
foreach ($u in $users) {
    Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/ready" -ContentType "application/json" -Body '{"ready":true}' -WebSession $u.sess | Out-Null
}
Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/start" -ContentType "application/json" -Body '{}' -WebSession $users[0].sess | Out-Null
"Partie démarrée"

# ---------- 3. Forcer le joueur 0 en EXCLUDED en BDD ----------
$userId0 = (Invoke-RestMethod -Method Get -Uri "$base/api/me" -WebSession $users[0].sess).id
$sessionId = & "C:\Program Files\MySQL\MySQL Server 26.10\bin\mysql.exe" -uroot -proot123 mysterycity -sN -e "SELECT id FROM game_sessions WHERE sessionCode='$code' ORDER BY id DESC LIMIT 1;" 2>$null
& "C:\Program Files\MySQL\MySQL Server 26.10\bin\mysql.exe" -uroot -proot123 mysterycity -e "UPDATE session_players SET status='EXCLUDED', excluded_round=1 WHERE player_id=$userId0 AND session_id=$sessionId;" 2>$null | Out-Null
"Joueur 0 forcé EXCLUDED en BDD (userId=$userId0, sessionId=$sessionId)"

# ---------- 4. Vérifier que le joueur 0 voit EXCLUDED dans room_state ----------
Start-Sleep -Milliseconds 800
$msg0 = Receive-WS $ws[0] 4000
$msg1 = Receive-WS $ws[1] 4000
Check "joueur 0 reçoit room_state" ($null -ne $msg0 -and $msg0 -match 'room_state')
$state0 = $msg0 | ConvertFrom-Json
$st0 = $state0.players | Where-Object { $_.userId -eq $userId0 } | Select-Object -First 1
Check "joueur 0 marqué EXCLUDED dans room_state" ($st0.status -eq "EXCLUDED") "status=$($st0.status)"

# ---------- 5. Joueur 0 (exclu) envoie un chat ----------
$marqueur = "spec-$stamp"
Send-WS $ws[0] (@{ type = "chat"; text = $marqueur } | ConvertTo-Json -Compress)
Start-Sleep -Milliseconds 500
$msgSpec0 = Receive-WS $ws[0] 3000
$msgSpec1 = Receive-WS $ws[1] 3000
Check "exclu reçoit spectator_chat" ($null -ne $msgSpec0 -and $msgSpec0 -match 'spectator_chat' -and $msgSpec0 -match $marqueur)
Check "joueur vivant ne reçoit PAS spectator_chat" ($null -eq $msgSpec1 -or $msgSpec1 -notmatch 'spectator_chat')

# ---------- 6. Joueur 1 (vivant) envoie un chat public ----------
$marqueurPub = "pub-$stamp"
Send-WS $ws[1] (@{ type = "chat"; text = $marqueurPub } | ConvertTo-Json -Compress)
Start-Sleep -Milliseconds 500
$msgPub0 = Receive-WS $ws[0] 3000
$msgPub1 = Receive-WS $ws[1] 3000
Check "exclu reçoit le chat public" ($null -ne $msgPub0 -and $msgPub0 -match 'chat' -and $msgPub0 -match $marqueurPub)
Check "joueur vivant reçoit son chat public" ($null -ne $msgPub1 -and $msgPub1 -match 'chat' -and $msgPub1 -match $marqueurPub)

foreach ($w in $ws) { if ($w -and $w.State -eq "Open") { try { $w.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure,"done",[Threading.CancellationToken]::None).Wait() } catch {} ; $w.Dispose() } }

Write-Output "`n===== RÉSULTAT : $PASS PASS / $FAIL FAIL ====="
if ($FAIL -gt 0) { exit 1 } else { exit 0 }
