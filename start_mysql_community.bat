@echo off
echo Demarrage de MySQL Community Server 26.10 sur port 3307...
cd "C:\Program Files\MySQL\MySQL Server 26.10\bin"
start "MySQL Community Server" mysqld --datadir="C:\Users\HP\mysql_data" --port=3307 --console
echo MySQL demarre dans une nouvelle fenetre.
echo Ne fermez pas cette fenetre tant que vous utilisez l'application.
pause
