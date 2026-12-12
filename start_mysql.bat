@echo off
echo Démarrage de MySQL pour Mystery City...
cd C:\xampp\mysql\bin
start mysqld --defaults-file=C:\xampp\mysql\bin\my.ini --console
echo MySQL démarré dans une nouvelle fenetre.
echo Ne fermez pas cette fenetre tant que vous utilisez l'application.
pause
