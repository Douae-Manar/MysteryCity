@echo off
setlocal enabledelayedexpansion
REM ============================================================================
REM start_all.bat — Demarre MySQL (port 3306) + WildFly pour Mystery City
REM ============================================================================
echo ==================================================
echo Demarrage de Mystery City - MySQL + WildFly
echo ==================================================
echo.

REM [1/2] MySQL sur le port 3306 (service ou mysqld)
call "%~dp0start_mysql.bat"
if %errorlevel% neq 0 (
    echo [ERREUR] MySQL n'a pas pu demarrer. Arret.
    pause
    exit /b 1
)
echo.

REM [2/2] WildFly
if not exist "C:\Users\HP\Downloads\wildfly-41.0.1.Final\wildfly-41.0.1.Final\bin\standalone.bat" (
    echo [ERREUR] WildFly introuvable dans Downloads\wildfly-41.0.1.Final
    echo Modifiez le chemin WILDFLY_BIN dans ce script.
    pause
    exit /b 1
)
echo [2/2] Demarrage de WildFly 41.0.1.Final...
start "WildFly Server" "C:\Users\HP\Downloads\wildfly-41.0.1.Final\wildfly-41.0.1.Final\bin\standalone.bat"
echo WildFly demarre...
echo.
echo ==================================================
echo Systeme pret !
echo Application : http://localhost:8080/mysterycity/
echo ==================================================
echo.
echo Ne fermez pas les fenetres MySQL et WildFly tant que vous utilisez l'application.
pause
