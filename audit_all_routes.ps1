# Test complet de toutes les routes frontend
$BASE = "http://localhost:5173"

Write-Host "=== TEST ROUTES FRONTEND ===" -ForegroundColor Cyan

$routes = @(
    "/",
    "/login",
    "/register",
    "/city",
    "/solo/quiz",
    "/solo/memory",
    "/solo/enigmes",
    "/solo/arena",
    "/multi/TRAITOR",
    "/multi/ESCAPE_ROOM",
    "/join",
    "/leaderboard",
    "/notifications",
    "/settings",
    "/admin"
)

foreach ($route in $routes) {
    $url = "$BASE$route"
    try {
        $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5
        Write-Host "✅ $route : $($r.StatusCode)" -ForegroundColor Green
    } catch {
        if ($_.Exception.Response.StatusCode -eq 200) {
            Write-Host "✅ $route : 200" -ForegroundColor Green
        } else {
            Write-Host "❌ $route : $($_.Exception.Response.StatusCode)" -ForegroundColor Red
        }
    }
}

Write-Host "`n=== TEST API ENDPOINTS ===" -ForegroundColor Cyan

$apiBase = "http://localhost:8080/mysterycity/api"
$headers = @{"Origin" = "http://localhost:5173"}

# Login first
try {
    $body = @{ username = "audituser"; password = "Audit123!" } | ConvertTo-Json
    $login = Invoke-RestMethod -Uri "$apiBase/auth/login" -Method Post -Body $body -ContentType "application/json" -Headers $headers -SessionVariable session
    Write-Host "✅ Login : OK" -ForegroundColor Green
} catch {
    Write-Host "❌ Login FAILED" -ForegroundColor Red
    exit
}

# Test API endpoints
$apiEndpoints = @(
    "/solo/quiz/categories",
    "/solo/challenges?location=BIBLIOTHEQUE",
    "/solo/challenges?location=ARENE",
    "/rooms/mine",
    "/notifications/mine",
    "/leaderboard"
)

foreach ($endpoint in $apiEndpoints) {
    try {
        $r = Invoke-RestMethod -Uri "$apiBase$endpoint" -Method Get -WebSession $session -Headers $headers -ErrorAction Stop
        Write-Host "✅ $endpoint : OK" -ForegroundColor Green
    } catch {
        $status = $_.Exception.Response.StatusCode
        if ($status -eq 404) {
            Write-Host "⚠️  $endpoint : 404 (peut être normal)" -ForegroundColor Yellow
        } else {
            Write-Host "❌ $endpoint : $status" -ForegroundColor Red
        }
    }
}

Write-Host "`n=== FIN TEST ===" -ForegroundColor Cyan
