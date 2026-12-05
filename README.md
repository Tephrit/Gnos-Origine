# Gnos

Application Android Kotlin/Compose **autonome** inspirée de l'analyse REA de l'application Claude
`1.261202.19` (spécification complète : [`../spec-technique-claude-android.md`](../spec-technique-claude-android.md)).

- Package / applicationId : `com.gnos.origin`
- Données **100 % locales** : base **SQLite** `gnos_local.db` (conversations et messages), sans backend intermédiaire.
- Réglages locaux chiffrés avec l'Android Keystore (`EncryptedSharedPreferences`) : URL de base, modèle et **clé API**.
- Appels **directs à l'API cloud** (`https://apihub.agnes-ai.com/v1`) avec la clé saisie dans l'application.
- Interface à **deux colonnes** (liste des conversations + fil de discussion), réduite à une colonne sur téléphone.

## Fonctionnalités

- Créer, ouvrir et supprimer des conversations
- Envoyer des messages et afficher la réponse **en streaming** (SSE)
- Annuler une réponse en cours
- Paramètres : URL de base, modèle, clé API, et bouton **« Tester la connexion »** qui appelle le cloud en temps réel
- Persistance locale de tous les échanges dans SQLite
- Mapping d'erreurs typé (`auth`, `rate_limit`, `overloaded`, `cloudflare`, `server`, …)
- Thème Material 3 clair/sombre

## Utilisation

1. Installer l'APK de debug produit par la CI (artifact `app-debug`).
2. Ouvrir **Paramètres** (icône engrenage dans la colonne de gauche).
3. Saisir la clé API, vérifier l'URL et le modèle, puis appuyer sur **Tester la connexion**.
4. Revenir à la liste, créer une conversation avec **+** et discuter.

Modèles disponibles sur le hub : `agnes-2.5-flash` (par défaut) et `agnes-3.0-flash`. Les deux ont répondu
avec des en-têtes de coût `0.0` lors des tests ; le hub n'expose pas d'endpoint de tarification officiel.

## Sécurité

La clé API est saisie par l'utilisateur et stockée chiffrée sur l'appareil. Elle n'est ni codée en dur,
ni écrite dans les logs, ni versionnée dans ce dépôt. Si une clé a été partagée dans une conversation ou
un message, faites-la révoquer et régénérer après vos tests.

## Tests

12 tests JVM unitaires (`ApiClientTest` : 7 cas de mapping d'erreurs HTTP/SSE ; `SseParserTest` : 5 cas
de parsing de flux) sont exécutés par la CI. Le workflow `Android CI` publie **l'intégralité des rapports
XML** dans ses logs (`Déversement de tous les rapports de test`), avec `tests=… failures=0 errors=0`.

## Build

Le SDK Android n'est pas installé sur la machine de développement : la compilation est déléguée à la
CI GitHub (`.github/workflows/android.yml`), qui installe JDK 17 + SDK Android 36 + build-tools + NDK r29,
assemble l'APK, exécute les tests et publie l'artifact.

```bash
./gradlew assembleDebug   # sur une machine avec ANDROID_HOME configuré
```

NDK r29 local : `~/Développeurs/android-ndk-r29`, relié à `~/Android/Sdk/ndk/29.0.14206865`.

## Périmètre

Implémenté : chat texte, conversations locales, streaming, paramètres et test cloud en temps réel.
Non implémenté (nécessiterait des services externes) : voix/TTS, widgets, Health Connect, Plaid,
abonnements, code remote — voir la spécification pour les détails observés.
