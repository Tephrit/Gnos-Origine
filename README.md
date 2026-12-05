# Gnos

Gnos est un clone inspiré de l'analyse REA de **Claude 1.261202.19** (`com.anthropic.claude`).
La spécification technique qui a servi de point de départ se trouve dans
[`../spec-technique-claude-android.md`](../spec-technique-claude-android.md).

> Il ne s'agit pas d'une reproduction byte-for-byte ni d'une utilisation des services,
> identifiants ou ressources d'Anthropic : seules les idées architecturales observées
> (chat, streaming SSE, cache local, gestion d'erreurs) sont reprises, dans un cadre
> de recherche / interopérabilité / éducation. Le package de ce projet est
> **`com.gnos.origin`** et aucune identité de signature d'origine n'est réutilisée.

## Architecture

```
app Android (Kotlin / Jetpack Compose, com.gnos.origin)
        │  HTTP + SSE
        ▼
proxy local Node.js (127.0.0.1:8080)   ← ce dépôt, proxy/server.mjs
        │  Authorization: Bearer <clé>
        ▼
hub Agnes (https://apihub.agnes-ai.com/v1/chat/completions)
```

Le proxy est le **seul** endroit qui connaît la clé API : l'application Android ne la
voit jamais. Il ajoute l'en-tête d'authentification, force le streaming et transmet
la réponse (statut, `Content-Type`, corps SSE) au client.

## Démarrer le proxy

Node.js 24 est suffisant, aucune dépendance externe n'est nécessaire :

```bash
node proxy/server.mjs
```

Le serveur écoute sur `127.0.0.1:8080`. La variable d'environnement `PORT` permet de
changer le port. Vérification rapide :

```bash
curl http://127.0.0.1:8080/health
# {"ok":true,"model":"agnes-2.5-flash"}
```

### Configuration de la clé

Les identifiants sont lus depuis `$HOME/.config/gnos/env`, **hors du dépôt**, au format
`KEY=VALUE` (une paire par ligne) :

```dotenv
AGNES_API_KEY=...
AGNES_API_BASE=https://apihub.agnes-ai.com/v1
AGNES_MODEL=agnes-2.5-flash
```

```bash
mkdir -p "$HOME/.config/gnos"
chmod 600 "$HOME/.config/gnos/env"
```

⚠️ **Avertissement sécurité** : la clé utilisée est **temporaire**. Elle ne doit jamais
être écrite dans le code, les logs, un fichier versionné ou un artifact de CI. Ne la
partagez pas et **faites-la tourner** (révoquez puis remplacez-la) après usage. Si vous
suspectez une exposition, régénérez-la immédiatement.

## Base URL à utiliser dans l'application

| Cible | Base URL |
| --- | --- |
| Émulateur Android | `http://10.0.2.2:8080/v1` |
| Appareil physique | `http://<IP-de-la-machine>:8080/v1` |

`<IP-de-la-machine>` est l'adresse LAN du poste qui exécute le proxy ; l'appareil et
le poste doivent être sur le même réseau et le port 8080 doit être accessible.
L'appelle se fait sur `/v1/chat/completions` (le proxy gère CORS, y compris `OPTIONS`).

## Modèles

Deux modèles ont été testés via le hub :

- `agnes-2.5-flash` (modèle par défaut, voir `AGNES_MODEL`)
- `agnes-3.0-flash`

Les deux répondent avec des en-têtes de coût à `0.0` ; aucune API de tarification
n'est exposée par le hub. Le champ `model` peut être surchargé dans le corps JSON de
la requête : le proxy le transmet tel quel.

## Périmètre fonctionnel

Le clone se limite à :

- le **chat** texte ;
- la gestion des **conversations** (liste, fil, création) ;
- le **streaming** des réponses (SSE) ;
- la **persistance locale** (miroir des conversations/messages) ;
- les **paramètres** (base URL, modèle, préférences d'affichage).

Sont hors périmètre : voix/TTS, widgets, artifacts, code remote, Health Connect,
Plaid, billing et notifications push.

## Intégration continue

La CI GitHub (`.github/workflows/android.yml`) compile le projet sur chaque push et
chaque pull request : JDK 17 Temurin, SDK Android (`platforms;android-36`,
`build-tools;36.0.0`, `ndk;29.0.14206865`), `assembleDebug`, `test`, puis upload de
`app-debug.apk`. Aucun secret n'est nécessaire dans le workflow.

Cette CI est indispensable ici car **le SDK Android local est vide** : les builds ne
peuvent pas être validés sur la machine de développement sans installer les composants
ci-dessus. GitHub Actions fournit un environnement Android prêt à l'emploi.
