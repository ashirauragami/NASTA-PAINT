# NASTA PAINT

Application Android de dessin : illustration, manga et animation. Time-lapse, tracé automatique.

## Animation
- Images, pelure d'oignon, bande de miniatures, lecture (boucle, aller-retour, une fois)
- Moteur AnimTimeline + CellStore branché ; piste « Calque 1 » = les pages
- Export GIF et MP4 (avec audio m4a ou aac), import vidéo, piste audio, exemples d'animation avec son, audio converti en AAC
- Paramètres d'animation
- timeline.txt enregistré dans le dossier du projet à chaque reconstruction de la timeline (AnimationActivity.rebuild)
- À faire : plusieurs pistes (atelier à brancher sur la piste active), relecture de timeline.txt à l'ouverture

## Enregistrer (fenêtre d'export)
- Fenêtre sobre : puces Format (PNG, JPG, WebP) et Taille (Origine, 2K, 4K, 8K), bascule Éclaircir, bouton « Enregistrer l'image »
- Section « Projet modifiable » : .NPF (complet) et .NVP (léger), exportés depuis l'atelier (NastaArchive.exportProject, résultat reçu par WorkspaceActivity)
- PhoneSaver.save accepte png, jpg (fond blanc) et webp

## Création d'une animation
- Écran plein écran AnimSetupActivity (plus de petite fenêtre) : Départ (Vierge ou Exemple), Nom, Toile (6 formats dont Personnalisée en pixels), images par seconde (6, 8, 12, 15, 24, 30), pelure d'oignon (mode, nombre, couleur avant et après)
- Le résultat revient à CreateTypeActivity (onActivityResult, code 91) qui crée le projet ; les réglages de pelure sont enregistrés dans les préférences « nasta »
- À faire : partir d'un projet existant, fond transparent ou coloré, nouveaux exemples (cycles de course et de parole, mascotte)

## Modèles 3D (étape 1)
- Model3DActivity : moteur OpenGL ES 2 maison, sans bibliothèque ; maillages codés à la main (cube, tasse avec anse, maison) ; rotation au doigt, zoom en pinçant ; entrée « Modèles 3D » dans le panneau latéral de l'atelier
- À faire : chaussure, main, mannequin 3D articulé avec poses, référence 3D sous le dessin, puis animation 3D

## Image de référence
- Panneau en bas (sans assombrir l'écran) : opacité, taille, rotation, miroir, verrouillage (les touches passent au dessin), niveaux de gris, fond blanc ou transparent, changer, masquer ou afficher, supprimer
- Le pincement met aussi à jour la taille du panneau
- À faire : plusieurs références en liste, références 3D (Modèles 3D) au même endroit

## Animation 3D (étape 2)
- Anim3DActivity : mannequin 3D articulé (bassin, torse, tête, bras, jambes, mains, pieds), 18 réglages en 7 groupes, sol de repère, rotation au doigt et zoom en pinçant
- Images clés : ajouter, supprimer, naviguer, lecture en boucle avec mouvement fluide, 3 vitesses ; préréglages « Marche » (4 poses) et « Neutre »
- Réutilise le moteur de Model3DActivity (Mesh) ; entrée « Animation 3D » dans le panneau latéral de l'atelier
- À faire : export des poses en images sous le dessin et vers la timeline d'animation, doigts des mains, chaussures détaillées, course, saut, import de modèles

## Règles de travail
1. Économe en quota : pas de gros `cat`, lire avec `grep -n`, `sed -n`, `wc -l`.
2. Modifications par `sed` ciblé ou petits fichiers, ancre vérifiée avant. Jamais de patch.
3. Après chaque modification : mettre à jour ce README, puis commit et push. `git pull --rebase` avant.
4. Build par GitHub Actions seulement, `gh run list -L 1` une seule fois. Pas « fini » avant le vert.
5. Wi-Fi uniquement pour clones, APK et mises à jour.

## Build
GitHub Actions publie l'APK : artefact `NASTA-PAINT-APK`.

## Accueil v2.0.9
- Nouvel écran d'accueil clair : logo en cases de manga animé, titre NASTA en police carrée (Russo One), boutons Galerie et virtix comics, réseaux sociaux, politique de confidentialité, à propos, réglages (tutoriel).
- Liens modifiables côté serveur : éditer `links.json` à la racine du dépôt (clés : comics, tiktok, facebook, instagram, x, reddit, youtube, privacy, about). L'appli le relit au plus toutes les 6 h.
- Permission INTERNET ajoutée.
EOF 


cat >> README.md <<'EOF'

## Accueil v2.0.9
- Nouvel écran d'accueil clair : logo en cases de manga animé, titre NASTA en police carrée (Russo One), boutons Galerie et virtix comics, réseaux sociaux, politique de confidentialité, à propos, réglages (tutoriel).
- Liens modifiables côté serveur : éditer `links.json` à la racine du dépôt (clés : comics, tiktok, facebook, instagram, x, reddit, youtube, privacy, about). L'appli le relit au plus toutes les 6 h.
- Permission INTERNET ajoutée.

## Journal des changements

- Trames et effets : icônes vectorielles (punaise, étoile) à la place des emojis

- Panneau « Trames et effets » à onglets (trames, speed lines, onomatopées, bulles, effets) avec favoris épinglables

- Aperçu en direct dessiné dans le calque actif : la gomme ne masque plus les autres calques, le pinceau respecte l’opacité du calque

- Pinceau « Pixel art » : carrés nets alignés sur une grille (taille = taille du pixel)

- Accueil : raccourcis Manga, Illustration, Animation retirés (le + de la barre crée)
- Accueil : raccourcis Manga, Illustration, Animation retirés (le + de la barre crée)
- Visionneuse : rotation à deux doigts, double tap remet à plat
- Filigrane : plus de capsule ni de trame diagonale, logo et nom plus petits avec ombre légère
- Import ibisPaint : le .ipv n'est pas lisible (ni zip ni zlib), on passe par le PSD ; formats maison prévus : NPF (précis) et NVP (léger)
&
- Accueil : fond blanc et titre Nasta, selon la maquette
- Réglages : suggestion de fonctionnalité par mail (virtixstudio@gmail.com)
- Accueil : palette passée en noir et blanc purs, sans gris-bleu
- Galerie : menu des options, Supprimer en rouge, Renommer, accès Virtix Comics
- Galerie : nouvelle barre du bas (globe, +, lecture, crayon, trois points), options grisées sans sélection

- Barre du bas de l'animation alignée sur Ibis : retrait des icônes ♪ et ⚙ (écran d'animation toujours accessible via le menu ⋮)

- Barre du bas de l'animation : retrait des flèches ↓ et ← et des icônes ♪ et ⚙ (retour via le geste système)

- Import image : bouton « Sans fond noir » (rend transparents les pixels quasi noirs)

- Écran de dessin façon Ibis, lot 1 : fond gris neutre autour du canevas, barre du bas gris foncé opaque

- Barre du bas façon Ibis : pastille couleur damier + triangle de couleur, taille collée en bas à droite du rond

- Animation : export GIF/MP4 depuis l atelier (AnimationExporter), le bouton Enregistrer devient Exporter l animation ; plus d écran intermédiaire

- Crayon physique : le rond flottant à gauche du canevas est supprimé, l accès se fait uniquement par le panneau latéral

- Tracé auto : nouvelle étape « Filtre » (fond uniforme, traits fins, noir et blanc net, traits pâles) avant le trait et la précision

- Tracé auto : l étape Filtre affiche un aperçu en direct sur le canevas (fenêtre en bas, sans fond assombri)

- Cases : réouverture sur le calque Cases existant (plus de nouveau cadre ni de réglages à chaque fois) ; pour repartir de zéro, supprimer le calque Cases

- Formes géométriques : le bouton forme ouvre un petit panneau de sélection (libre, ligne, rectangle, ellipse) au lieu de défiler

- Trames : sélecteur façon Ibis (panneau sombre, catégories à gauche, liste avec aperçu, rond couleur et + pour remplir, menu ⋮ pour recolorer les trames posées)

- Trames : aperçu du trait en direct pendant le glissé, trame et couleurs mémorisées (ligne surlignée, nom dans le libellé de l outil), « Quitter la trame » dans le menu ⋮

- Pinceaux style ibisPaint ajoutés (16 « Nasta · … » : plume, feutre, digital, gel, aérographe, rond, plat, éventail, crayons, pastel, craie, aquarelle, huile, acrylique, marqueur), pour que les utilisateurs d'ibisPaint ne réapprennent pas l'outil.

## Reste à faire

Quota de travail avec Claude à 93 % le 13 décembre 2026 : avancer par petites unités.

- Écran de création unique : animation, illustration, manga, série, dossier (fusion de NewCanvasActivity et CreateTypeActivity)
- Écran de création unique : Série branchée, Dossier créé (répertoire seulement, affichage galerie à faire)
- Vérifier le build de la barre du bas de la galerie (globe, +, lecture, trois points, crayon)
- Galerie : affichage en grand, vue détails façon explorateur (lignes triables, panneau d'informations), grille en option, sans les trois barres en haut à droite
- Thème clair et sombre : alpha sur l'accueil seulement, à étendre aux autres écrans
- Accueil : coller à 100 % à la maquette (police, « Paint 2.0.9v » collé sous « Nasta »)
- Liens « confidentialité » et « à propos » vides dans links.json
- Tester la suggestion de fonctionnalité (mail vers virtixstudio@gmail.com)

- Fait (13/12/2026) : palette d outils noir et blanc repliable (ouverture par le bouton crayon, fermeture au choix d un outil) ; note et engrenage uniquement dans la barre du bas de l animation
- Import vidéo : extraction de frames accélérée (getScaledFrameAtTime + OPTION_CLOSEST_SYNC)

- Fait (13/12/2026) : sélecteur de pinceaux en panneau du bas (liste, aperçu du trait, pinceau actif entouré en bleu) ; plein écran via le bouton de masquage : cache barre du bas, curseurs et palette d outils

- Fait (13/12/2026) : panneau de pinceaux flottant (aperçu du pinceau actif, liste, curseurs épaisseur et opacité intégrés, synchronisés avec ceux de l ecran)

- Fait (13/12/2026) : palette d outils (collée à gauche, grise, étiquette sous chaque icône, outil actif en bleu)

- Fait (13/12/2026) : accueil avec fond noir et blanc type BD (papier, trame de points aux coins, cadre de page)

- Fait (15/12/2026) : barre du bas de la galerie en noir pur, opacité grisée 0.4 ; le crayon se retourne de 180° quand la gomme est sélectionnée

- Fait (16/12/2026) : lasso avec remplissage translucide en temps réel pendant le tracé

- Fait (16/12/2026) : barre du bas, nombre de calques affiché sur l icone calques

- Fait (16/12/2026) : barre du bas, rond noir avec la taille du pinceau avant la couleur

- Fait (16/12/2026) : barre du bas, couleur en carré arrondi comme Ibis

- Fait (16/12/2026) : barre du bas, fleche retour a droite comme Ibis (appelle onBackPressed)

- Fait (16/12/2026) : menu des options, Dupliquer (copie de lœuvre, titre « … copie »)

- Fait (16/12/2026) : galerie, le bouton lecture lance lanimation sur le canevas pour les oeuvres animees (time-lapse sinon)

- Fait (16/12/2026) : mannequin, bouton Suite dimages (projets animation seulement) : 6/12/24 poses consecutives ajoutees en fin de projet, une pose par image

- Fait (16/12/2026) : import video plus rapide (extraction en parallele, compression PNG hors verrou) avec barre de progression

- Fait (16/12/2026) : ColorAuto, colorie les zones fermees du trait avec une image de reference (nouveau calque)

- Fait (16/12/2026) : animation plus rapide (pelure d'oignon sur le canevas, images precedente/suivante, appui long sur une miniature, ajout d'image sans rechargement)

- Fait (16/12/2026) : mannequin, animations Marche et Direct de boxe (12 images, poses intermediaires)

- Fait (16/12/2026) : ecran Nouveau avec sections Illustration et Impression, nouveaux formats, import d'une photo

- Import d image : mode Maillage (grille 4x4 de points glissables)
- Import d image : panneau a curseurs (X, Y, zoom, angle) en mode Vue
- Import d image : options Repeter, Lisse, Cadre et curseurs resynchronises
- Import d image : options Repeter, Lisse, Cadre, curseurs resynchronises
- Polices : telechargement Google Fonts (OFL) depuis la galerie, recherche en direct, stockees dans files/fonts
- Polices : navigateur integre (recherche Google), telechargements .ttf/.otf/.zip ajoutes directement dans l app
- Fix fuite mémoire : bitmap source du remplissage de trame libéré, file de snapshots timelapse limitée à 4.
- Trame au pinceau : en glissant le doigt avec une trame active, la trame se peint sur la zone (un simple tap remplit toujours).
- Gomme : les aperçus de crayons se retournent quand la gomme est active.
- Bouton gomme déplacé de la barre du bas vers le panneau latéral.
- Bouton de masquage des outils en haut à droite : plus grand, flèche qui se retourne.
- Masquage des outils : annuler/rétablir et bouton crayon deviennent semi-transparents.
- Dessin automatique : zoom/rotation/déplacement de la vue autorisés ; import d'image : rotation de la page à deux doigts hors de l'image.
- Import vidéo : extraction des images exactes (OPTION_CLOSEST) au lieu des keyframes, fini l'effet diaporama.
- Import vidéo : décodage MediaCodec d'une traite (FrameFeed), repli image par image si échec.


- Fait (18/12/2026) : formats fermés Virtix Studio, NPF (précis : tout le projet, calques, audio) et NVP (léger : pages WebP, sans calques) ; contenu chiffré, en-tête maison ; Importer / Exporter dans l'écran du + ; écran Nasta File supprimé

- Fait (18/12/2026) : import ibisPaint via PSD (8 bits RGB, calques bruts ou RLE) dans l'écran du + : nom, visibilité, opacité, modes Multiplier/Écran/Superposition/Obscurcir/Éclaircir/Addition ; groupes aplatis, calques texte non gérés ; le .ipv reste illisible

- Fait (18/12/2026) : panneau latéral, le crayon remplace la gomme (même bouton crayon / gomme), ColorAuto avec sa propre icône, bouton Retour du panneau supprimé (doublon de la flèche du bas) ; galerie, un seul appui ouvre directement le projet (dessin ou animation)

- Fait (18/12/2026) : le crayon flottant à gauche (réglage Crayon physique : distance, angle, taille) est caché de l'écran de dessin et d'animation ; il est dans le panneau latéral (›), sous « Crayon / Gomme »

- Fait (18/12/2026) : ouverture plus rapide, la page n'est plus décodée deux fois quand il y a des calques ; miniatures et pelure d'oignon chargées juste après l'affichage de la page

- Fait (18/12/2026) : barre du bas (sans la flèche du milieu) : swap Stylo / Gomme avec une nouvelle icône maison (crayon, gomme et flèches d'échange), pinceau, taille, couleur, calques, retour ; le bouton crayon seul est retiré de la barre ; même icône dans le panneau latéral

- Fait (18/12/2026) : import d'image : maillage lissé (courbe cubique par les 16 points, grille 24x24, aperçu et rendu identiques), le reste de l'interface est masqué pendant l'import (seuls la page, annuler/rétablir et le panneau restent), poignée pour replier les curseurs

## Télécharger l'APK (Termux)

```bash
cd ~/nasta-paint
ID=$(gh run list --status success -L 1 --json databaseId -q '.[0].databaseId')
rm -f /sdcard/Download/NASTA-PAINT/app-debug.apk
gh run download "$ID" -n NASTA-PAINT-APK -D /sdcard/Download/NASTA-PAINT
ls -l /sdcard/Download/NASTA-PAINT
```
- Animation : barre du bas et bande de frames transparentes
- Animation : barre du bas et bande de frames transparentes
- Trames : pois alignés, losanges, anneaux. Pinceaux : marqueur, pinceau sec, crayon de couleur, lavis, stylo gel, poussière

## Compiler sans Gradle (Termux)
> **Expérimental** : le d8 de Termux plante pour l'instant sur AutoTracer$1 (NullPointerException). En attendant, utiliser les APK de GitHub Actions (gh run download).

Le projet n'a aucune dépendance externe : on peut compiler directement avec les outils du SDK.

Prérequis : `pkg install aapt2 apksigner dx zip` (+ javac, d8, zipalign) et `ANDROID_HOME` pointant vers le SDK (platforms/android-35 ou proche).

Commande, depuis la racine du dépôt :

    ./nasta-build.sh

L'APK signé sort dans `Download/NastaPaint-local.apk` (même clé que GitHub Actions, il s'installe par-dessus l'app). Le script affiche chaque étape (1/7 à 7/7) : ressources, liaison, javac, d8, ajout du dex, zipalign, signature.
- Menu d'outils : retrait du doublon Crayon/Gomme (déjà dans la barre du bas) ; les deux « Cases » fusionnées en une seule (cases libres, ou 2/3/4/6 cases), l'icône à points reste réservée à Remplissage de trame
- Réglage taille/opacité : aperçu du trait en direct (damier pour voir la transparence) ; bouton couleur masqué quand la gomme est active
- Outil Transformer (menu en grille) : déplacer, agrandir, tourner, déformer le calque actif, avec le cadre de l'import d'image ; si le calque ne peut pas être remplacé, le résultat est ajouté en nouveau calque
- Flèche de sortie de l'atelier : fond sombre arrondi, reste visible avec la barre du bas transparente
- Menu en grille : bouton « Quitter l'atelier » (icône retour) remis
- Fix NPE animPlayBtn (clic boutons animation, FrameStrip)
- Galerie : le clic sur une oeuvre ouvre PreviewActivity (style Ibis Paint)
- Galerie : clic sur oeuvre = panneau (miniature, Modifier/Lecture/Options), glisser gauche/droite pour changer d'oeuvre
- Stabilisateur : petit panneau déroulant (comme les formes) au lieu du dialogue central
- Pinceaux et trames : même fenêtre, collée en bas, qui monte du bas vers le haut
- Flèche de masquage déplacée dans la barre du bas (après le pinceau) ; elle reste visible quand le reste est masqué
- Barre du bas : boutons sans fond (icônes en lignes seulement, style Ibis), sauf le bouton de couleur
- Cases : sélection d'une case (tap) ou de toutes (bouton Toutes), comme Ibis Paint
- Modèles 3D : panneau de références à onglets (Chaussures, Accessoires, Objets, Éléments, Armes, Mains, Décor), catalogue dans ModelCatalog.java
- Rendu 3D : éclairage par pixel (2 lumières, reflet, liseré), matières par objet, MSAA 4x, maillages en VBO mis en cache
- Modèles 3D : chargeur OBJ (assets/models), couleurs par pièce, maison, arbre, sapin, palmier, forêt
- Modèles 3D : chargeur OBJ (assets/models), couleurs par pièce, maison, arbre, sapin, palmier, forêt
- Modèles 3D : chargeur OBJ (assets/models), couleurs par pièce, maison, arbre, sapin, palmier, forêt
- Modèles 3D : visionneur WebView + Three.js (glTF, GLB, FBX, OBJ, DAE, STL, PLY), téléchargement depuis Poly Haven (ModelBrowser), copie dans Download/NASTA-PAINT/Modeles ; polices copiées dans Download/NASTA-PAINT/Polices ; ancien rendu procédural conservé sous « Formes 3D »

- Correctif : le bouton Retour du panneau latéral quitte bien l’atelier

- Série : création de 2 à 100 pages, export ZIP (PNG, JPG, WebP) ou PDF avec pages numérotées

- Trame : la vraie trame s’affiche en direct pendant le glissé

- Modèles 3D : six personnages habillés intégrés

- Modèles 3D : import d’un personnage depuis le téléphone

## Termux
Compiler avec le JDK 17 : le d8 de Termux plante avec javac 21.

APK compilé : Download/NASTA-PAINT/NASTA-PAINT.apk (les anciens sont supprimés).

Série : chapitres et pages au choix, un projet par chapitre.

Vue plein écran des dessins avec Modifier, Time-lapse et menu en bas.

Outil Cases : barres masquées pendant le traçage.

Texte au-dessus du clavier, barres masquées, accents bleus (cases et texte).

Rouges remplacés par du bleu dans toute l’interface.

Bulles et onomatopées dans l’outil Texte.

Sons dessinés, bulles double et anguleuse, voix forte.

Retour rapide : sauvegarde en arrière-plan.

Aperçu des polices. Mouvements 3D et réglage d’ampleur.

Outil Lignes de vitesse : focus, parallèles, croisées, explosion.

## Modèles 3D
- Cube, Tasse et Maison : modèles Blender dans `app/src/main/assets/models/` (matériaux lus via `usemtl r,g,b,brillance,dureté`).
- « Vers calque » (écran Formes 3D) : la vue actuelle devient un calque « 3D » à fond transparent, pour dessiner par-dessus.
- Studio Soleil : mode Hachures (croisées selon l'ombre).
- Onomatopées filtrées (FR, EN, JP) et mannequins 3D (onglet Modèles).
- Favoris (appui long) : bulles, onomatopées, trames.
- Studio 3D séparé (écran de création) : modélisation, animation, import .obj.
- Texte : suit le zoom de la page pendant la saisie.

- Mode papier v1 : grain, lumière et pli (menu en grille > Papier)

- Panneau latéral défilant ; Retour deux fois pour quitter l’atelier.

- Menu d'outils : étiquettes visibles (Remplir, Lasso, Texte, etc.), « Texte » étiqueté, outils rangés sur 2 colonnes avec défilement.
- Pinceaux pixel art à grille fixe : « Pixel · 1 px », 2 px, 4 px, 8 px (en fin de liste).
- Histoires : écran d'écriture (liste, éditeur plein écran, compteur de mots, partage), un fichier texte par histoire.
- Histoire reliée au manga : titres « ## Page N » dans le texte, bouton « + Page », bouton « Projet » pour lier l'histoire à un projet.
- Atelier : bouton « Scénario » (en haut à gauche) qui affiche le texte de la page ouverte, avec « Modifier » pour ouvrir l'histoire à cette page.
- Accueil refait d'après la capture de référence (756 x 1344), à l'échelle de l'écran ; polices Poppins en option dans assets/fonts.

- Panneau pinceaux : colonne de catégories à gauche (Tout, Simple, Croquis, BD, Encre, Aérographe, Aquarelle, Formes).
- Barre du bas : icônes réduites, numéro du calque sélectionné affiché sur l'icône des calques.
- Panneau calques : feuille du bas (liste miniatures + œil, actions à droite, verrou alpha, mode de fusion, opacité -/+).
- Panneau calques : colonne d'actions défilable (import image, monter/descendre, effacer, renommer, supprimer).
- Panneau calques : verrou du calque et calque de croquis (repères 🔐 ✐ sur la ligne).
- Panneau calques : retournement H/V du calque (non annulable) et sélecteur Fond (blanc / gris / sombre ; export transparent si gris).
- Reste à faire : écrêtage (clipping), calque de sélection, FX par calque, calque photo.
- Écran 3D : éclairage réglable (direction, intensité, ambiance) par curseurs.
- Écran 3D : cadrage serré sur le modèle et fond au choix (transparent / blanc / gris foncé) pour l'image envoyée au calque.
- Modèles 3D ajoutés : maison simple, maison à étage, immeuble, gratte-ciel, tour d horloge, ville.
- Reste à faire (ibis) : écrêtage (clipping), calque de sélection, FX par calque, calque photo.

## Viewer 3D

Le hub de modeles (ModelHub) charge `assets/viewer/index.html` : page three.js (GLTF, OBJ, FBX, DAE, STL, PLY) avec rotation au doigt, zoom a deux doigts, mode filaire, fond clair/sombre. Elle utilise `NASTA.list()`, `NASTA.download()`, `NASTA.close()` et `refresh()`.
- 2026-12-26 : écran de dessin : barre du bas sans fond noir (icônes seules), icônes taille/opacité retirées, emojis retirés de la fenêtre des calques

## Accueil

Correction de SplashActivity : taille du texte et padding des pastilles reglés dans onMeasure (et non onSizeChanged), ce qui coupait le titre, "Paint 2.0.9" et les icones. Titre "NASTA" en Russo One.

## Viewer 3D : mondes et import ZIP

Boutons Mondes (planete, ville, village generes par code dans assets/viewer/mondes.js, 0 Mo de telechargement) et Importer (ImportModelActivity accepte les ZIP, extraction securisee dans filesDir/models/<zip>). ModelHub.list() liste maintenant tous les modeles des sous-dossiers.
- 2026-12-26 : trames : chaque trame posée crée son propre calque Trame (undo n'en retire qu'une, la gomme agit sur la trame choisie)
- 2026-12-26 : trames : pinceaux « Trame · … » en fin de liste (trait sur le calque actif, masque motif ancré à la page, undo par trait, gomme locale)

- Taille du pinceau : de 0,1 a 10 px par pas de 0,1 puis de 11 a 80 px par pas de 1 ; fleche retour retiree de la barre du bas.

- 3D unifiee : suppression des formes en blocs (Formes 3D, Boites 3D, Animation 3D en blocs, Studio 3D, .obj). Une seule entree 3D (panneau lateral) vers le viewer realiste ModelHub (GLB).

- Panneau lateral : icones plus petites, sans carreaux, avec petit texte dessous ; icones propres pour 3D et Papier.

- Mannequin 3D realiste (viewer, mannequin.js) : homme, femme, enfant ; 15 poses, articulations reglables (toucher le corps ou liste + curseurs X/Y/Z), miroir, mur auto, siege, ombre ; bouton Inserer = calque transparent dans le dessin. Anciens modeles 2D renommes Poses 2D.
- Fait (26/12/2026) : menu +, Modèle 3D et Animation 3D (types studio3d/anim3d, Studio3DActivity, galerie)
- Panneau latéral regroupé par système (Dessin, 3D et poses, Texte et page, Projet), hauteur 62 %
- Dossiers : champ parent sur les projets (étape 1 faite), reste l'ouverture d'un dossier et le déplacement d'une œuvre dedans
- Dossiers : puce « Dossiers » dans la galerie, long-clic sur une œuvre = Déplacer dans un dossier / Supprimer
- 3D : messages d'erreur visibles à l'insertion d'un personnage (ModelHub), diagnostic en cours
- 3D : bouton Insérer ajouté pour les modèles importés (viewer/index.html)
- 3D : panneau de transformation XYZ (rotation, position, zoom) sur les modèles importés, mqSnap exporté
- 3D : sélecteurs de couleur par matériau pour les modèles importés
- Pinceaux renommés : Nasta G-Pen, Nasta Maru Pen, Nasta Dry Ink
- Side panel : raccourcis directs Soleil, Onomatopées, Bulles, Lignes de vitesse (en plus du hub Trames et effets).
- Palette d'outils : en bas à gauche au-dessus de la barre du bas, bouton 1/2/3 colonnes (mémorisé), style ibisPaint.
- Synchro Wi-Fi Direct : icône en haut à droite du dessin ; appui = liste des partenaires ou envoi du projet ; le projet reçu remplace le local (copie dans sync_backup).
- Accueil : éléments agrandis (~12 %), nouveau rang « Mes histoires » (icône livre) qui ouvre StoryActivity.
- Lecteur plein écran (ReaderActivity) : page qui tourne en perspective, sens livre/manga, préchargement, écran au taux max ; bouton Lire dans le side panel.
