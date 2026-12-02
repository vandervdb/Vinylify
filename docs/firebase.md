# Firebase (Crashlytics, Analytics, App Distribution)

## Une seule fois, dans la console Firebase
1. Créer le projet, puis y ajouter l'app Android `org.vander.android.vinylify`.
2. Télécharger `google-services.json` et le placer dans `app/` (ignoré par git).
3. Activer Crashlytics et Analytics ; activer App Distribution et créer le groupe `testers`.
4. Créer un compte de service (rôle « Firebase App Distribution Admin ») et télécharger sa clé JSON.

Sans `google-services.json`, les plugins Firebase ne sont pas appliqués : le build reste possible.
La collecte est désactivée en debug.

## Distribuer une build
`FIREBASE_APP_ID` et les groupes de testeurs sont dans `fastlane/.env.default` (chargé automatiquement).
Placer la clé du compte de service dans `fastlane/firebase-key.json`, puis :
```bash
bundle install
bundle exec fastlane android distribute              # APK debug
bundle exec fastlane android distribute release:true # APK release (nécessite KEYSTORE_FILE)
```
Pour un autre chemin de clé : `GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json`.

## Distribution automatique (CI)
`.github/workflows/distribute.yml` distribue à chaque tag `v*` ou en lancement manuel.
Secrets GitHub à créer : `GOOGLE_SERVICES_JSON_BASE64` (`base64 -i app/google-services.json | pbcopy` sur macOS),
`FIREBASE_SERVICE_ACCOUNT_JSON` (contenu de la clé), `SPOTIFY_CLIENT_ID`,
et optionnellement `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` pour une release signée.
