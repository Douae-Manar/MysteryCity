# test-ws-spectateur.ps1 — Vérifie le chat spectateur des joueurs exclus (D.7)
# 1. Règles admin raccourcies → 2. Partie Traître 6 joueurs → 3. Vote → exclu
# 4. L'exclu envoie un chat → reçu en "spectator_chat" par lui seul
# 5. Les joueurs vivants ne reçoivent PAS le spectator_chat mais le spectateur
#    reçoit toujours le chat public
# Usage : powershell -ExecutionPolicy Bypass -File scripts/test-ws-spectateur.ps1

$ErrorActionPreference = "Continue"
$base = "http://localhost:8080/mystery-city"
$PASS = 0; $FAIL = 0
$N = 6   # Traître : 6 joueurs minimum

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

# ---------- 0. Règles raccourcies (admin) ----------
$sA = New-Object Microsoft.PowerShell.Commands.WebRequestSession
Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" `
    -Body (@{ username = "adm1797042901581"; password = "Test1234!" } | ConvertTo-Json) -WebSession $sA | Out-Null
$regles = @{ duree_instructions = 3; duree_role_reveal = 2; duree_investigation = 2;
             duree_debat = 5; duree_vote = 20; duree_resultat = 3 } | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "$base/api/admin/regles" -ContentType "application/json" -Body $regles -WebSession $sA | Out-Null
"Règles de test appliquées (phases courtes)"

# ---------- 1. Six joueurs ----------
$stamp = Get-Date -Format "HHmmss"
$users = @()
for ($i = 0; $i -lt $N; $i++) {
    $u = "sp${i}$stamp"
    try {
        Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" -ContentType "application/json" `
            -Body (@{ username = $u; email = "$u@t.l"; password = "Test1234!" } | ConvertTo-Json) -SessionVariable sess | Out-Null
        Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" `
            -Body (@{ username = $u; password = "Test1234!" } | ConvertTo-Json) -WebSession $sess | Out-Null
        $jar = $sess.Cookies.GetCookies([Uri]$base) | Where-Object { $_.Name -eq "JSESSIONID" }
        $users += [pscustomobject]@{ name = $u; sess = $sess; ck = $jar.Value }
    } catch { Write-Output "  [debug] user $i ($u) : $($_.Exception.Message)" }
}
Check "$N joueurs connectés" ($users.Count -eq $N -and $users[0].ck)

# ---------- 2. Room Traître + WS ----------
$room = Invoke-RestMethod -Method Post -Uri "$base/api/rooms" -ContentType "application/json" `
    -Body (@{ game = "TRAITOR"; maxPlayers = 10; fillWithBots = $false } | ConvertTo-Json) -WebSession $users[0].sess
$code = $room.code
Check "room Traître créée" ($null -ne $code) "code=$code"

for ($i = 1; $i -lt $N; $i++) {
    Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/join" -ContentType "application/json" -Body '{}' -WebSession $users[$i].sess | Out-Null
}

$ws = @()
foreach ($u in $users) { $ws += ,(Connect-WS "/ws/rooms/$code" $u.ck) }
Check "$N WS connectés" (@($ws | Where-Object { $_ -and $_.State -eq "Open" }).Count -eq $N)

foreach ($u in $users) {
    Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/ready" -ContentType "application/json" -Body '{"ready":true}' -WebSession $u.sess | Out-Null
}
Invoke-RestMethod -Method Post -Uri "$base/api/rooms/$code/start" -ContentType "application/json" -Body '{}' -WebSession $users[0].sess | Out-Null

# ---------- 3. Collecte des messages + attente phase VOTE ----------
$boite = @{}
for ($i = 0; $i -lt $N; $i++) { $boite[$i] = [System.Collections.ArrayList]::new() }

function Pomper($idx, $dureeMs) {
    $fin = (Get-Date).AddMilliseconds($dureeMs)
    while ((Get-Date) -lt $fin) {
        $reste = [int]($fin - (Get-Date)).TotalMilliseconds
        if ($reste -le 0) { break }
        $m = Receive-WS $ws[$idx] ([Math]::Min(800, $reste))
        if ($null -ne $m -and $m -ne "__CLOSE__") {
            try { [void]$boite[$idx].Add(($m | ConvertFrom-Json)) } catch {}
        }
    }
}

function CherchePhase($nomPhase) {
    for ($i = 0; $i -lt $N; $i++) {
        $trouve = $boite[$i] | Where-Object { $_.type -eq "phase_started" -and $_.phase -eq $nomPhase } | Select-Object -First 1
        if ($trouve) { return $trouve }
    }
    return $null
}

$phaseVote = $null
$sw = [Diagnostics.Stopwatch]::StartNew()
while ($sw.Elapsed.TotalSeconds -lt 90 -and -not $phaseVote) {
    for ($i = 0; $i -lt $N; $i++) { Pomper $i 250 }
    $phaseVote = CherchePhase "VOTE"
}
Check "phase VOTE atteinte" ($null -ne $phaseVote) "attente=$([int]$sw.Elapsed.TotalSeconds)s"

# ---------- 4. Tous votent contre le joueur B (index 1) ----------
$dernierEtat = $boite[0] | Where-Object { $_.type -eq "room_state" } | Select-Object -Last 1
$mapUserPlayer = @{}
foreach ($p in $dernierEtat.players) { $mapUserPlayer[[string]$p.userId] = $p.playerId }
$me = @{}
foreach ($u in $users) { $me[$u.name] = (Invoke-RestMethod -Method Get -Uri "$base/api/me" -WebSession $u.sess).id }
$cibleB = $mapUserPlayer[[string]$me[$users[1].name]]
$cibleC = $mapUserPlayer[[string]$me[$users[2].name]]
for ($i = 0; $i -lt $N; $i++) {
    $cible = if ($i -eq 1) { $cibleC } else { $cibleB }   # B vote C (pas d'auto-vote)
    Send-WS $ws[$i] (@{ type = "vote"; targetId = $cible } | ConvertTo-Json -Compress)
}
"Votes envoyés (cible B = $cibleB)"

# ---------- 5. Attente vote_result → B exclu ----------
$voteResult = $null
$sw.Restart()
while ($sw.Elapsed.TotalSeconds -lt 40 -and -not $voteResult) {
    for ($i = 0; $i -lt $N; $i++) { Pomper $i 250 }
    for ($i = 0; $i -lt $N; $i++) {
        $voteResult = $boite[$i] | Where-Object { $_.type -eq "vote_result" } | Select-Object -First 1
        if ($voteResult) { break }
    }
}
Check "vote_result reçu" ($null -ne $voteResult) "detail=$($voteResult | ConvertTo-Json -Compress)"

Start-Sleep -Milliseconds 800
for ($i = 0; $i -lt $N; $i++) { Pomper $i 400 }
$etatApres = $boite[0] | Where-Object { $_.type -eq "room_state" } | Select-Object -Last 1
$stB = $etatApres.players | Where-Object { $_.playerId -eq $cibleB } | Select-Object -First 1
Check "B marqué EXCLUDED (reste spectateur)" ($stB.status -eq "EXCLUDED") "status=$($stB.status)"

# ---------- 6. B (spectateur) envoie un chat ----------
$marqueur = "spec-$stamp"
Send-WS $ws[1] (@{ type = "chat"; text = $marqueur } | ConvertTo-Json -Compress)
Start-Sleep -Milliseconds 500
for ($i = 0; $i -lt $N; $i++) { Pomper $i 1200 }

$specB = $boite[1] | Where-Object { $_.type -eq "spectator_chat" -and $_.text -eq $marqueur } | Select-Object -First 1
Check "exclu reçoit son spectator_chat" ($null -ne $specB)
$fuites = 0
for ($i = 0; $i -lt $N; $i++) {
    if ($i -eq 1) { continue }
    if ($boite[$i] | Where-Object { $_.type -eq "spectator_chat" }) { $fuites++ }
}
Check "aucun joueur vivant ne reçoit spectator_chat" ($fuites -eq 0) "fuites=$fuites"

# ---------- 7. Le spectateur voit toujours le chat public ----------
# On attend un NOUVEAU phase_started DEBATE (le 1er a déjà eu lieu au round 1)
function CompterPhase($nomPhase) {
    $nb = 0
    for ($i = 0; $i -lt $N; $i++) {
        $nb += @($boite[$i] | Where-Object { $_.type -eq "phase_started" -and $_.phase -eq $nomPhase }).Count
    }
    return $nb
}
$debatAvant = CompterPhase "DEBATE"
$phaseDebat = $null
$sw.Restart()
while ($sw.Elapsed.TotalSeconds -lt 45 -and -not $phaseDebat) {
    for ($i = 0; $i -lt $N; $i++) { Pomper $i 250 }
    if ((CompterPhase "DEBATE") -gt $debatAvant) { $phaseDebat = $true }
}
Check "phase DEBATE suivante atteinte" $phaseDebat
if ($phaseDebat) {
    $marqueurPub = "pub-$stamp"
    Send-WS $ws[0] (@{ type = "chat"; text = $marqueurPub } | ConvertTo-Json -Compress)
    Start-Sleep -Milliseconds 500
    for ($i = 0; $i -lt $N; $i++) { Pomper $i 1200 }
    $chatPubB = $boite[1] | Where-Object { $_.type -eq "chat" -and $_.text -eq $marqueurPub } | Select-Object -First 1
    Check "spectateur B reçoit le chat public" ($null -ne $chatPubB)
}

# ---------- 8. Restauration des règles ----------
$defauts = @{ duree_instructions = 20; duree_role_reveal = 10; duree_investigation = 15;
              duree_debat = 60; duree_vote = 30; duree_resultat = 10 } | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "$base/api/admin/regles" -ContentType "application/json" -Body $defauts -WebSession $sA | Out-Null
"Règles restaurées"

foreach ($w in $ws) { if ($w -and $w.State -eq "Open") { try { $w.CloseAsync([System.Net.WebSockets.WebSocketCloseStatus]::NormalClosure,"done",[Threading.CancellationToken]::None).Wait() } catch {} ; $w.Dispose() } }

Write-Output "`n===== RÉSULTAT : $PASS PASS / $FAIL FAIL ====="
if ($FAIL -gt 0) { exit 1 } else { exit 0 }
