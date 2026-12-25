@echo off
REM ============================================================================
REM deploy.bat — Script de déploiement automatique pour Mystery City
REM ============================================================================
REM Prérequis :
REM   - WildFly installé dans C:\wildfly (modifiez la variable WILDFLY_HOME si besoin)
REM   - MySQL 8 avec la base mysterycity créée
REM   - JDK 21
REM ============================================================================

setlocal enabledelayedexpansion

REM Configuration
set WILDFLY_HOME=C:\Users\HP\Downloads\wildfly-41.0.1.Final\wildfly-41.0.1.Final
set PROJECT_DIR=%~dp0
set WAR_FILE=%PROJECT_DIR%target\mysterycity.war
set DEPLOY_DIR=%WILDFLY_HOME%\standalone\deployments

echo ============================================================
echo    Deploiement de Mystery City sur WildFly
echo ============================================================
echo.

REM Vérifier que le WAR existe
if not exist "%WAR_FILE%" (
    echo [ERROR] Le fichier WAR n'existe pas: %WAR_FILE%
    echo Lancez d'abord: mvnw.cmd clean package
    pause
    exit /b 1
)

echo [OK] WAR trouve: %WAR_FILE%
echo.

REM Vérifier WildFly
if not exist "%WILDFLY_HOME%" (
    echo [ERROR] WildFly non trouve dans: %WILDFLY_HOME%
    echo Modifiez la variable WILDFLY_HOME dans ce script.
    pause
    exit /b 1
)

echo [OK] WildFly trouve dans: %WILDFLY_HOME%
echo.

REM Copier le WAR dans le dossier de déploiement
echo Copie du WAR vers %DEPLOY_DIR%...
copy /Y "%WAR_FILE%" "%DEPLOY_DIR%\mystery-city-backend.war"

if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] Erreur lors de la copie du WAR
    pause
    exit /b 1
)

echo [OK] WAR copie avec succes
echo.

REM Créer le fichier .dodeploy pour forcer le déploiement
echo Creation du fichier .dodeploy...
echo. > "%DEPLOY_DIR%\mystery-city-backend.war.dodeploy"

echo ============================================================
echo    Deploiement termine !
echo ============================================================
echo.
echo Application accessible a: http://localhost:8080/mysterycity/
echo.
echo Comptes de test:
echo   admin@mysterycity.local    / admin123
echo   ali@mysterycity.local      / player123
echo   sara@mysterycity.local     / player123
echo   yassine@mysterycity.local  / player123
echo.
pause
