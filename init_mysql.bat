@echo off
echo Initialisation de MySQL Server 26.10...
echo Ce script doit etre execute en tant qu'administrateur.
echo.

cd "C:\Program Files\MySQL\MySQL Server 26.10\bin"
mysqld --initialize-insecure --datadir="C:\ProgramData\MySQL\MySQL Server 26.10\data" --console

echo.
echo MySQL initialise avec succes.
echo Le mot de passe root est vide (pas de mot de passe).
echo.
echo Pour demarrer MySQL, executez: start_mysql.bat
pause
