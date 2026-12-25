@echo off
echo === Lancement Mystery City (Backend nouveau + Frontend nouveau) ===
echo.
echo [1/3] Compilation du backend...
cd C:\Users\HP\Music\jury\MysteryCity-feature-akouhan-backend\MysteryCity-feature-akouhan-backend
call mvnw.cmd clean package -DskipTests
echo.
echo [2/3] Copie du WAR dans WildFly...
copy target\mysterycity.war C:\Users\HP\Downloads\wildfly-41.0.1.Final\wildfly-41.0.1.Final\standalone\deployments\mysterycity.war
echo.
echo [3/3] Lancement de WildFly...
start "WildFly" C:\Users\HP\Downloads\wildfly-41.0.1.Final\wildfly-41.0.1.Final\bin\standalone.bat
echo.
echo Attente 30 secondes pour WildFly...
timeout /t 30 /nobreak
echo.
echo Lancement du frontend...
cd C:\Users\HP\Music\jury\MysteryCity-feature-manar-frontend\MysteryCity-feature-manar-frontend\frontend
start "Frontend" cmd /c "npm install && npm run dev"
echo.
echo === Backend: http://localhost:8080/mysterycity/api/health ===
echo === Frontend: http://localhost:5173 ===
echo.
pause
