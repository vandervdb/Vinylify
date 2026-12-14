# Vinylify

Une application Android qui transforme ta bibliothèque Spotify en discothèque : une platine vinyle qui tourne, une pochette qui la surplombe, des paroles gravées sur le disque.

> **Direction artistique et code entièrement réalisés en vibecoding.**
> Aucune ligne n'a été écrite à la main : l'identité visuelle (platine, polices, couleurs, animations) comme l'application ont été conçues et codées en dialoguant avec [Claude](https://claude.com/claude-code), lancé dans **Orca** (qui gère les worktrees et les terminaux de l'agent) et appuyé par **Serena** (serveur MCP de navigation symbolique dans le code). Ce dépôt est autant une expérience qu'une application : jusqu'où peut-on aller en décrivant ce qu'on veut, en regardant le résultat sur un vrai téléphone et en corrigeant à la voix.

![Accueil, Bibliothèque, Recherche, Lecteur et Paroles](docs/screenshots/apercu.png)

*Accueil · Bibliothèque · Recherche · Lecteur · Paroles*

### Lecteur en paysage

Trois dispositions, qu'un balayage horizontal fait alterner : **deux colonnes** (platine, VU-mètres et commandes), **trois colonnes** (paroles, platine et fiche du titre entre deux VU-mètres) et le **mode nuit**.

<p align="center">
  <img src="docs/screenshots/lecteur-paysage-2-colonnes.png" alt="Lecteur en paysage, deux colonnes" width="49%">
  <img src="docs/screenshots/lecteur-paysage-3-colonnes.png" alt="Lecteur en paysage, trois colonnes" width="49%">
</p>

### Mode nuit

Pensé pour le téléphone posé sur la table de nuit : fond très sombre, sans grain, et une **horloge** en grand. Un balayage vertical passe d'un écran à l'autre (platine, horloge, ampli, tuner, pochette), les commandes de lecture restent à portée, et le bouton **Lumière** règle l'assombrissement de l'écran.

<p align="center">
  <img src="docs/screenshots/nuit-platine.png" alt="Mode nuit, platine et horloge" width="49%">
  <img src="docs/screenshots/nuit-horloge.png" alt="Mode nuit, horloge" width="49%">
  <img src="docs/screenshots/nuit-ampli.png" alt="Mode nuit, VU-mètres" width="49%">
  <img src="docs/screenshots/nuit-tuner.png" alt="Mode nuit, tuner" width="49%">
  <img src="docs/screenshots/nuit-pochette.png" alt="Mode nuit, pochette" width="49%">
</p>

### À suivre

La sous-pochette qui dépasse de la pochette s'ouvre d'un tap et liste les titres à suivre, en portrait comme en paysage.

<p align="center">
  <img src="docs/screenshots/a-suivre.png" alt="À suivre, en portrait" width="24%">
  <img src="docs/screenshots/lecteur-paysage-a-suivre.png" alt="À suivre, en paysage" width="73%">
</p>

## Ce que fait l'application

- **Connexion Spotify** par OAuth PKCE (aucun secret embarqué). La session est conservée, le jeton est chiffré (Tink + Android Keystore).
- **Splash animé** de 4 secondes : la platine du loader se pose, tourne un cycle, puis se fond dans l'écran de connexion ou l'accueil.
- **Accueil** : reprise de la dernière écoute et **« Dernièrement écouté »**, l'historique Spotify rangé par jour (aujourd'hui, hier, cette semaine, plus tôt). Les écoutes consécutives d'un même album, d'une même playlist ou d'un même artiste forment une seule ligne, avec le nombre de titres, la durée estimée, la plage horaire et la progression dans l'album (« 6 / 10 »). Une ligne se déplie pour montrer les titres écoutés, et un tap sur un titre le relance. Spotify ne garde qu'une cinquantaine d'écoutes : l'application les conserve sur l'appareil pendant 90 jours pour remonter plus loin.
- **Bibliothèque, Recherche** (par titre, album, artiste ou playlist), pages **Album**, **Artiste** et **Playlist**.
- **Lecteur** : une vraie platine. La pochette surplombe le disque, le bras de lecture se pose, le disque tourne et ralentit à l'arrêt. Un balayage de la pochette passe au morceau suivant ou précédent, la platine reste en place. En paysage, la disposition passe en deux ou trois colonnes (un balayage horizontal change de format).
- **Paroles** synchronisées (via [LRCLIB](https://lrclib.net)), affichées en plein écran et **gravées le long d'un sillon du disque** : le texte ne change que lorsqu'il passe derrière la pochette, sans mise à jour en temps réel.
- **Navigation par le texte** : toucher le titre d'un morceau ouvre son album, toucher le nom de l'artiste ouvre sa page (s'il y en a plusieurs, le premier). C'est valable dans les listes, le Lecteur et les Paroles. Le reste de la ligne lance toujours la lecture, et dans le mini-lecteur toute la carte ouvre le Lecteur. Le Bac, le widget et la montre n'ont pas ces liens.
- **Mini-lecteur** persistant, **titres à suivre**, mélange et répétition.
- **Favoris et playlists** : un tap sur le cœur aime ou retire le titre. Un **appui long** ouvre « Ajouter à une playlist » : la liste de tes playlists modifiables (les tiennes et les collaboratives) avec leur pochette, un champ de recherche par nom, et une confirmation à l'ajout. Spotify n'empêche pas les doublons : un titre peut être ajouté deux fois à la même playlist. Cette fonction demande les permissions d'écriture sur les playlists : une session ouverte avant leur ajout doit se déconnecter puis se reconnecter (sinon Spotify répond 403 et l'application le dit).

<p align="center"><img src="docs/screenshots/playlist.png" alt="Ajouter à une playlist : liste avec pochettes et recherche" width="270"></p>

- **Reconnexion automatique** à Spotify au retour au premier plan (Spotify coupe volontiers la liaison en arrière-plan). Si elle échoue, un tap sur le mini-lecteur la relance.
- À la déconnexion, la lecture est mise en pause.

La lecture passe par Spotify App Remote : l'application Spotify doit être installée et un compte **Premium** est requis pour piloter la lecture.

## Direction artistique

Une ambiance de chaîne hi-fi des années 70-80, sombre, avec un accent cuivre et un grain discret.

| Rôle | Police |
|---|---|
| Titres | Aldrich |
| Libellés, boutons, dock, titres de listes | Chakra Petch |
| Chiffres (durées, compteurs, années) | Aldrich |
| Texte gravé sur le disque | Righteous |
| Corps de texte | DM Sans |

Toutes sont des polices Google Fonts téléchargées à l'exécution (Google Play Services) : aucun fichier de police n'est embarqué. La barre de navigation est une dock flottante dont l'onglet actif n'affiche que son libellé ; ses icônes sont dessinées à la main (disque et bras, loupe-disque, pochettes empilées).

## Technique

- **Kotlin** 2.4, **Jetpack Compose** (Material 3, BOM 2025.12), **Navigation Compose**
- **Hilt** pour l'injection, ViewModels et `StateFlow`
- **[spotify-sdk](https://github.com/vandervdb/spotify-sdk)** : le SDK maison (Kotlin Multiplatform) qui porte l'API Web Spotify, l'authentification, App Remote et les paroles. Publié sur Maven Central (`io.github.vandervdb`), sa version est fixée dans `gradle/libs.versions.toml`
- Tink + Android Keystore pour le chiffrement du jeton
- **Room** pour l'historique d'écoute conservé sur l'appareil
- Android **minSdk 26**, targetSdk 35

Organisation du code (`app/src/main/kotlin/org/vander/android/vinylify`) :

```
data/           historique d'écoute conservé sur l'appareil (Room)
designsystem/   thème, couleurs, typographie, composants (platine, disque, loader, dock…)
feature/        un dossier par écran : connection, home, library, search, album, artist,
                playlist, liked, player, lyrics, crate, widget, wear, settings
navigation/     graphe de navigation, dock, transitions
security/       chiffrement du jeton
di/             modules Hilt
```

## Lancer le projet

1. **AAR App Remote.** Télécharge `spotify-app-remote-release-0.8.0.aar` depuis [spotify/android-sdk](https://github.com/spotify/android-sdk/tree/master/app-remote-lib) (Apache-2.0) et place-le dans `app/libs/`. Il n'est pas versionné ici.
2. **Application Spotify.** Crée une app sur le [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) et renseigne :
   - l'URI de redirection `org-vander-androidapp://callback` ;
   - l'Android package `org.vander.android.vinylify` et l'empreinte SHA-1 de **ta** clé de signature (utile à App Remote). En debug, c'est celle du keystore debug de ta machine, propre à chacun :
     ```bash
     keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android | grep SHA1
     ```
     Un APK signé par quelqu'un d'autre (une pré-release GitHub, par exemple) porte sa SHA-1 à lui : déclare-la aussi, ou compile toi-même.
   - Tant que l'app est en *Development Mode*, seuls les comptes Spotify ajoutés dans *User Management* peuvent se connecter (le propriétaire de l'app l'est d'office). Chacun peut aussi créer sa propre app et utiliser son client ID.
3. **Client ID.** Fournis-le par variable d'environnement `SPOTIFY_CLIENT_ID`, ou dans `local.properties` :
   ```properties
   CLIENT_ID=ton_client_id
   ```
   Il n'est jamais commité. Il n'y a pas de client secret : le SDK utilise PKCE.
4. **Compiler et installer** :
   ```bash
   ./gradlew :app:installDebug
   ```

Tests unitaires : `./gradlew :app:testDebugUnitTest`.

## Montre (Wear OS)

L'application de la montre pilote la lecture à travers le téléphone. Chaque release joint `Vinylify-wear-<tag>.apk`, signé avec la même clé que celui du téléphone (les deux doivent venir de la même release).

1. Sur la montre, active les options pour les développeurs, puis **Débogage sans fil** et **Associer un appareil**. La montre et l'ordinateur doivent être sur le même réseau.
2. Depuis l'ordinateur :
   ```bash
   adb pair <ip>:<port d'association>
   adb connect <ip>:<port de débogage>
   adb -s <ip>:<port de débogage> install Vinylify-wear-<tag>.apk
   ```

## CI / CD

- **CI** (`.github/workflows/ci.yml`) : à chaque push sur `main` et chaque pull request, récupère l'AAR App Remote, lance les tests unitaires et compile les variantes debug et release (R8 et lint compris). L'APK debug est joint au run.
- **CD** (`.github/workflows/release.yml`) : pousser un tag `v*` dans ce dépôt (par exemple `git tag v0.2.0 && git push --tags` ; sans lien avec les versions de spotify-sdk) construit l'APK et crée une release GitHub. Sans clé de signature, il s'agit d'un APK debug publié en pré-release. Pour une release signée, ajoute les secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` et `KEY_PASSWORD`, et `SPOTIFY_CLIENT_ID` pour que l'APK contienne ton client ID.

## Licence

[MIT](LICENSE)
