# NASTA PAINT

Application Android de dessin pour créer des **mangas** et des **illustrations**, développée par **VIRTIX STUDIO**.

## Fonctionnalités

- **Manga** : mode *one shot* avec le nombre de pages et le format de votre choix (le mode *série* arrive bientôt)
- **Illustration** : une toile individuelle, avec largeur et hauteur personnalisées
- **Outils de dessin** : pinceaux, calques, remplissage, texte, bulles, cases (panels), mannequin, soleil
- **Sélecteur de couleurs** et bibliothèque de pinceaux
- **Timelapse** : revoir et exporter le dessin en vidéo
- **Import d'images**, images de référence et tracé automatique
- **Sauvegarde** et partage des projets
- **Animation** : bientôt disponible

## Technologies

- Java, Android (Gradle)
- `minSdk` 28, `targetSdk` 34, `compileSdk` 35
- Android Gradle Plugin 8.6.1, Java 17

## Structure du projet

```
NASTA-PAINT/
├── app/                  # Code source de l'application
│   └── src/main/
│       ├── java/com/virtixstudio/nastapaint/
│       └── res/          # Layouts, textes, couleurs, images
├── old_attempt/          # Ancienne tentative
├── build.gradle
├── settings.gradle
└── .github/workflows/    # Compilation automatique de l'APK
```

## Compiler l'APK

### Avec GitHub Actions (recommandé)

Aucun PC nécessaire. À chaque `push` sur `main`, GitHub compile l'APK automatiquement.

1. Va dans l'onglet **Actions** du dépôt
2. Ouvre la dernière exécution de **Build NASTA PAINT**
3. Télécharge l'artefact **NASTA-PAINT-APK**

Tu peux aussi lancer la compilation à la main avec **Run workflow**. L'artefact est conservé 7 jours.

### En local

```
gradle assembleDebug
```

L'APK se trouve dans `app/build/outputs/apk/debug/app-debug.apk`.

## Installation

1. Télécharge l'APK
2. Autorise l'installation depuis des sources inconnues sur ton téléphone
3. Ouvre le fichier et installe-le

## Auteur

**VIRTIX STUDIO**
