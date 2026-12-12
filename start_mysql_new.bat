@echo off
echo Demarrage de MySQL Server 26.10...
cd "C:\Program Files\MySQL\MySQL Server 26.10\bin"
start mysqld --datadir="C:\ProgramData\MySQL\MySQL Server 26.10\data" --console
echo MySQL demarre dans une nouvelle fenetre.
echo Ne fermez pas cette fenetre tant que vous utilisez l'application.
pause
