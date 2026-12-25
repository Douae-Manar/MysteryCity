@echo off
echo === Lancement complet de Mystery City (Backend + Frontend) ===
echo.
echo Backend (WildFly + MySQL) se lance en premier...
start "WildFly Backend" cmd /c start_wildfly.bat
echo.
echo Attente 30 secondes pour que WildFly demarre...
timeout /t 30 /nobreak
echo.
echo Frontend (Vite) se lance maintenant...
start "Frontend Vite" cmd /c start_frontend.bat
echo.
echo === Backend: http://localhost:8080/mysterycity/api/health ===
echo === Frontend: http://localhost:5173 ===
echo.
echo Appuyez sur une touche pour fermer...
pause
