# Guide MySQL Community Server pour Mystery City

## Configuration

MySQL Community Server 26.10 est configure pour fonctionner sur le port 3307 (au lieu de 3306) pour eviter les conflits avec XAMPP.

### Configuration actuelle

- **Port** : 3307
- **Utilisateur** : root
- **Mot de passe** : root123
- **Base de donnees** : mysterycity
- **Repertoire de donnees** : C:\Users\HP\mysql_data
- **Charset** : utf8mb4

## Scripts de demarrage

### 1. Demarrer MySQL seul
Double-cliquez sur : `C:\Users\HP\MysteryCity\start_mysql_community.bat`

### 2. Demarrer WildFly seul
Double-cliquez sur : `C:\Users\HP\MysteryCity\start_wildfly.bat`

### 3. Demarrer tout (MySQL + WildFly)
Double-cliquez sur : `C:\Users\HP\MysteryCity\start_all.bat`

## WildFly Configuration

WildFly est configure pour se connecter a MySQL sur le port 3307 dans `standalone.xml` :

```xml
<connection-url>jdbc:mysql://127.0.0.1:3307/mysterycity?useSSL=false&amp;serverTimezone=UTC&amp;allowPublicKeyRetrieval=true&amp;useUnicode=true&amp;characterEncoding=utf8</connection-url>
```

## Arret des services

### Arreter MySQL
Fermez la fenetre "MySQL Community Server" ou utilisez :
```bash
taskkill /F /IM mysqld.exe
```

### Arreter WildFly
Fermez la fenetre "WildFly Server" ou appuyez sur Ctrl+C dans la fenetre WildFly.

## XAMPP

XAMPP n'est plus necessaire pour MySQL. Vous pouvez utiliser XAMPP uniquement pour Apache/Tomcat si necessaire, mais assurez-vous que MySQL de XAMPP est arrete pour eviter les conflits de port.

## Acces a phpMyAdmin

Si vous avez besoin de phpMyAdmin, vous pouvez utiliser celui de XAMPP, mais assurez-vous que :
1. MySQL de XAMPP est arrete
2. MySQL Community Server (port 3307) est demarre
3. Configurez phpMyAdmin pour se connecter au port 3307

Ou utilisez MySQL Workbench (installe avec MySQL Community Server) pour gerer la base de donnees.

## Reinitialisation de la base de donnees

Si vous besoin de reinitialiser la base de donnees :

1. Arreter MySQL
2. Supprimez le repertoire : `C:\Users\HP\mysql_data`
3. Executez : `C:\Users\HP\MysteryCity\init_mysql.bat` (en tant qu'administrateur)
4. Demarrez MySQL avec `start_mysql_community.bat`
5. Executez les scripts SQL :
   ```bash
   cd "C:\Program Files\MySQL\MySQL Server 26.10\bin"
   mysql -u root -proot123 -P 3307 < C:\Users\HP\MysteryCity\database\schema.sql
   mysql -u root -proot123 -P 3307 < C:\Users\HP\MysteryCity\database\data.sql
   mysql -u root -proot123 -P 3307 < C:\Users\HP\MysteryCity\database\schema_member1_additions_simple.sql
   ```
