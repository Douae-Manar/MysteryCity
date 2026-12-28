# Audit complet du backend Mystery City
$BASE = "http://localhost:8080/mysterycity/api"

Write-Host "=== AUDIT BACKEND MYSTERY CITY ===" -ForegroundColor Cyan

# 1. Health
Write-Host "`n[1] Health check..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/health" -Method Get
    Write-Host "✅ Health: $($r.status), DB: $($r.database), IA: $($r.ia)" -ForegroundColor Green
} catch {
    Write-Host "❌ Health FAILED" -ForegroundColor Red
}

# 2. Quiz categories
Write-Host "`n[2] Quiz categories..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/solo/quiz/categories" -Method Get
    Write-Host "✅ Categories: $($r.categories -join ', ')" -ForegroundColor Green
} catch {
    Write-Host "❌ Quiz categories FAILED" -ForegroundColor Red
}

# 3. Challenges
Write-Host "`n[3] Challenges (BIBLIOTHEQUE)..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/solo/challenges?location=BIBLIOTHEQUE" -Method Get
    Write-Host "✅ Challenges: $($r.challenges.Count) défis" -ForegroundColor Green
} catch {
    Write-Host "❌ Challenges FAILED" -ForegroundColor Red
}

# 4. Rooms endpoint
Write-Host "`n[4] Rooms endpoint..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/rooms/mine" -Method Get
    Write-Host "✅ Rooms/mine: OK" -ForegroundColor Green
} catch {
    if ($_.Exception.Response.StatusCode -eq 404) {
        Write-Host "✅ Rooms/mine: 404 (no_active_room - normal)" -ForegroundColor Green
    } else {
        Write-Host "❌ Rooms FAILED" -ForegroundColor Red
    }
}

# 5. Notifications
Write-Host "`n[5] Notifications..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/notifications/mine" -Method Get
    Write-Host "✅ Notifications: $($r.Count) notifications" -ForegroundColor Green
} catch {
    Write-Host "❌ Notifications FAILED" -ForegroundColor Red
}

# 6. Leaderboard
Write-Host "`n[6] Leaderboard..." -ForegroundColor Yellow
try {
    $r = Invoke-RestMethod -Uri "$BASE/leaderboard" -Method Get
    Write-Host "✅ Leaderboard: $($r.Count) entrées" -ForegroundColor Green
} catch {
    Write-Host "❌ Leaderboard FAILED" -ForegroundColor Red
}

Write-Host "`n=== FIN AUDIT BACKEND ===" -ForegroundColor Cyan
