# Hébergement Railway — Mystery City

Un seul service applicatif (le `Dockerfile` construit le frontend React + le WAR
et les déploie dans WildFly `standalone-full`) + un service MySQL Railway.

| URL | Contenu |
|---|---|
| `https://<app>.up.railway.app/` | Frontend React (`ROOT.war`) |
| `https://<app>.up.railway.app/mysterycity/api/...` | API REST |
| `https://<app>.up.railway.app/mysterycity/ws/...` | WebSockets |

Frontend et API sur le **même domaine** : pas de CORS, cookie de session et
WebSocket fonctionnent sans configuration.

## 1. Services

1. **New Project → Deploy from GitHub repo** → `MysteryCity` (branche `main`).
   Railway détecte `railway.json` et build avec le `Dockerfile`.
2. **+ New → Database → MySQL**.
3. Service app → **Settings → Networking → Generate Domain** (port `8080`
   si demandé ; WildFly écoute aussi sur `$PORT`).

## 2. Variables du service app

| Variable | Valeur |
|---|---|
| `MYSQLHOST` | `${{MySQL.MYSQLHOST}}` |
| `MYSQLPORT` | `${{MySQL.MYSQLPORT}}` |
| `MYSQLDATABASE` | `${{MySQL.MYSQLDATABASE}}` |
| `MYSQLUSER` | `${{MySQL.MYSQLUSER}}` |
| `MYSQLPASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `IA_API_URL`, `IA_API_KEY`, `IA_API_MODEL` | provider IA principal |
| `IA_API_URL_2` … `IA_API_MODEL_4` | providers de secours (optionnel) |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | client OAuth Google |
| `GOOGLE_SCOPE` | `openid email profile` |
| `GOOGLE_REDIRECT_URI` | `https://<app>.up.railway.app/mysterycity/api/auth/oauth/google/callback` |
| `APP_FRONTEND_URL` | `https://<app>.up.railway.app` |

`EnvConfig` lit ces variables (`ia.api.key.2` → `IA_API_KEY_2`) : aucun
fichier `ia.properties` / `oauth.properties` n'est nécessaire.

## 3. Importer la base

Service MySQL → **Settings → Networking → TCP Proxy** pour obtenir un hôte/port
public, puis depuis le PC (client MySQL de XAMPP) :

```bat
C:\xampp\mysql\bin\mysql.exe -h <hote>.proxy.rlwy.net -P <port> -u root -p railway < mysterycity.sql
```

(mot de passe : variable `MYSQLPASSWORD` du service MySQL). Redéployer ensuite
le service app.

> Utiliser l'export phpMyAdmin (sans `USE`). `database/mysterycity.sql` du dépôt
> contient `CREATE DATABASE mysterycity; USE mysterycity;` : si c'est lui qui est
> importé, mettre `MYSQLDATABASE=mysterycity` dans les variables du service app.

## 4. Google Cloud Console

Ajouter `https://<app>.up.railway.app/mysterycity/api/auth/oauth/google/callback`
aux URI de redirection autorisées du client OAuth.

## 5. Vérifier

`https://<app>.up.railway.app/mysterycity/api/health` →
`{"status":"UP","database":"UP","ia":"disponible"}` (healthcheck Railway).

## Test local de l'image

```bash
docker build -t mysterycity .
docker run -p 8080:8080 -e MYSQLHOST=host.docker.internal -e MYSQLDATABASE=mysterycity \
  -e MYSQLUSER=root -e MYSQLPASSWORD= mysterycity
```
