# NASTA PAINT

Application Android de dessin pour créer des **mangas** et des **illustrations**, développée par **VIRTIX STUDIO**.

## Fonctionnalités

- **Manga** : mode *one shot* avec le nombre de pages et le format de votre choix (le mode *série* arrive bientôt)
- **Illustration** : une toile individuelle, avec largeur et hauteur personnalisées
- **Outils de dessin** : pinceaux, calques, remplissage, texte, bulles, cases (panels), mannequin, soleil
- **Sélecteur de couleurs** (roue, palette, RVB, HSB, opacité) et bibliothèque de pinceaux
- **Timelapse** : revoir et exporter le dessin en vidéo
- **Import d'images**, images de référence et tracé automatique
- **Sauvegarde** et partage des projets
- **Animation** : images clés, pelure d'oignon, bande de miniatures, lecture, export GIF et MP4 (480p à 8K selon le téléphone)
- **Import vidéo** : 7 min max, découpe rapide, extraction d'images et dessin auto des images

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

## Démarche de mise en place

Cette section explique comment le projet a été installé et poussé, pour qu'on puisse reprendre le travail depuis un autre compte ou une autre conversation.

### Contexte

- Le projet est développé sur téléphone, avec **Termux**, sans PC.
- Le code est modifié avec l'aide de Claude. Claude travaille dans son propre environnement : il clone le dépôt, écrit ou modifie les fichiers, puis donne les commandes à lancer dans Termux. C'est le propriétaire qui pousse sur GitHub.

### Étapes réalisées

1. **Clonage** du dépôt dans un dossier `nasta-paint`, avec tout à la racine :

   ```
   mkdir nasta-paint
   cd nasta-paint
   git clone https://github.com/ashirauragami/NASTA-PAINT.git
   shopt -s dotglob
   mv NASTA-PAINT/* .
   rmdir NASTA-PAINT
   ```

2. **Vérification du dépôt distant** :

   ```
   git remote -v
   ```

   `origin` pointe vers `ashirauragami/NASTA-PAINT`.

3. **Authentification** avec un token GitHub (classic, permission `repo`), utilisé à la place du mot de passe :

   ```
   git config --global credential.helper store
   ```

4. **Erreur 403 rencontrée** : `Permission denied to virtixstudio-pro`. Le compte `virtixstudio-pro` n'avait pas encore accès au dépôt. Solutions possibles : être ajouté comme collaborateur, ou faire un fork. Après l'accès accordé, le push a fonctionné.

5. **Création du README** avec `cat > README.md << 'EOF'`, puis :

   ```
   git add README.md
   git commit -m "Ajout du README"
   git push origin main
   ```

### Deux dépôts liés

Le projet est lié à un second dépôt, `virtixstudio-pro/KruxAI`. Pour pousser vers les deux depuis le même dossier :

```
git remote add krux https://github.com/virtixstudio-pro/KruxAI.git
git push origin main
git push krux main
```

### Points d'attention

- Un **token** est lié à un compte. Chaque compte qui pousse a besoin du sien.
- Ne jamais écrire un token dans un fichier du dépôt.
- `Could not resolve host: github.com` veut dire qu'il n'y a pas de connexion internet à ce moment-là.
- `Everything up-to-date` veut dire qu'il n'y a rien de nouveau à envoyer, pas que les droits d'écriture sont confirmés.
- Chaque push sur `main` lance la compilation de l'APK sur GitHub Actions.

## Feuille de route

1. Interface : enregistrer sur le téléphone, retour, panneau latéral persistant, recherche, onglets mannequins
2. Outil constellation (points, traits, coins arrondis ou carrés, édition)
3. Soleil réaliste avec 3 couches d'ombre
4. 200 pinceaux et 200 effets (aperçu en temps réel, recherche)
5. Bibliothèques de mannequins : femme, animaux, objets, meubles et maisons
6. Dessin automatique avancé (traits personnalisables)

## Économiser le quota de Claude

Le quota de Claude part vite (94 % utilisé). À trouver comme règle de travail :

- **Ne pas compiler dans le sandbox de Claude** : la compilation se fait sur GitHub Actions (à chaque `push` sur `main`).
- **Lecture par extraits** : jamais de gros `cat`. Utiliser `grep -n`, `sed -n 'début,finp'` ou `head`.
- **Clone léger** : `git clone --depth 1`, une seule fois par conversation.
- **Un fichier complet à la fois** : Claude écrit le fichier, l'envoie, et c'est le propriétaire qui le copie et pousse. Pas d'allers-retours de test.
- **Conversations courtes et ciblées** : une demande précise par message, au lieu de longues discussions.
- Pistes à explorer : découper les gros fichiers (`DrawingView.java` fait plus de 2000 lignes) pour que Claude ne lise que le morceau utile ; garder dans le README un plan du code (quel fichier fait quoi).

## Feuille de route : dessin automatique

Vitesse du dessin automatique (réglable par l'utilisateur) : **lent**, **moyen**, **rapide**, **max**. Elle se règle par un budget de temps par image, pour que le rendu reste propre même en max.

Passe d'aplats de couleurs : `ColorPass.java` (quantification en N couleurs, zones, contours, ordre du grand au petit, progression et temps restant réels).

Le tracé automatique (`AutoTracer`) ne fait que des contours. Prévu : une interface `TraceAlgorithm` avec plusieurs modes (contours, hachures, pointillisme, aplats de couleurs, peinture par couches) pour se rapprocher d'une photo réaliste.

## Feuille de route
- Amélioration de l'algo de dessin automatique
- Modes de vitesse du dessin auto : lent, moyen, rapide, max
- Interface modernisée : gris doux, coins arrondis, bordures fines, accent bleu

## Reste à faire
- Mannequin style manga : torse et bassin en volumes, membres qui s'affinent, mains détaillées
- Couleurs : traits encore tracés à 800 px, à affiner ; tester les aplats à 24 couleurs
- Constellation (fait) : reste à tester ; recherche de formes ou de lettres
- Couleurs automatiques : le trait prend la couleur moyenne de l'image sous le pinceau (aplats par tronçons, blanc ignoré), plus de copier-coller de la photo ; reste à tester la vitesse, le rendu et le timelapse
- Crayon physique (fait) : reste à tester les réglages
- Interface : galerie à aérer, icônes du haut à harmoniser
- Dessin auto (fait) : écran de choix Manga / Croquis / Dessin fini avec aperçus vectoriels, force 1 à 10, passes sur calques séparés. Reste : aperçu réel sur le dessin du projet, tester les 3 profils sur de vraies illustrations, régler la force par défaut
- Interface (fait) : fond gris doux, boutons ronds, curseurs avec − et +, pastille de couleur, galerie (cartes arrondies, Continuer, recherche, filtres), formats illustration. Reste : barre du bas, boutons ronds en haut à droite (sélection, formes, règle, référence), symétrie miroir, feuille Nouveau en sections
- Interface façon ibisPaint / Krita / Photoshop / Illustrator : canevas plein écran, barre du haut fine en icônes, barre d'outils en icônes seules, curseurs verticaux (taille, opacité), panneaux en feuilles glissantes, menu en grille d'icônes [fait : curseurs verticaux taille et opacité, crayon à pointe décalée (4 longueurs, avec aperçu du pinceau : couleur et taille réelles) ; reste : barres en icônes, feuilles glissantes, menu en grille] [fait : plein écran immersif (barres système masquées, le téléphone sert de tablette), bouton qui cache ou montre la barre du bas]
- Gestes : pincer et pivoter faits, tap 2 doigts = annuler et tap 3 doigts = rétablir faits (à tester), appui long = pipette faite (700 ms, activable ou désactivable dans le menu crayon)
- Dessin automatique : hachures d'ombres faites (mode COMPLEX), reste multi-échelles, couches. Cible : (contours multi-échelles, aplats, hachures, ombres, ordre par couches), relier AutoTracer, ColorPass et les calques
- TraceAlgorithm : fait (4 modes, sélecteur Mode avant Vitesse dans le menu dessin auto), multi-échelles fait (grands contours à 300 px, mode COMPLEX), ordre par couches fait (un calque par passe en mode COMPLEX), reste à tester sur de vraies illustrations
- Vitesse du dessin auto : lent, moyen, rapide, max (fait, testé)
- Stabilisateur : fait (5 niveaux, bouton en haut à gauche), à tester
- À ajouter comme ibisPaint, dans la bande du haut : formes géométriques (ligne, rectangle, ellipse), symétrie miroir
- Synchro à deux : pas de bouton ni de socket pour l'instant, à étudier plus tard
- Animation (étape 1 en cours) : AnimationClip.java fait (frames, fps, durée par image, pelure d'oignon, lecture en boucle), pas encore dans l'interface ; reste : timeline, import vidéo en frames, filigrane + export GIF/PNG, squelette et animations de boxe, dessin auto sur frames, son, export MP4
- Animation : FrameStore.java fait (aplatir les calques visibles, enregistrer et relire frame_0001.png), pas encore dans l'interface ; les modes de fusion sont gérés ; reste : AnimationView (timeline, lecture, pelure d'oignon), import vidéo, filigrane, export
- Animation : AnimationFormat.java fait (formats vidéo 16:9 léger et Full HD, 9:16, 1:1 ; 8, 12 ou 24 images/s), distinct des formats papier ; reste : type de projet animation, filtre galerie, feuille Nouveau animation
- Animation : Project.java reconnaît le type animation (dossier animation, champ fps) ; reste : ProjectStore (liste et enregistrement du fps), filtre galerie, feuille Nouveau animation
- Animation : ProjectStore liste le dossier animation et enregistre le fps ; reste : filtre galerie, feuille Nouveau animation, import MP4 en frames (MediaMetadataRetriever), export GIF / PNG / MP4, timeline AnimationView
- Animation : GifEncoder.java fait (GIF animé en boucle, palette fixe 252 couleurs, délai par image) ; limite : peu de niveaux de gris, palette adaptative à faire plus tard ; reste : export PNG, timeline AnimationView, feuille Nouveau animation, filtre galerie, import MP4, filigrane, MP4
- Animation : AnimationView.java fait (image courante, pelure d'oignon rouge avant / bleu après, timeline qu'on fait glisser, lecture en boucle), pas encore branchée ; reste : AnimationActivity (outils de dessin + boutons), feuille Nouveau animation, filtre galerie, import MP4, filigrane, export
- Animation : la carte Animation crée un projet (type animation, une page = une image, formats vidéo 16:9 / 9:16 / 1:1, 12 images par défaut) et ouvre l'espace de travail ; reste : barre animation dans l'espace de travail (ajouter / copier une image, lecture), export GIF, filtre galerie, import MP4, filigrane
- Ma nouvelle tâche

## Build et tests
- Build : uniquement GitHub Actions (`.github/workflows/android.yml`), pas de gradle en local
- Test rapide en local (Termux) : `javac -d /tmp/o` sur TraceAlgorithm, ColorPass, AutoTracer, en filtrant les erreurs `android`

## Build et tests
- Build : uniquement GitHub Actions (`.github/workflows/android.yml`), pas de gradle en local
- Test local (Termux) : javac avec un faux android.graphics.Bitmap dans ~/jt (pas de /tmp sous Termux)

## Méthode de travail (économe en data)
- Tout se fait depuis le téléphone : Termux pour le code, GitHub Actions pour compiler (pas de gradle en local).
- Jamais de gros `cat` : on lit avec `grep -n`, `sed -n 'A,Bp'`, `wc -l`, avec `| cut -c1-120 | head`.
- On modifie avec `sed -i` ciblé et des fichiers courts (`cat > fichier <<'EOF'`), jamais de patch.
- Avant chaque `sed`, on vérifie l'ancre avec `grep -c` (doit afficher 1) pour éviter les doublons.
- Après chaque modification : mettre à jour ce README, puis `git add -A && git commit -qm "..." && git push origin main`.
- Test local rapide : `javac` avec un faux `android.graphics.Bitmap` dans `~/jt` (pas de `/tmp` sous Termux).
- Vérifier le build : `gh run list -L 1` une seule fois (pas de `gh run watch`). Si rouge : `gh run view ID --log-failed | grep "error:" | cut -c1-140 | head -6`.

## Précautions data (forfait mobile)
- Mettre l'économiseur de données : seuls Claude et Termux autorisés en arrière-plan.
- Couper les mises à jour automatiques du Play Store sur données mobiles.
- Faire `pkg update`, les gros clones et le téléchargement de l'APK en Wi-Fi.
- `git clone --depth 1`, `git push` et `gh run list` sont légers : à privilégier.
- Poser des alertes et une limite dans Utilisation des données.

## Installer la dernière version
gh run download ID -n NASTA-PAINT-APK -D ~/jt/apk, copier l'APK dans ~/storage/downloads, puis `termux-open`.
- Refonte (inspirée d'ibisPaint, identité propre) : fond du canevas gris doux bleuté #CDD0D6 (fait, à tester) ; reste : boutons ronds en haut, curseurs avec − et +, barre du bas, feuille Nouveau, galerie en grille
- Refonte : boutons annuler/rétablir ronds, à leur place d'origine (fait, à tester) ; reste : curseurs avec − et +, barre du bas, feuille Nouveau, galerie en grille
- Refonte : boutons − et + sous/sur les curseurs de taille et d'opacité (fait, à tester) ; reste : barre du bas, feuille Nouveau, galerie en grille
- Refonte : le cercle (CircleControl) est supprimé, taille/opacité uniquement par les curseurs verticaux avec − et +, la couleur passe en pastille ronde dans la barre du bas (fait, à tester) ; reste : feuille Nouveau, galerie en grille
- Correctif build : ajout de drawable/bg_btn_round.xml (fond rond des boutons)
- Refonte : formats d'illustration ajoutés (HD, 1:1 2K, 3:4 2K, bannière, vertical webtoon) dans PageFormat.java (fait, à tester) ; reste : galerie en grille, barre du bas
- Refonte : cartes de la galerie arrondies, style bg_card (fait, à tester) ; reste : bandeau Continuer, filtres Manga/Illustration, recherche, barre du bas
- Refonte : bandeau Continuer en haut de la galerie (dernier projet, un toucher pour rouvrir) (fait, à tester) ; reste : filtres Manga/Illustration, recherche
- Refonte : galerie avec recherche par nom et filtres Tout / Manga / Illustration (fait, à tester) ; reste : barre du bas, AutoTracer
- Dessin auto : 3 nouveaux profils MANGA, SKETCH, FINISHED dans TraceAlgorithm, force 1 à 10 (TraceAlgorithm.strength), toutes les passes sur des calques séparés (fait, pas encore dans l'interface) ; reste : cartes de choix avec aperçus vectoriels et curseur de force

## Animation : nouvel affichage (04/12/2026)
- Écran d'animation refait dans l'esprit de Clip Studio / Krita : palette grise sobre, un seul accent bleu, sans néon.
- Timeline avec règle graduée, vignettes des images, tête de lecture et défilement au doigt.
- Barre de transport à icônes : précédent, lecture/pause, suivant, boucle, pelure d'oignon, vitesse (i/s).
- Scène sur feuille blanche avec ombre ; pelure d'oignon activable.
- Boutons d'action : Dessiner, + Image, Export GIF.

- Animation : AnimTimeline + CellStore branchés (affichage de la bande et export GIF passent par compose(), la piste « Calque 1 » reprend les pages) ; reste : plusieurs pistes (atelier à brancher sur la piste active), enregistrement de timeline.txt

- Animation : export MP4 (Mp4Encoder, 720p max, une image par page avec sa durée) dans le menu ⋮ ; import vidéo via le bouton Vidéo

- Animation : son (piste audio via le menu ⋮, lecture synchronisée, export MP4 avec audio m4a ou aac) et exemple d animation (bouton Exemple dans Nouvelle animation) ; export MP4 : le fichier est maintenant finalisé avant l enregistrement

- Animation : Paramètres d animation façon ibis (images par seconde avec - et +, lecture boucle / aller-retour / une fois, pelure d oignon : mode, nombre, première et dernière opacité, couleurs passé et futur) ; réglages gardés pour toutes les animations, sauf la vitesse (par animation)

## Règles de travail
1. Économe en quota : jamais de gros `cat`. On lit avec `grep -n`, `sed -n 'A,Bp'`, `wc -l`, toujours suivis de `| cut -c1-120 | head`.
2. Modifications : `sed -i` ciblé ou petits fichiers créés avec `cat > fichier <<'EOF'`. Jamais de patch. Avant chaque `sed`, vérifier l'ancre avec `grep -c` (doit afficher 1).
3. Un seul bloc de commandes à la fois. On attend « ok » avant le suivant.
4. Après chaque modification : mettre à jour le README.md, puis `git add -A && git commit -qm "..." && git push origin main`.
5. Travail à deux : toujours `git pull --rebase origin main` avant de commencer et avant de pousser.
6. Build uniquement par GitHub Actions. `gh run list -L 1` une seule fois (pas de `gh run watch`). Si rouge : `gh run view $(gh run list -L 1 --json databaseId -q '.[0].databaseId') --log-failed | grep "error:" | cut -c1-140 | head -6`.
7. Test local : `javac` dans ~/jt (pas de /tmp sous Termux). Les erreurs « package R does not exist » sont normales hors build Android.
8. Design : un seul style, palette et dimensions dans un seul endroit (colors.xml et Ui.java). Pas de couleurs vives en dur. Pas d'emoji : des icônes vectorielles (SVG) cohérentes. On copie les idées des autres apps, jamais leurs icônes ni leur code.
9. Fiabilité : on ne déclare pas « c'est fini » avant que le build soit vert. Claude lit le code, pas l'écran : le rendu se vérifie sur le téléphone.
10. Data : clones, APK, images et mises à jour uniquement en Wi-Fi.
11. KruxAI : remplacer tous les emoji par des SVG « pro », hiérarchie visuelle claire, contrastes noir/blanc et blanc/noir vérifiés.
12. KruxAI, reste à faire : écran Paramètres, accessibilité, contrastes.

## Style : noir, blanc, transparent
- Palette unique dans Ui.java : fond noir doux, surfaces en blanc translucide, texte blanc cassé. Pas de bleu d'accent.
- Boutons à 3 niveaux : principal (fond blanc, texte noir, un seul par écran), secondaire (transparent, bordure blanche à 24 %), discret (texte seul).
- Arrondis : discrets (4 dp max), jamais de cartes arrondies autour des œuvres ; pilule seulement pour les filtres et la recherche.
- Couleur seulement quand elle sert : pelure d'oignon (rouge avant, bleu après) et suppression (rouge).
- Sélection : fond blanc à 12 % + coche, jamais la couleur seule.
- Pas d'emoji. Icônes vectorielles cohérentes. On s'inspire des autres apps, on ne copie ni leurs icônes ni leur code.

## Écran Nouveau projet (à coder)
- Structure type ibis : liste de tailles par groupe, zone Personnalisé (largeur et hauteur en px, verrou des proportions), résolution 72 / 150 / 300 dpi, bouton Créer.
- Manga à 300 dpi : A4 2480 x 3508, B5 2150 x 3035, A5 1748 x 2480. Illustration et Animation : formats de PageFormat et AnimationFormat.
- Plus de nom demandé : le projet se crée sous « Sans titre N », renommable depuis la galerie (appui long).

## Reste à faire (ajouts du 04/12)
- Symétrie miroir : fait (symmetry, mirrorOf, undo groupé via twin, bouton symBtn, axe affiché) ; reste à tester sur appareil
- Formes (ligne, rectangle, ellipse) : fait (shapePoint dans DrawingView, bouton shapeBtn en cycle, icône ic_shapes) ; reste : aperçu pointillé, formes remplies, règle et guides, export PNG / JPG
- Barres taille et opacité : fond noir retiré (transparent), ombre sur les valeurs ; icônes taille et opacité contourées en sombre
- Migrer vers Ui.java écran par écran : dessin, galerie, création, animation. Icônes : plus de rouge ni de jaune vifs.
- Travail à deux avec Ashira : toujours git pull --rebase avant de pousser, et se mettre d'accord sur le style noir, blanc, transparent.

## Écran de départ (atelier, 04/12/2026)
- Raccourcis Manga / Illustration / Animation en haut, œuvres en feuilles nues (sans carte arrondie), barre du bas façon ibisPaint : Galerie, Nouveau, Tutoriels.
- Reste : logo en trait de pinceau, vraies feuilles de papier crème, filtres, état vide.

## Moteur d'animation (04/12/2026)
- AnimTimeline.java : grille calques x images (une cellule = un dessin tenu sur plusieurs images), pistes visibles avec opacité, insertion et suppression d'images, enregistrement en texte. Pas encore branché : remplacera AnimationClip + FrameStore (images aplaties).
- Reste : un PNG par cellule sur disque, cache de lecture, pelure d'oignon, export GIF / PNG / MP4 depuis la grille, nouvel écran d'animation (l'actuel sera supprimé).
- Nouveau projet : le nom est facultatif, vide = « Sans titre N » (ProjectSetupActivity).

## Nouvelle toile (façon ibis, 04/12/2026)
- Le « + » ouvre NewCanvasActivity : tailles Écran et Papier (A4, A5, B4, B5 avec dpi au tap), Personnalisé, liens Manga et Animation. Aucun nom : un tap crée « Sans titre N ». Limite 9 millions de pixels.

## Symétrie miroir (04/12/2026)
- Bouton en haut à gauche, à côté du stabilisateur, avec axe vertical affiché (fait, à tester). Crayon et gomme seulement.

## Animation : stockage de la grille (04/12/2026)
- CellStore.java : un PNG par cellule, cache de lecture, composition d'une image, timeline.txt. Pas encore branché ; reste : pelure d'oignon, export depuis la grille, nouvel écran.

## Curseurs taille et opacité (04/12/2026)
- Horizontaux en bas de la toile, avec icône, valeur, − et + (fait, à tester).
- Animation : boutons ronds à icônes (fait, à tester).

## À faire : pour un dessin au top
- Annuler / rétablir : les garder en bas à gauche.
- Pression et vitesse du trait (épaisseur variable, bouts effilés).
- Stabilisateur réglable plus fin, avec correction des courbes.
- Formes : ligne, rectangle, ellipse ; trait maintenu = forme redressée.
- Règles : droite, parallèle, concentrique, perspective 1 à 3 points.
- Calques : écrêtage, verrou de transparence, dossiers, calque de référence pour le remplissage.
- Remplissage : fermeture des petits trous, extension sous le trait.
- Sélection : déplacer, redimensionner, pivoter, copier.
- Symétrie : axe horizontal et radial.
- Brosses : crayon, encrage, aérographe, aquarelle ; réglages enregistrables.
- Pipette avec loupe, couleurs récentes, palettes.
- Export PNG (fond transparent), JPG.
- Sauvegarde automatique et récupération après fermeture.
- À vérifier sur téléphone : curseurs, bande d'images, boutons + / lecture / menu.
- Panneau latéral : Enregistrer sur le téléphone + Retour ; le bouton retour d'Android ouvre le panneau, seul Retour du panneau quitte (fait, à tester)
- Soleil réécrit : disque dégradé + couronne + rayons, 3 couches d'ombrage (propre, portée, lumière rasante) calculées en basse résolution dans un thread (fait, à tester)

## Nouveautés (décembre 2026)

- **Couleurs plus fidèles** : jusqu'à 24 couleurs réelles, analyse à 1600 px
- **Crayon physique** : activable, distance, inclinaison, taille et pointe réglables
- **Constellation** : poser des étoiles, les relier, valider avec son pinceau
- **Couleurs automatiques** : peindre avec les couleurs de l'image
- **Écran de dessin** : la barre d'outils ne chevauche plus les curseurs

## Filigrane et barre du bas (11/12/2026)
- Filigrane : Watermark.java (icône + NASTA PAINT · VIRTIX STUDIO, bas droite), activé par défaut, appliqué dans PhoneSaver. Réglage caché : appui long sur le bouton qui masque la barre du bas (espace de dessin). Reste : partage et export GIF.
- Barre noire du bas de la galerie masquée (visibility gone), bouton + (fabAdd) affiché à la place. Reste : Tutoriels n'a plus d'entrée.
- Prochain : export 2K / 4K / 8K + éclaircir, import d'image 3 modes, AutoTracer netteté.

## Export en taille et éclaircir (11/12/2026)
- ExportDialog.java : choix origine / 2K / 4K / 8K + case Éclaircir (contraste et luminosité), ouvert par « Enregistrer sur le téléphone ». Agrandissement lissé (pas de détails en plus). OutOfMemory géré par un message.
- Watermark dessine en place si le bitmap est modifiable (économie de mémoire en 8K).
- Reste : netteté AutoTracer, import d'image 3 modes, suppression d'arrière-plan.

## Netteté AutoTracer (11/12/2026)
- TracePrep.java : étirement du contraste (2 % / 98 %) + accentuation (unsharp mask) avant le flou et le Sobel. Réglage TracePrep.force (0 = off, 1 = normal, 2 = fort), pas encore dans le menu. Reste : à tester sur images floues et photos nettes, curseur Netteté dans le menu dessin auto.

## Mode Illustration (11/12/2026)
- IllustrationFx.java : photo réduite à 320 px, lissage qui garde les contours (2 passes), teintes par pas de 15°, saturation +30 %, ombres en 3 à 5 paliers selon la force (cel shading). Couleurs réinterprétées, pas fidèles à la photo.
- TraceAlgorithm.Mode.ILLUSTRATION : aplats (5 à 10 couleurs), encre (coarse), ombres hachurées, un calque par passe. 4e carte dans AutoStylePicker (icône de Dessin fini réutilisée).
- Reste : tester sur portraits et paysages, icône dédiée, variantes Manga N&B / Fan art couleur, vérifier que 4 cartes tiennent à l'écran.

## Import d'image : 3 modes (11/12/2026)
- ImageImporter : boutons Vue / Perspective / Étirer au-dessus de Annuler/Valider. Étirer : poignées au milieu des côtés (sw, sh, symétrique autour du centre). Perspective : 4 coins libres (pq), aperçu en drawBitmapMesh 16x16, rendu final en setPolyToPoly. Quitter Perspective l'annule.
- Reste : page déplaçable (2 doigts hors de l'image), bouton Réinitialiser, flou de l'aperçu perspective sur grande image.

## Import : page déplaçable, reset, netteté au menu (11/12/2026)
- Import d'image : champ xmode (le champ mode existait déjà). Deux doigts hors de l'image = déplacer et zoomer la page (DrawingView.zoomPage) ; en mode Perspective deux doigts agissent toujours sur la page. Bouton ↺ = resetAll.
- Dessin auto : question Netteté (Désactivée / Normale / Forte) avant Vitesse, règle TracePrep.force.
- Reste : suppression d'arrière-plan (demain), icône dédiée au mode Illustration, tests sur téléphone.
- Guides de page manga : fait (bouton guideBtn : cadre de sécurité à 6 % et ligne de coupe en pointillés à 2 %, DrawingView.guides) ; reste à tester, réglages de marges par format, grille de cases
- Pinceaux manga : fait (G-pen, Maru-pen, pinceau encre, mapping pen, crayon graphite, feutre, aérographe ; pointes fines au début et à la fin du trait via Brush.taperIn / taperOut / tipMin, listés en premier dans BrushPicker) ; reste à tester, aperçu avec pointes dans le sélecteur, pression du stylet
- Barre du haut : boutons sans pastille (icônes seules à contour sombre, ripple discret), bouton Pinceaux ajouté avec les autres (topBrushBtn), icône stabilisateur vectorielle ; reste : barre du bas sans fond noir, icônes à harmoniser

## Reste à faire (ajouts du 11/12)
- Panneau d'outils (texte, cadres, remplissage, etc.) : s'ouvre en longue bande au bord de l'écran, style pro, fond blanc ou transparent, plus de noir ; à coder
- Barre du bas : retirer le fond noir (#E60B0B0C), icônes seules qui flottent sur le canevas ; doublon du bouton Pinceaux retiré (fait 11/12 : seul le bouton du bas reste)
- Pinceaux : tester les pointes fines du G-pen et du Maru-pen, aperçu des pointes dans le sélecteur, pression du stylet
- Formes : aperçu en pointillés, formes remplies
- Couleurs automatiques : tester le rendu en aplats (seuil du blanc 235, longueur des tronçons)
- Confort manga : miroir de la vue, trames (screentones), transformation de la sélection, marges des guides en mm par format

## Confort manga : croquis bleu et noir / blanc (11/12/2026)
- Calque croquis : bouton en haut (sketchBtn). Le calque sélectionné s'affiche en bleu à moitié transparent, est ignoré à l'export et dans les frames d'animation, et est enregistré dans le projet (champ `sketch`).
- Bascule noir / blanc : bouton en haut (bwBtn), un tap pour passer du noir au blanc ou l'inverse, la pastille suit.
- Limite : l'état du bouton croquis ne suit pas encore le changement de calque.
- À tester sur téléphone.

## Correctif build (11/12/2026)
- Erreur AAPT `attr/selectableItemBackgroundBorderless not found` : l'app n'utilise pas AppCompat. Toujours écrire `?android:attr/selectableItemBackground...`, jamais `?attr/...`.

## Sélecteur de pinceaux redessiné (11/12/2026)
- BrushPicker : feuille du bas (70 % de l'écran), fond noir doux, arrondi 4 dp en haut, poignée, en-tête « Pinceaux » + nombre, « Fermer » discret.
- Une ligne par pinceau : nom à gauche, trait blanc sur fond transparent à droite ; pinceau actif = fond blanc 12 % + coche (ic_check).
- Reste : catégories (crayon, encrage, aérographe...), recherche, pointes G-pen / Maru-pen à tester.

## Sélecteur de pinceaux façon ibisPaint (11/12/2026)
- BrushPicker : feuille du bas (70 %), fond noir doux, arrondi 4 dp en haut, poignée, « Fermer » discret.
- Onglets en pilule « Récents » (8 derniers pinceaux, SharedPreferences `nasta_brushes` / `recent`) et « Tous ». Récents s'ouvre par défaut s'il n'est pas vide.
- Chaque ligne : nom en petit au-dessus, grand trait d'aperçu blanc sur toute la largeur ; pinceau actif = fond blanc 12 % + coche (ic_check).
- Reste : catégories (crayon, encrage, aérographe), favoris, recherche, aperçu à la taille réelle du pinceau.

## Panneau Pinceau façon ibisPaint (11/12/2026)
- Panneau flottant au-dessus de la barre du bas : « Pinceau (N) », grand aperçu du pinceau actif sur damier avec son nom, recherche, colonne de catégories à gauche (Récents, Tout, Encre, Croquis, Aérographe, Aquarelle, Formes, déduites du nom), liste à droite (trait au-dessus, nom dessous, actif = blanc 12 % + coche).
- Toucher un pinceau le choisit sans fermer le panneau ; 8 derniers pinceaux gardés dans Récents (SharedPreferences `nasta_brushes`).
- Épaisseur (1 à 200 px) et Opacité (%) en bas, curseur + boutons − et +. refreshToolSliders n'est plus private : il est appelé à la fermeture.
- Reste : icônes vectorielles pour les catégories, favoris, réglages d'un pinceau (bouton >), panneau Couleur façon ibis (roue + carré, RVB / HSB, palette).
