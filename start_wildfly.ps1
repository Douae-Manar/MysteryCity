$wildflyBin = "C:\Users\HP\Downloads\wildfly-41.0.1.Final\wildfly-41.0.1.Final\bin"
$process = Start-Process -FilePath "$wildflyBin\standalone.bat" -WorkingDirectory $wildflyBin -WindowStyle Hidden -PassThru

Write-Host "WildFly démarré (PID: $($process.Id))" -ForegroundColor Green
Write-Host "Attente de 60 secondes pour le démarrage complet..." -ForegroundColor Yellow
Start-Sleep -Seconds 60

$health = Invoke-RestMethod -Uri "http://localhost:8080/mysterycity/api/health" -Method Get -ErrorAction SilentlyContinue
if ($health) {
    Write-Host "✅ Backend UP: $($health.status)" -ForegroundColor Green
} else {
    Write-Host "❌ Backend pas encore prêt, attends 30s de plus..." -ForegroundColor Red
    Start-Sleep -Seconds 30
    try {
        $health = Invoke-RestMethod -Uri "http://localhost:8080/mysterycity/api/health" -Method Get
        Write-Host "✅ Backend UP: $($health.status)" -ForegroundColor Green
    } catch {
        Write-Host "❌ Backend FAILED à démarrer" -ForegroundColor Red
    }
}
