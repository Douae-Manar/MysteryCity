# Audit backend avec authentification
$BASE = "http://localhost:8080/mysterycity/api"

Write-Host "=== AUDIT BACKEND AVEC AUTH ===" -ForegroundColor Cyan

# 1. Register user
Write-Host "`n[1] Register test user..." -ForegroundColor Yellow
try {
    $body = @{
        username = "audituser"
        email = "audit@test.com"
        password = "Audit123!"
    } | ConvertTo-Json
    $headers = @{"Origin" = "http://localhost:5173"}
    $r = Invoke-RestMethod -Uri "$BASE/auth/register" -Method Post -Body $body -ContentType "application/json" -Headers $headers
    Write-Host "✅ Register: OK" -ForegroundColor Green
} catch {
    if ($_.Exception.Response.StatusCode -eq 409) {
        Write-Host "✅ Register: 409 (user exists - OK)" -ForegroundColor Green
    } else {
        Write-Host "❌ Register FAILED: $($_.Exception.Message)" -ForegroundColor Red
    }
}

# 2. Login
Write-Host "`n[2] Login test user..." -ForegroundColor Yellow
try {
    $body = @{
        username = "audituser"
        password = "Audit123!"
    } | ConvertTo-Json
    $headers = @{"Origin" = "http://localhost:5173"}
    $r = Invoke-RestMethod -Uri "$BASE/auth/login" -Method Post -Body $body -ContentType "application/json" -Headers $headers -SessionVariable session
    Write-Host "✅ Login: OK (user: $($r.username))" -ForegroundColor Green
} catch {
    Write-Host "❌ Login FAILED: $($_.Exception.Message)" -ForegroundColor Red
    exit
}

$headers = @{"Origin" = "http://localhost:5173"}

# 3. Quiz categories (auth)
Write-Host "`n[3] Quiz categories (auth)..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/solo/quiz/categories" -Method Get -WebSession $session -Headers $headers
    Write-Host "✅ Categories: $($r.categories -join ', ')" -ForegroundColor Green
} catch {
    Write-Host "❌ Quiz categories FAILED: $($_.Exception.Message)" -ForegroundColor Red
}

# 4. Challenges (auth)
Write-Host "`n[4] Challenges (auth)..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/solo/challenges?location=BIBLIOTHEQUE" -Method Get -WebSession $session -Headers $headers
    Write-Host "✅ Challenges: $($r.challenges.Count) défis" -ForegroundColor Green
} catch {
    Write-Host "❌ Challenges FAILED: $($_.Exception.Message)" -ForegroundColor Red
}

# 5. Rooms (auth)
Write-Host "`n[5] Rooms/mine (auth)..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/rooms/mine" -Method Get -WebSession $session -Headers $headers
    Write-Host "✅ Rooms/mine: OK" -ForegroundColor Green
} catch {
    if ($_.Exception.Response.StatusCode -eq 404) {
        Write-Host "✅ Rooms/mine: 404 (no_active_room - normal)" -ForegroundColor Green
    } else {
        Write-Host "❌ Rooms FAILED: $($_.Exception.Message)" -ForegroundColor Red
    }
}

# 6. Notifications (auth)
Write-Host "`n[6] Notifications (auth)..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/notifications/mine" -Method Get -WebSession $session -Headers $headers
    Write-Host "✅ Notifications: $($r.Count) notifications" -ForegroundColor Green
} catch {
    Write-Host "❌ Notifications FAILED: $($_.Exception.Message)" -ForegroundColor Red
}

# 7. Leaderboard (auth)
Write-Host "`n[7] Leaderboard (auth)..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/leaderboard" -Method Get -WebSession $session -Headers $headers
    Write-Host "✅ Leaderboard: $($r.Count) entrées" -ForegroundColor Green
} catch {
    Write-Host "❌ Leaderboard FAILED: $($_.Exception.Message)" -ForegroundColor Red
}

# 8. Create room (auth)
Write-Host "`n[8] Create room (auth)..." -ForegroundColor Yellow
try {
    $body = @{
        game = "TRAITOR"
        maxPlayers = 6
        debateSeconds = 90
        fillWithBots = $false
    } | ConvertTo-Json
    $r = Invoke-RestMethod -Uri "$BASE/rooms" -Method Post -Body $body -ContentType "application/json" -WebSession $session -Headers $headers
    Write-Host "✅ Create room: code=$($r.code) sessionCode=$($r.sessionCode)" -ForegroundColor Green
    Write-Host "   Full response: $($r | ConvertTo-Json -Depth 2)" -ForegroundColor Gray
} catch {
    Write-Host "❌ Create room FAILED: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host "`n=== FIN AUDIT BACKEND ===" -ForegroundColor Cyan
