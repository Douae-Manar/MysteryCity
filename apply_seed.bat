@echo off
echo === Application du seed des défis ===
mysql -u root -proot mysterycity < database\seed_challenges.sql
echo === Seed applique ===
pause
