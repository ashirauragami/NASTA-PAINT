package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/** Écran de création d'animation : départ, toile, temps, pelure d'oignon. */
public class AnimSetupActivity extends Activity {
    private static final String[] TOILE = {"16:9 HD léger", "16:9 Full HD", "9:16 vertical",
            "1:1 carré", "4:3 classique", "Personnalisée"};
    private static final int[][] DIM = {{1280, 720}, {1920, 1080}, {720, 1280},
            {1080, 1080}, {1024, 768}, {0, 0}};
    private static final int[] FPS = {6, 8, 12, 15, 24, 30};
    private static final int[] MODES = {AnimSettings.ONION_NONE, AnimSettings.ONION_PAST,
            AnimSettings.ONION_FUTURE, AnimSettings.ONION_BOTH};
    private static final int[] COULEURS = {0xFFE05050, 0xFFE08A3C, 0xFFD9C23A, 0xFF4CA85A,
            0xFF3A74D6, 0xFF8A5CC9, 0xFF8A8F98};

    private interface Pick {
        void on(int i);
    }

    private int depart = 0, toile = 0, fps = 2, example = 0, nb = 1, mode = 3, cPast = 0, cFut = 4;
    private EditText name, wEd, hEd;
    private View blocBase, blocExemple, dimsRow;
    private TextView go;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getActionBar() != null) {
            getActionBar().hide();
        }
        SharedPreferences sp = getSharedPreferences("nasta", Context.MODE_PRIVATE);
        mode = idx(MODES, sp.getInt("an_mode", AnimSettings.ONION_BOTH), 3);
        nb = Math.max(1, Math.min(5, sp.getInt("an_count", 1)));
        cPast = idx(COULEURS, sp.getInt("an_cp", 0xFFE05050), 0);
        cFut = idx(COULEURS, sp.getInt("an_cf", 0xFF3A74D6), 4);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(6), dp(16), dp(6));
        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(30);
        back.setTextColor(Ui.TEXT);
        back.setPadding(dp(12), 0, dp(14), dp(4));
        back.setOnClickListener(v -> finish());
        TextView ttl = new TextView(this);
        ttl.setText("Nouvelle animation");
        ttl.setTextSize(18);
        ttl.setTypeface(null, Typeface.BOLD);
        ttl.setTextColor(Ui.TEXT);
        bar.addView(back);
        bar.addView(ttl);
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), 0, dp(20), dp(16));
        sv.addView(col);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        col.addView(label("DÉPART"));
        col.addView(chips(new String[]{"Vierge", "Exemple"}, 0, i -> {
            depart = i;
            visibilite();
        }));

        LinearLayout base = new LinearLayout(this);
        base.setOrientation(LinearLayout.VERTICAL);
        blocBase = base;
        base.addView(label("NOM"));
        name = new EditText(this);
        name.setHint("Nom de l'animation");
        name.setSingleLine(true);
        champ(name);
        base.addView(name, new LinearLayout.LayoutParams(-1, dp(48)));

        base.addView(label("TOILE"));
        String[] dr = new String[TOILE.length];
        for (int i = 0; i < dr.length; i++) {
            dr[i] = DIM[i][0] == 0 ? "L × H" : DIM[i][0] + " × " + DIM[i][1];
        }
        base.addView(rows(TOILE, dr, 0, i -> {
            toile = i;
            dimsRow.setVisibility(i == TOILE.length - 1 ? View.VISIBLE : View.GONE);
        }));
        LinearLayout dims = new LinearLayout(this);
        dims.setOrientation(LinearLayout.HORIZONTAL);
        dims.setGravity(Gravity.CENTER_VERTICAL);
        dims.setPadding(0, dp(10), 0, 0);
        wEd = new EditText(this);
        wEd.setHint("Largeur");
        wEd.setText("1280");
        hEd = new EditText(this);
        hEd.setHint("Hauteur");
        hEd.setText("720");
        champ(wEd);
        champ(hEd);
        wEd.setInputType(InputType.TYPE_CLASS_NUMBER);
        hEd.setInputType(InputType.TYPE_CLASS_NUMBER);
        TextView x = new TextView(this);
        x.setText("  ×  ");
        x.setTextColor(Ui.DIM);
        dims.addView(wEd, new LinearLayout.LayoutParams(0, dp(48), 1f));
        dims.addView(x);
        dims.addView(hEd, new LinearLayout.LayoutParams(0, dp(48), 1f));
        dims.setVisibility(View.GONE);
        dimsRow = dims;
        base.addView(dims);

        base.addView(label("IMAGES PAR SECONDE"));
        String[] fn = new String[FPS.length];
        for (int i = 0; i < fn.length; i++) {
            fn[i] = String.valueOf(FPS[i]);
        }
        base.addView(chips(fn, fps, i -> fps = i));

        base.addView(label("PELURE D'OIGNON"));
        base.addView(chips(new String[]{"Aucune", "Avant", "Après", "Les deux"}, mode, i -> mode = i));
        base.addView(label("NOMBRE D'IMAGES AFFICHÉES"));
        base.addView(chips(new String[]{"1", "2", "3", "4", "5"}, nb - 1, i -> nb = i + 1));
        base.addView(label("COULEUR DES IMAGES PRÉCÉDENTES"));
        base.addView(swatches(cPast, i -> cPast = i));
        base.addView(label("COULEUR DES IMAGES SUIVANTES"));
        base.addView(swatches(cFut, i -> cFut = i));
        col.addView(base);

        LinearLayout ex = new LinearLayout(this);
        ex.setOrientation(LinearLayout.VERTICAL);
        blocExemple = ex;
        ex.addView(label("EXEMPLE"));
        String[] en = new String[ExampleAnimation.NOMS.length];
        String[] ef = new String[en.length];
        for (int i = 0; i < en.length; i++) {
            en[i] = ExampleAnimation.NOMS[i];
            ef[i] = ExampleAnimation.FRAMES[i] + " images";
        }
        ex.addView(rows(en, ef, 0, i -> example = i));
        ex.setVisibility(View.GONE);
        col.addView(ex);

        go = new TextView(this);
        go.setText("Créer");
        go.setTextSize(16);
        go.setTypeface(null, Typeface.BOLD);
        go.setTextColor(Ui.BG);
        go.setGravity(Gravity.CENTER);
        go.setMinHeight(dp(52));
        go.setBackground(shape(Ui.TEXT, 0, 0, 4));
        go.setOnClickListener(v -> valider());
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.setMargins(dp(20), dp(8), dp(20), dp(16));
        root.addView(go, glp);

        setContentView(root);
    }

    private void visibilite() {
        blocBase.setVisibility(depart == 0 ? View.VISIBLE : View.GONE);
        blocExemple.setVisibility(depart == 1 ? View.VISIBLE : View.GONE);
        go.setText(depart == 1 ? "Créer l'exemple" : "Créer");
    }

    private void valider() {
        getSharedPreferences("nasta", Context.MODE_PRIVATE).edit()
                .putInt("an_mode", MODES[mode]).putInt("an_count", nb)
                .putInt("an_cp", COULEURS[cPast]).putInt("an_cf", COULEURS[cFut]).apply();
        Intent r = new Intent();
        if (depart == 1) {
            r.putExtra("example", example);
        } else {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) {
                Toast.makeText(this, "Donne un nom à l'animation", Toast.LENGTH_LONG).show();
                return;
            }
            int w = DIM[toile][0], h = DIM[toile][1];
            if (toile == TOILE.length - 1) {
                w = num(wEd);
                h = num(hEd);
                if (w < 64 || h < 64 || w > 4096 || h > 4096) {
                    Toast.makeText(this, "Taille entre 64 et 4096 px", Toast.LENGTH_LONG).show();
                    return;
                }
            }
            r.putExtra("name", n);
            r.putExtra("w", w);
            r.putExtra("h", h);
            r.putExtra("fmt_label", TOILE[toile]);
            r.putExtra("fps", FPS[fps]);
        }
        setResult(RESULT_OK, r);
        finish();
    }

    private int num(EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException x) {
            return 0;
        }
    }

    private int idx(int[] a, int v, int def) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] == v) {
                return i;
            }
        }
        return def;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) {
            g.setStroke(dp(strokeDp), stroke);
        }
        return g;
    }

    private void champ(EditText e) {
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.DIM);
        e.setTextSize(15);
        e.setPadding(dp(14), 0, dp(14), 0);
        e.setBackground(shape(0, Ui.BORDER_BTN, 1, 4));
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(11);
        t.setTextColor(Ui.DIM);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(22), 0, dp(8));
        return t;
    }

    private void style(TextView t, boolean on) {
        t.setTextColor(on ? Ui.BG : Ui.TEXT);
        t.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
        t.setBackground(shape(on ? Ui.TEXT : 0, on ? 0 : Ui.BORDER_BTN, 1, 4));
    }

    private LinearLayout chips(String[] names, int sel, final Pick p) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final List<TextView> all = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setTextSize(14);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(40));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.leftMargin = dp(6);
            }
            t.setLayoutParams(lp);
            t.setOnClickListener(v -> {
                p.on(k);
                for (int j = 0; j < all.size(); j++) {
                    style(all.get(j), j == k);
                }
            });
            all.add(t);
            row.addView(t);
        }
        for (int j = 0; j < all.size(); j++) {
            style(all.get(j), j == sel);
        }
        return row;
    }

    private LinearLayout rows(String[] names, String[] right, int sel, final Pick p) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final List<TextView[]> all = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setMinimumHeight(dp(46));
            TextView mk = new TextView(this);
            mk.setTextSize(12);
            mk.setMinWidth(dp(24));
            TextView n = new TextView(this);
            n.setText(names[i]);
            n.setTextSize(15);
            TextView d = new TextView(this);
            d.setText(right[i]);
            d.setTextSize(13);
            d.setTextColor(Ui.DIM);
            r.addView(mk);
            r.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(d);
            r.setOnClickListener(v -> {
                p.on(k);
                paintRows(all, k);
            });
            all.add(new TextView[]{mk, n});
            box.addView(r);
            View ln = new View(this);
            ln.setBackgroundColor(Ui.BORDER);
            box.addView(ln, new LinearLayout.LayoutParams(-1, 1));
        }
        paintRows(all, sel);
        return box;
    }

    private void paintRows(List<TextView[]> all, int on) {
        for (int i = 0; i < all.size(); i++) {
            boolean s = i == on;
            all.get(i)[0].setText(s ? "■" : "□");
            all.get(i)[0].setTextColor(s ? Ui.TEXT : Ui.DIM);
            all.get(i)[1].setTextColor(s ? Ui.TEXT : 0xB3F5F5F5);
            all.get(i)[1].setTypeface(null, s ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private LinearLayout swatches(int sel, final Pick p) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final List<View> all = new ArrayList<>();
        for (int i = 0; i < COULEURS.length; i++) {
            final int k = i;
            View v = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(36), dp(36));
            lp.rightMargin = dp(8);
            v.setLayoutParams(lp);
            v.setOnClickListener(x -> {
                p.on(k);
                paintSw(all, k);
            });
            all.add(v);
            row.addView(v);
        }
        paintSw(all, sel);
        return row;
    }

    private void paintSw(List<View> all, int on) {
        for (int i = 0; i < all.size(); i++) {
            all.get(i).setBackground(shape(COULEURS[i], i == on ? Ui.TEXT : 0, 2, 4));
        }
    }
}
