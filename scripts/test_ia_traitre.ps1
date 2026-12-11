# test_ia_traitre.ps1 - Verifie les fonctions IA du Traitre en live.
# Une seule ReceiveAsync bloquante par message (pas d'annulation = pas de mort du socket).
$ErrorActionPreference = "Continue"
$base = "http://localhost:8080/mystery-city"
$stamp = Get-Date -Format "HHmmss"

function New-User($tag) {
    $u = @{ username = "iatr$tag$stamp"; email = "iatr$tag$stamp@test.local"; password = "Test1234!" }
    $sv = "sess$tag"
    Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" -ContentType "application/json" `
        -Body ($u | ConvertTo-Json) -SessionVariable $sv | Out-Null
    Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" `
        -Body (@{ username = $u.username; password = $u.password } | ConvertTo-Json) -WebSession (Get-Variable $sv).Value | Out-Null
    return (Get-Variable $sv).Value
}
function Cookie($sess) {
    $jar = $sess.Cookies.GetCookies([Uri]$base)
    return ($jar | Where-Object { $_.Name -eq "JSESSIONID" }).Value
}

$s1 = New-User "a"
$c1 = Cookie $s1
$room = Invoke-RestMethod -Method Post -Uri "$base/api/rooms" -ContentType "application/json" `
    -Body (@{ game = "TRAITOR"; maxPlayers = 6; fillWithBots = $true } | ConvertTo-Json) -WebSession $s1
$code = $room.code
Write-Host "room=$code"

$ws = New-Object System.Net.WebSockets.ClientWebSocket
$ws.Options.SetRequestHeader("Cookie", "JSESSIONID=$c1")
$cts = New-Object Threading.CancellationTokenSource 5000
$ws.ConnectAsync([Uri]"ws://localhost:8080/mystery-city/ws/rooms/$code", $cts.Token).Wait()
Write-Host "ws connecte"

Start-Sleep -Seconds 3
$st = Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/start" -ContentType "application/json" -Body "{}" -WebSession $s1
Write-Host "start: $($st | ConvertTo-Json -Compress)"

$types = @{}
$echantillons = @()
$buf = New-Object byte[] 262144
$fin = (Get-Date).AddSeconds(155)
while ((Get-Date) -lt $fin -and $ws.State -eq 'Open') {
    $seg = [ArraySegment[byte]]::new($buf)
    $reste = [int]($fin - (Get-Date)).TotalMilliseconds
    if ($reste -le 0) { break }
    $cts2 = New-Object Threading.CancellationTokenSource ([Math]::Min($reste, 20000))
    try {
        $res = $ws.ReceiveAsync($seg, $cts2.Token).Result
        if ($res.MessageType -eq [System.Net.WebSockets.WebSocketMessageType]::Close) {
            Write-Host ">>> WS FERME: $($ws.CloseStatus) $($ws.CloseStatusDescription)"
            break
        }
        if ($res.MessageType -eq [System.Net.WebSockets.WebSocketMessageType]::Text) {
            $txt = [Text.Encoding]::UTF8.GetString($buf, 0, $res.Count)
            try {
                $j = $txt | ConvertFrom-Json
                $t = [string]$j.type
                if (-not $types.ContainsKey($t)) { $types[$t] = 0 }
                $types[$t]++
                if ($t -eq "secret_mission") { Write-Host ">>> SECRET_MISSION: $($j.text)" }
                if ($t -eq "phase_started") { Write-Host ">>> PHASE: $($j.phase) r$($j.round)" }
                if ($t -eq "chat" -and $echantillons.Count -lt 15) {
                    $echantillons += "$($j.pseudo): $($j.text)"
                }
                if ($t -eq "game_started") { Write-Host ">>> GAME_STARTED" }
            } catch { Write-Host ">>> JSON? $($txt.Substring(0, [Math]::Min(120, $txt.Length)))" }
        }
    } catch {
        # timeout receive : on continue (socket reste ouvert)
    }
}
Write-Host ""
Write-Host "===== Types de messages recus ====="
$types.GetEnumerator() | Sort-Object Name | ForEach-Object { Write-Host ("  {0} : {1}" -f $_.Key, $_.Value) }
Write-Host ""
Write-Host "===== Echantillons chat ====="
$echantillons | ForEach-Object { Write-Host "  $_" }
try { $ws.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure, "done", [Threading.CancellationToken]::None).Wait() } catch {}
