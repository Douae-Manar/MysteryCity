@echo off
setlocal enabledelayedexpansion
REM ============================================================================
REM start_mysql.bat — Demarre MySQL pour Mystery City (port 3306)
REM Essaie d'abord le service Windows, sinon lance mysqld directement.
REM ============================================================================
echo Verification de MySQL pour Mystery City...

netstat -an | find "LISTENING" | find ":3306" >nul
if %errorlevel%==0 (
    echo [OK] MySQL repond deja sur le port 3306.
    pause
    exit /b 0
)

REM --- Essai 1 : service Windows MySQL ---
for %%S in (MySQL2610 MySQL80 MySQL84 MySQL MariaDB) do (
    sc query %%S >nul 2>&1
    if !errorlevel!==0 (
        echo Demarrage du service %%S...
        net start %%S >nul 2>&1
        timeout /t 3 /nobreak > nul
        netstat -an | find "LISTENING" | find ":3306" >nul
        if !errorlevel!==0 (
            echo [OK] MySQL demarre via le service %%S.
            pause
            exit /b 0
        )
    )
)

REM --- Essai 2 : mysqld direct (MySQL Server 26.10) ---
if exist "C:\Program Files\MySQL\MySQL Server 26.10\bin\mysqld.exe" (
    echo Demarrage de mysqld...
    start "MySQL Server" "C:\Program Files\MySQL\MySQL Server 26.10\bin\mysqld.exe" --console
    timeout /t 5 /nobreak > nul
    netstat -an | find "LISTENING" | find ":3306" >nul
    if !errorlevel!==0 (
        echo [OK] MySQL demarre.
        pause
        exit /b 0
    )
)

REM --- Essai 3 : XAMPP ---
if exist "C:\xampp\mysql\bin\mysqld.exe" (
    echo Demarrage de MySQL XAMPP...
    start "MySQL XAMPP" "C:\xampp\mysql\bin\mysqld.exe" --defaults-file="C:\xampp\mysql\bin\my.ini" --console
    timeout /t 5 /nobreak > nul
    netstat -an | find "LISTENING" | find ":3306" >nul
    if !errorlevel!==0 (
        echo [OK] MySQL XAMPP demarre.
        pause
        exit /b 0
    )
)

echo [ERREUR] Impossible de demarrer MySQL sur le port 3306.
echo Verifiez que MySQL est installe et que le port 3306 est libre.
pause
exit /b 1
