@echo off
echo ==================================================
echo Demarrage de Mystery City - MySQL + WildFly
echo ==================================================
echo.
echo [1/2] Demarrage de MySQL Community Server 26.10...
cd "C:\Program Files\MySQL\MySQL Server 26.10\bin"
start "MySQL Community Server" mysqld --datadir="C:\Users\HP\mysql_data" --port=3307 --console
timeout /t 3 /nobreak > nul
echo MySQL demarre sur port 3307...
echo.
echo [2/2] Demarrage de WildFly 41.0.1.Final...
cd "C:\Users\HP\Downloads\wildfly-41.0.1.Final\wildfly-41.0.1.Final\bin"
start "WildFly Server" standalone.bat
echo WildFly demarre...
echo.
echo ==================================================
echo Systeme ready !
echo Application: http://localhost:8080/mysterycity/
echo ==================================================
echo.
echo Ne fermez pas les fenetres MySQL et WildFly tant que vous utilisez l'application.
pause
