@echo off
echo === Lancement du frontend Mystery City ===
cd frontend
echo Installation des dependances...
call npm install
echo.
echo Lancement du serveur de developpement (Vite)...
call npm run dev
