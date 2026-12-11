# test_ia_traitre.ps1 - Verifie les fonctions IA du Traitre en live.
# WS connecte AVANT le start pour capter secret_mission + phases + chat bots.
# Usage : powershell -ExecutionPolicy Bypass -File scripts/test_ia_traitre.ps1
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
function Connect-WS($code, $ck) {
    $ws = New-Object System.Net.WebSockets.ClientWebSocket
    $ws.Options.SetRequestHeader("Cookie", "JSESSIONID=$ck")
    $cts = New-Object Threading.CancellationTokenSource 5000
    $ws.ConnectAsync([Uri]"ws://localhost:8080/mystery-city/ws/rooms/$code", $cts.Token).Wait()
    return $ws
}

$s1 = New-User "a"
$c1 = Cookie $s1
Write-Host "user OK"

$room = Invoke-RestMethod -Method Post -Uri "$base/api/rooms" -ContentType "application/json" `
    -Body (@{ game = "TRAITOR"; maxPlayers = 6; fillWithBots = $true } | ConvertTo-Json) -WebSession $s1
$code = $room.code
Write-Host "room=$code"

# WS AVANT le start : capte secret_mission et tous les phase_started
$ws1 = Connect-WS $code $c1
Write-Host "ws connecte"

Start-Sleep -Seconds 5
$st = Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/start" -ContentType "application/json" -Body "{}" -WebSession $s1
Write-Host "start: $($st | ConvertTo-Json -Compress)"

$types = @{}
$echantillons = @()
$fin = (Get-Date).AddSeconds(160)
while ((Get-Date) -lt $fin) {
    $buf = New-Object byte[] 65536
    $seg = [ArraySegment[byte]]::new($buf)
    $cts = New-Object Threading.CancellationTokenSource 900
    try {
        $res = $ws1.ReceiveAsync($seg, $cts.Token).Result
        if ($res.MessageType -eq [System.Net.WebSockets.WebSocketMessageType]::Text) {
            $txt = [Text.Encoding]::UTF8.GetString($buf, 0, $res.Count)
            try {
                $j = $txt | ConvertFrom-Json
                $t = [string]$j.type
                if (-not $types.ContainsKey($t)) { $types[$t] = 0 }
                $types[$t]++
                if ($t -eq "secret_mission") { Write-Host ">>> SECRET_MISSION: $($j.text)" }
                if ($t -eq "phase_started") { Write-Host ">>> PHASE: $($j.phase) r$($j.round)" }
                if ($t -eq "chat" -and $echantillons.Count -lt 12) {
                    $echantillons += "$($j.pseudo): $($j.text)"
                }
            } catch { Write-Host ">>> JSON? $($txt.Substring(0, [Math]::Min(120, $txt.Length)))" }
        } elseif ($res.MessageType -eq [System.Net.WebSockets.WebSocketMessageType]::Close) {
            Write-Host ">>> WS CLOSE"
            break
        }
    } catch {}
}
Write-Host ""
Write-Host "===== Types de messages recus ====="
$types.GetEnumerator() | Sort-Object Name | ForEach-Object { Write-Host ("  {0} : {1}" -f $_.Key, $_.Value) }
Write-Host ""
Write-Host "===== Echantillons chat ====="
$echantillons | ForEach-Object { Write-Host "  $_" }
try { $ws1.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure, "done", [Threading.CancellationToken]::None).Wait() } catch {}
