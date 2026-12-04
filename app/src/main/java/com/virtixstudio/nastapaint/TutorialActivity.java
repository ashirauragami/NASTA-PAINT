package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Tutoriel complet : pages à glisser, avec une astuce par page. */
public class TutorialActivity extends Activity {

    private static final int BG = 0xFF000000;
    private static final int SURF = 0xFF000000;
    private static final int SURF2 = 0xFF000000;
    private static final int LINE = 0xFFFF0000;
    private static final int INK = 0xFFFFFFFF;
    private static final int DIM = 0xFFB00000;
    private static final int ACC = 0xFFFF0000;

    // titre, texte, astuce, icône
    private static final Object[][] PAGES = {
        {"Bienvenue",
         "NASTA PAINT est ton atelier de manga et d'illustration.\n\nCe tutoriel te montre tous les outils en quelques pages. Glisse vers la gauche ou touche Suivant.",
         "Tu peux quitter le tutoriel à tout moment avec Fermer.",
         R.drawable.ic_t_pen},
        {"Créer ton œuvre",
         "1. Dans Ma galerie, touche le gros bouton +.\n2. Choisis Manga ou Illustration.\n3. Pour un manga, choisis one shot ou série.\n4. Choisis le format de page et donne un nom à ton œuvre.\n5. L'espace de dessin s'ouvre.",
         "Retrouve toutes tes œuvres dans Ma galerie.",
         R.drawable.ic_home_gallery},
        {"Se déplacer et zoomer",
         "• Un doigt : dessiner.\n• Deux doigts : zoomer et déplacer la page.\n• Flèches à gauche : annuler et rétablir ton dernier geste.\n• Icône en haut à droite : masquer ou afficher toutes les barres pour dessiner en plein écran.",
         "Zoome fort pour les détails, la page reste nette.",
         R.drawable.ic_toggle_bars},
        {"Stylo et gomme",
         "• Bouton stylo : outil de dessin.\n• Bouton à deux flèches : passe d'un coup du stylo à la gomme.\n• Curseurs de taille (px) et d'opacité (%) au-dessus de la palette.\n• Rangée de couleurs en bas : touche une couleur pour la choisir.\n\nLe stylo et la gomme gardent chacun leur taille et leur opacité.",
         "Opacité basse + plusieurs passages = dégradés doux.",
         R.drawable.ic_t_swap},
        {"Les pinceaux",
         "Touche l'icône pinceau pour ouvrir la liste. Chaque aperçu montre le vrai rendu du trait.\n\nChoisis un pinceau : la fenêtre se ferme. Quand tu la rouvres, elle se place directement sur ton pinceau actuel, surligné en rouge.\n\n« Stylo lisse » est le trait classique.",
         "Essaie chaque pinceau sur un calque vide pour voir lequel te plaît.",
         R.drawable.ic_brush},
        {"Les calques",
         "Touche l'icône calques pour :\n• ajouter, renommer, dupliquer ou supprimer un calque\n• le masquer ou le verrouiller\n• régler son opacité et son mode de fusion\n• le déplacer dans la pile\n• le fusionner avec celui du dessous.",
         "Crayonné, encrage et couleurs sur des calques séparés : tu peux corriger sans rien abîmer.",
         R.drawable.ic_layers},
        {"Le panneau d'outils",
         "Glisse ton doigt depuis le bord gauche de l'écran vers la droite : le panneau s'ouvre avec 6 icônes.\n\n1. Dessin automatique\n2. Remplissage de trame\n3. Filtres\n4. Onomatopée\n5. Cases\n6. Mannequin\n\nGlisse vers la gauche ou touche à côté pour le refermer.",
         "Les icônes sont dans cet ordre, de haut en bas.",
         R.drawable.ic_p_trame},
        {"Dessin automatique",
         "Lance le tracé automatique depuis la première icône du panneau : l'appli détecte les contours et les dessine pour toi.\n\nTu peux l'interrompre avant la fin.",
         "Fais un premier essai sur un calque vide : tu pourras le supprimer.",
         R.drawable.ic_p_auto},
        {"Remplissage, flou, estompe",
         "Le menu d'outils (en bas à droite) regroupe : Remplissage, Flou, Estompe, Tracé automatique, Lasso, Gomme et Texte.\n\nPour le Remplissage, règle la tolérance et l'extension, et coche « Tous les calques » ou « Fermer les trous » pour colorier proprement.\n\nLasso : entoure une zone pour la modifier.",
         "Active « Fermer les trous » si ta couleur déborde de la ligne.",
         R.drawable.ic_t_fill},
        {"Trames et filtres",
         "Remplissage de trame : choisis un motif de trame manga dans la liste, puis touche la zone à remplir.\n\nFiltres : applique un effet à ton dessin, parmi la liste proposée.",
         "Fais tes trames sur un calque séparé pour pouvoir les changer.",
         R.drawable.ic_p_filter},
        {"Onomatopées et texte",
         "Onomatopée : choisis une forme (explosion, ondulée…) et place-la sur ta page.\n\nTexte : écris directement dans ton dessin avec l'outil Texte du menu d'outils.",
         "Mets les bulles et les onomatopées sur leur propre calque.",
         R.drawable.ic_p_onoma},
        {"Cases manga",
         "1. Ouvre le panneau et touche l'icône Cases.\n2. Règle l'épaisseur du contour, la gouttière et la marge, puis Créer : un cadre de page apparaît.\n3. Trace un trait à travers une case : elle se coupe en deux.\n4. Retrace dans une case pour la subdiviser encore.\n5. « Annuler coupe » retire la dernière coupe, « Terminer » quitte l'outil.",
         "Les cases sont sur un calque « Cases ». Reprends ton calque de dessin avant de dessiner.",
         R.drawable.ic_p_cases},
        {"Mannequin",
         "Ouvre le panneau et touche le bonhomme : 240 poses.\n\n• ◀ ▶ pour changer de pose, Liste pour toutes les voir.\n• Rotation de 0 à 360° avec les boutons Face, ¾, Profil, ¾ dos, Dos.\n• Hauteur de vue : plongée ou contre-plongée.\n• Taille et position pour le placer sur la page.\n• Insérer crée un calque « Mannequin ».",
         "Baisse l'opacité du calque Mannequin et redessine par-dessus.",
         R.drawable.ic_p_pose},
        {"Les pages",
         "Utilise les flèches en bas de l'écran pour passer à la page précédente ou suivante.\n\nTouche le numéro de page pour aller directement à une page.",
         "Un manga est une suite de pages : prends ton temps, page après page.",
         R.drawable.ic_t_redo},
        {"À toi de jouer !",
         "Tu connais maintenant tous les outils.\n\nCrée ta première page, découpe tes cases, pose un mannequin et amuse-toi.",
         "",
         R.drawable.ic_t_pen}
    };

    private int cur = 0;
    private float density;
    private FrameLayout holder;
    private TextView counter, prevBtn, nextBtn;
    private LinearLayout dots;
    private GestureDetector gd;

    private int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    private GradientDrawable box(int color, int stroke, int strokeW, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        if (strokeW > 0) {
            g.setStroke(dp(strokeW), stroke);
        }
        g.setCornerRadius(dp(radius));
        return g;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        density = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(20), dp(14), dp(20), dp(6));
        counter = new TextView(this);
        counter.setTextColor(DIM);
        counter.setTextSize(12f);
        counter.setTypeface(Typeface.MONOSPACE);
        top.addView(counter, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = new TextView(this);
        close.setText("Fermer");
        close.setTextColor(INK);
        close.setTextSize(14f);
        close.setPadding(dp(12), dp(8), dp(4), dp(8));
        close.setOnClickListener(v -> finish());
        top.addView(close);
        root.addView(top);

        holder = new FrameLayout(this);
        root.addView(holder, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(SURF);
        bar.setPadding(dp(16), dp(10), dp(16), dp(10));
        prevBtn = new TextView(this);
        prevBtn.setText("Précédent");
        prevBtn.setTextColor(INK);
        prevBtn.setTextSize(14f);
        prevBtn.setGravity(Gravity.CENTER);
        prevBtn.setBackground(box(SURF2, LINE, 2, 14));
        prevBtn.setOnClickListener(v -> go(cur - 1));
        bar.addView(prevBtn, new LinearLayout.LayoutParams(dp(104), dp(44)));
        dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        bar.addView(dots, new LinearLayout.LayoutParams(0, -2, 1f));
        nextBtn = new TextView(this);
        nextBtn.setTextColor(0xFF000000);
        nextBtn.setTextSize(14f);
        nextBtn.setTypeface(Typeface.DEFAULT_BOLD);
        nextBtn.setGravity(Gravity.CENTER);
        nextBtn.setBackground(box(ACC, ACC, 0, 14));
        nextBtn.setOnClickListener(v -> {
            if (cur == PAGES.length - 1) {
                finish();
            } else {
                go(cur + 1);
            }
        });
        bar.addView(nextBtn, new LinearLayout.LayoutParams(dp(104), dp(44)));
        root.addView(bar);

        setContentView(root);

        gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (Math.abs(vx) > Math.abs(vy) * 1.5f && Math.abs(vx) > 900f) {
                    go(vx < 0 ? cur + 1 : cur - 1);
                }
                return false;
            }
        });

        holder.addView(buildPage(0), new FrameLayout.LayoutParams(-1, -1));
        updateBar();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        gd.onTouchEvent(ev);
        return super.dispatchTouchEvent(ev);
    }

    private void go(int next) {
        if (next < 0 || next >= PAGES.length || next == cur) {
            return;
        }
        int dir = next > cur ? 1 : -1;
        cur = next;
        final View old = holder.getChildAt(holder.getChildCount() - 1);
        View nv = buildPage(next);
        holder.addView(nv, new FrameLayout.LayoutParams(-1, -1));
        float shift = holder.getWidth() * 0.3f;
        nv.setTranslationX(dir * shift);
        nv.setAlpha(0f);
        nv.animate().translationX(0f).alpha(1f).setDuration(260L).start();
        if (old != null) {
            old.animate().translationX(-dir * shift).alpha(0f).setDuration(220L)
                    .withEndAction(() -> holder.removeView(old)).start();
        }
        updateBar();
    }

    private void updateBar() {
        counter.setText((cur + 1) + " / " + PAGES.length);
        prevBtn.setVisibility(cur == 0 ? View.INVISIBLE : View.VISIBLE);
        nextBtn.setText(cur == PAGES.length - 1 ? "Commencer" : "Suivant");
        dots.removeAllViews();
        for (int i = 0; i < PAGES.length; i++) {
            View d = new View(this);
            boolean on = i == cur;
            d.setBackground(box(on ? ACC : LINE, 0, 0, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    on ? dp(14) : dp(6), dp(6));
            lp.setMargins(dp(2), 0, dp(2), 0);
            dots.addView(d, lp);
        }
    }

    private View buildPage(int i) {
        Object[] p = PAGES[i];
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(24), dp(16), dp(24), dp(24));

        ImageView iv = new ImageView(this);
        iv.setImageResource((Integer) p[3]);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(dp(24), dp(24), dp(24), dp(24));
        iv.setBackground(box(SURF2, ACC, 2, 8));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(104), dp(104));
        ilp.bottomMargin = dp(20);
        col.addView(iv, ilp);

        TextView title = new TextView(this);
        title.setText((String) p[0]);
        title.setTextColor(INK);
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(14));
        col.addView(title);

        TextView body = new TextView(this);
        body.setText((String) p[1]);
        body.setTextColor(INK);
        body.setTextSize(16f);
        body.setLineSpacing(dp(4), 1f);
        col.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        String tip = (String) p[2];
        if (tip.length() > 0) {
            LinearLayout tb = new LinearLayout(this);
            tb.setOrientation(LinearLayout.VERTICAL);
            tb.setBackground(box(SURF, LINE, 2, 6));
            tb.setPadding(dp(14), dp(12), dp(14), dp(12));
            TextView th = new TextView(this);
            th.setText("ASTUCE");
            th.setTextColor(ACC);
            th.setTextSize(11f);
            th.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            tb.addView(th);
            TextView tt = new TextView(this);
            tt.setText(tip);
            tt.setTextColor(DIM);
            tt.setTextSize(14f);
            tt.setPadding(0, dp(4), 0, 0);
            tb.addView(tt);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
            tlp.topMargin = dp(22);
            col.addView(tb, tlp);
        }
        sv.addView(col);
        return sv;
    }
}
