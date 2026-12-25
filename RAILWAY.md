# 🚂 Roadmap hébergement Railway — Mystery City

Checklist des fichiers à modifier **manuellement** lors du déploiement.
Les fichiers de secrets ne sont **pas** dans git — tout se fait par
variables d'environnement ou fichiers à recréer sur le serveur.

---

## 1. Variables d'environnement Railway (service backend)

Dashboard Railway → service WildFly → **Variables** :

| Variable | Valeur | Obligatoire ? |
|---|---|---|
| `IA_API_KEY` | ta clé Gemini | Recommandé (sinon IA désactivée → templates) |
| `IA_API_KEY_2` / `_3` / `_4` | même clé (providers de secours) | Optionnel |
| `GOOGLE_CLIENT_ID` | client_id Google Cloud | Pour login Google |
| `GOOGLE_CLIENT_SECRET` | secret Google Cloud | Pour login Google |
| `GOOGLE_REDIRECT_URI` | `https://<backend>.up.railway.app/mysterycity/api/auth/oauth/google/callback` | Si OAuth |
| `APP_FRONTEND_URL` | `https://<frontend>.up.railway.app` | Si OAuth |
| `CORS_ALLOWED_ORIGINS` | `https://<frontend>.up.railway.app` | **Oui** si frontend sur un autre domaine |

> `EnvConfig` lit ces variables automatiquement — aucun fichier à créer
> pour les clés tant que les variables sont définies.

---

## 2. Fichier à recréer : `src/main/resources/ia.properties`

**Non nécessaire si les variables `IA_API_*` sont définies.**
Sinon, créer le fichier (copier depuis `ia.properties.example` en local)
avec les vraies clés — il n'est pas dans git, donc à créer à la main
sur le serveur si tu ne passes pas par les variables d'env.

Même chose pour `oauth.properties` (template : `oauth.properties.example`).

---

## 3. Datasource MySQL — `standalone.xml` (HORS git, à recréer)

Le fichier `standalone/configuration/standalone.xml` de WildFly n'est
**pas** dans git. Sur Railway, ajouter la datasource `java:/MysqlDS`
(pointée par `persistence.xml` + `jboss-web.xml`) :

```xml
<datasource jndi-name="java:/MysqlDS" pool-name="MysteryCityDS">
    <connection-url>jdbc:mysql://<hote-mysql-railway>:<port>/<base></connection-url>
    <driver>mysql</driver>
    <security>
        <user-name>${env.MYSQL_USER}</user-name>
        <password>${env.MYSQL_PASSWORD}</password>
    </security>
</datasource>
```

Variables Railway MySQL à utiliser : `MYSQLHOST`, `MYSQLPORT`,
`MYSQLDATABASE`, `MYSQLUSER`, `MYSQLPASSWORD` (noms selon le plugin).

---

## 4. Base de données — importer le schéma

`database/mysterycity.sql` **est** dans git (dump avec les comptes).
Sur Railway MySQL, importer ce fichier pour créer les tables + comptes :

```bash
# depuis ton PC, avec le lien public MySQL de Railway
mysql -h <hote> -P <port> -u <user> -p <base> < database/mysterycity.sql
```

Ou via la console MySQL du dashboard Railway.

---

## 5. Frontend — build de production

`frontend/src/api/client.ts` lit `VITE_API_BASE` au build :

| Cas | Action |
|---|---|
| Frontend et backend **même domaine** | Rien à faire — `/mysterycity/api` relatif fonctionne |
| Domaines **différents** | Build avec `VITE_API_BASE=https://<backend>.up.railway.app/mysterycity/api` |

Le proxy de `vite.config.ts` ne sert **qu'en dev** — ignoré en prod.

WebSocket : `wsClient.ts` déduit `wss:` automatiquement en HTTPS —
aucune config nécessaire.

---

## 6. Google Cloud Console (si login OAuth)

1. Ajouter l'URI de redirection de production dans le client OAuth :
   `https://<backend>.up.railway.app/mysterycity/api/auth/oauth/google/callback`
2. Mettre à jour `GOOGLE_REDIRECT_URI` + `APP_FRONTEND_URL` côté Railway.

---

## 7. Fichiers JAMAIS dans git (rappel)

| Fichier | Contient | Solution hébergement |
|---|---|---|
| `ia.properties` | clé Gemini | Variable `IA_API_KEY*` |
| `oauth.properties` | secret Google | Variables `GOOGLE_*` |
| `standalone.xml` | credentials BDD | Datasource JNDI (section 3) |
| `target/`, `node_modules/`, `dist/` | build artifacts | Rebuild sur Railway |

---

## Ordre conseillé

1. Créer le service WildFly + service MySQL sur Railway
2. Configurer `standalone.xml` (datasource `MysqlDS`)
3. Ajouter les variables d'environnement (section 1)
4. Builder + déployer le WAR, builder le frontend
5. Importer `mysterycity.sql` dans MySQL
6. Tester : `/mysterycity/api/health` → `{"status":"UP","database":"UP"}`
7. Si OAuth : configurer Google Cloud Console (section 6)
