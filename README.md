# NASTA PAINT

Application Android de dessin : illustration, manga et animation. Time-lapse, tracé automatique.

## Animation
- Images, pelure d'oignon, bande de miniatures, lecture (boucle, aller-retour, une fois)
- Moteur AnimTimeline + CellStore branché ; piste « Calque 1 » = les pages
- Export GIF et MP4 (avec audio m4a ou aac), import vidéo, piste audio, exemples d'animation avec son, audio converti en AAC
- Paramètres d'animation façon ibis
- À faire : plusieurs pistes (atelier à brancher sur la piste active), enregistrement de timeline.txt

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

- Accueil : copyright dynamique, 2024 - année en cours
- Accueil : fond blanc et titre Nasta, selon la maquette
- Réglages : suggestion de fonctionnalité par mail (virtixstudio@gmail.com)
- Accueil : palette passée en noir et blanc purs, sans gris-bleu
- Galerie : menu des options, Supprimer en rouge, Renommer, accès Virtix Comics
- Galerie : nouvelle barre du bas (globe, +, lecture, crayon, trois points), options grisées sans sélection
