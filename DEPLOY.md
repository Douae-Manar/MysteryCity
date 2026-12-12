# Guide de déploiement - Mystery City

## Prérequis

- **JDK 21** (https://adoptium.net/)
- **WildFly 41.0.1.Final** (https://www.wildfly.org/downloads/)
- **MySQL 8** (https://dev.mysql.com/downloads/mysql/)
- **Maven** (inclus dans le projet via mvnw)

## Étape 1: Installer MySQL et créer la base

```bash
# Installer MySQL 8 (Windows/Linux)
# Suivre l'assistant d'installation

# Créer la base de données
mysql -u root -p < database/schema.sql
mysql -u root -p < database/data.sql
```

## Étape 2: Installer WildFly

```bash
# Télécharger WildFly 41.0.1.Final
# Extraire dans C:\wildfly (Windows) ou /opt/wildfly (Linux)

# Démarrer WildFly pour tester
cd C:\wildfly\bin
standalone.bat  # Windows
# ou
./standalone.sh # Linux
```

WildFly sera accessible sur http://localhost:8080 et la console admin sur http://localhost:9990

## Étape 3: Configurer le driver MySQL dans WildFly

### Option A: Via la console d'administration (recommandée)

1. Allez sur http://localhost:9990
2. Connectez-vous (utilisateur: admin, mot de passe défini à l'installation)
3. Configuration → Subsystems → Datasources → Drivers → Add
4. Name: `mysql`
5. Module Name: `com.mysql`
6. Driver Class Name: `com.mysql.cj.jdbc.Driver`
7. Téléchargez `mysql-connector-j-8.4.0.jar` depuis https://dev.mysql.com/downloads/connector/j/
8. Créez le dossier: `WILDFLY_HOME\modules\system\layers\base\com\mysql\main\`
9. Copiez le JAR dans ce dossier
10. Créez un fichier `module.xml` dans ce dossier avec:

```xml
<module xmlns="urn:jboss:module:1.3" name="com.mysql">
    <resources>
        <resource-root path="mysql-connector-j-8.4.0.jar"/>
    </resources>
    <dependencies>
        <module name="javax.api"/>
        <module name="javax.transaction.api"/>
    </dependencies>
</module>
```

### Option B: Via CLI (avancé)

Voir le fichier `wildfly-datasource.xml` pour les commandes CLI.

## Étape 4: Créer la datasource

### Via la console d'administration

1. Configuration → Subsystems → Datasources → Datasources → Add
2. Name: `MysqlDS`
3. JNDI Name: `java:/MysqlDS`
4. Driver: `mysql`
5. Connection URL: `jdbc:mysql://localhost:3306/mysterycity?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true`
6. Username: `root` (ou votre utilisateur MySQL)
7. Password: votre mot de passe MySQL
8. Test Connection pour vérifier
9. Enable

## Étape 5: Compiler et déployer l'application

### Méthode 1: Script automatique (recommandée)

```bash
# Éditez deploy.bat pour vérifier que WILDFLY_HOME pointe vers votre installation
deploy.bat
```

### Méthode 2: Manuel

```bash
# Compiler le projet
mvnw.cmd clean package  # Windows
# ou
./mvnw clean package    # Linux/Mac

# Copier le WAR
copy target\mysterycity.war C:\wildfly\standalone\deployments\  # Windows
# ou
cp target/mysterycity.war /opt/wildfly/standalone/deployments/   # Linux

# Créer le fichier .dodeploy pour forcer le déploiement
echo. > C:\wildfly\standalone\deployments\mysterycity.war.dodeploy  # Windows
# ou
touch /opt/wildfly/standalone/deployments/mysterycity.war.dodeploy # Linux
```

## Étape 6: Vérifier le déploiement

1. Vérifiez les logs WildFly pour confirmer le déploiement:
   ```
   C:\wildfly\standalone\log\server.log
   ```
2. Cherchez: "WFLYSRV0027: Started deployment of mysterycity.war"
3. Accédez à l'application: http://localhost:8080/mysterycity/

## Comptes de test

| Email                        | Mot de passe | Rôle   |
|------------------------------|--------------|--------|
| admin@mysterycity.local      | admin123     | ADMIN  |
| ali@mysterycity.local        | player123    | PLAYER |
| sara@mysterycity.local       | player123    | PLAYER |
| yassine@mysterycity.local    | player123    | PLAYER |

## Configuration pour la production

### HTTPS

Dans `src/main/webapp/WEB-INF/web.xml`, ligne 31, changez:

```xml
<secure>false</secure>
```

en:

```xml
<secure>true</secure>
```

Cela force les cookies à être envoyés uniquement en HTTPS.

### Modifier l'URL de connexion MySQL

Dans `wildfly-datasource.xml` ou via la console WildFly, changez:

```xml
<connection-url>jdbc:mysql://localhost:3306/mysterycity?useSSL=false&...</connection-url>
```

en:

```xml
<connection-url>jdbc:mysql://votre_serveur_mysql:3306/mysterycity?useSSL=true&...</connection-url>
```

## Dépannage

### Erreur: "Unable to create management connection"

- Vérifiez que WildFly est démarré
- Vérifiez que le port 9990 n'est pas bloqué par un firewall

### Erreur: "Connection refused: connect"

- Vérifiez que MySQL est démarré
- Vérifiez que la base `mysterycity` existe
- Vérifiez les identifiants dans la datasource

### Erreur: "ClassNotFoundException: com.mysql.cj.jdbc.Driver"

- Vérifiez que le module MySQL est correctement installé
- Vérifiez le chemin dans `WILDFLY_HOME\modules\system\layers\base\com\mysql\main\`

### Le WAR ne se déploie pas

- Vérifiez que le fichier `mysterycity.war.dodeploy` existe
- Vérifiez les logs dans `standalone\log\server.log`
- Supprimez `mysterycity.war.failed` s'il existe et recréez le fichier `.dodeploy`

## Structure du projet

```
MysteryCity/
├── deploy.bat                 # Script de déploiement automatique
├── wildfly-datasource.xml     # Configuration datasource
├── DEPLOY.md                  # Ce fichier
├── pom.xml                    # Configuration Maven
├── database/
│   ├── schema.sql             # Schéma de la base
│   └── data.sql               # Données de test
└── src/main/
    ├── java/                  # Code Java
    ├── resources/
    │   └── META-INF/
    │       └── persistence.xml # Configuration JPA
    └── webapp/
        ├── WEB-INF/
        │   ├── web.xml        # Configuration web
        │   ├── jboss-web.xml  # Configuration WildFly
        │   └── beans.xml      # Activation CDI
        └── assets/            # CSS, JS, images
```

## Support

Pour toute question technique, consultez le README.md principal du projet.
