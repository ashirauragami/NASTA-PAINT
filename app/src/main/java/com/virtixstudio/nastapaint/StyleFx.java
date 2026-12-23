package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Styles du « Dessin fini » : réglages couleur/hachures + choix avec aperçu. */
final class StyleFx {

    static int cur = 0;

    private static final String[] T = {
        "Identique|1 1 0 1 1 1 1 1 1",
        "Jujutsu Kaisen|.85 1.35 5 .85 1.3 1.3 .88 .95 1.18",
        "Attack on Titan|.55 1.25 6 .75 1.5 1.15 1.08 1 .82",
        "Dandadan|1.55 1.3 4 1.2 .9 1.1 1.1 .92 1.12",
        "Naruto|1.35 1.15 6 1 .9 1.1 1.1 1.02 .85",
        "One Piece|1.6 1.1 7 1.3 .75 1.25 1.05 1.05 .9",
        "Dragon Ball|1.5 1.2 6 1.2 .8 1.2 1.1 1 .88",
        "Bleach|.7 1.4 4 .8 1.4 1 .95 .98 1.1",
        "Demon Slayer|1.3 1.25 6 1 1 1.15 1.02 .95 1.1",
        "My Hero Academia|1.5 1.15 7 1.1 .9 1.1 1.05 1.05 1",
        "Chainsaw Man|.65 1.45 4 .7 1.45 1.3 1.1 .92 .92",
        "Berserk|.2 1.6 3 .55 1.8 .9 1 1 1",
        "Death Note|.1 1.5 3 .65 1.6 .8 1 1 1.02",
        "Fullmetal Alchemist|1 1.2 6 .9 1.1 1.05 1.08 1 .9",
        "Hunter x Hunter|1.2 1.2 6 .9 1.1 1 .98 1.06 .98",
        "One Punch Man|1.1 1.15 7 1 1 1.05 1.05 1 .95",
        "Tokyo Ghoul|.35 1.5 4 .7 1.5 1.1 1.05 .85 .85",
        "Vinland Saga|.6 1.2 7 .8 1.3 .95 1.05 1 .9",
        "Vagabond|0 1.6 3 .5 1.9 1.5 1 1 1",
        "Akira|1.3 1.35 5 .9 1.2 1.2 1.1 .9 .95",
        "Cowboy Bebop|.9 1.25 6 .85 1.2 1.05 1.1 1 .85",
        "Studio Ghibli|1.1 .95 8 1.6 .6 .8 1.02 1.05 1",
        "Sailor Moon|1.3 .95 8 1.7 .55 .8 1.12 .98 1.1",
        "Evangelion|1.2 1.3 5 .9 1.1 1 1.05 .92 1.15",
        "Spy x Family|1.1 .95 8 1.5 .65 .85 1.06 1.02 1",
        "Blue Lock|1.2 1.3 5 .85 1.2 1.15 .95 1 1.1",
        "Haikyuu|1.3 1.1 7 1.2 .8 1 1.05 1.03 .95",
        "Fire Force|1.4 1.3 5 .9 1.1 1.15 1.12 .95 .88",
        "Black Clover|1.25 1.2 6 1 1 1.1 .98 1.02 1.05",
        "Sakamoto Days|1.1 1.25 5 .95 1.15 1.2 1 1 1",
        "Mob Psycho 100|1.4 1 8 1.4 .7 .9 1 1.04 1.1",
        "JoJo|1.7 1.3 5 1 1 1.2 1.1 .9 1.15",
        "Hell's Paradise|.8 1.35 5 .75 1.4 1.1 1.05 .98 .9",
        "Solo Leveling|.6 1.4 5 .8 1.3 1.15 .88 .95 1.2"
    };
    static final String[] NAMES = new String[T.length];
    private static final float[][] P = new float[T.length][];
    private static final Bitmap[] PREV = new Bitmap[T.length];

    static {
        for (int i = 0; i < T.length; i++) {
            String[] a = T[i].split("\\|");
            NAMES[i] = a[0];
            String[] n = a[1].trim().split(" ");
            P[i] = new float[n.length];
            for (int k = 0; k < n.length; k++) {
                P[i][k] = Float.parseFloat(n[k]);
            }
        }
    }

    private StyleFx() {
    }

    static float hs(TraceAlgorithm.Mode m) {
        return m == TraceAlgorithm.Mode.FINISHED ? P[cur][3] : 1f;
    }

    static float ht(TraceAlgorithm.Mode m) {
        return m == TraceAlgorithm.Mode.FINISHED ? P[cur][4] : 1f;
    }

    static float lw(TraceAlgorithm.Mode m) {
        return m == TraceAlgorithm.Mode.FINISHED ? P[cur][5] : 1f;
    }

    static Bitmap apply(Bitmap src) {
        return cur == 0 ? src : fx(src, cur);
    }

    private static int q(int v, float st) {
        return Math.max(0, Math.min(255, Math.round(Math.round(v / st) * st)));
    }

    static Bitmap fx(Bitmap src, int i) {
        float[] p = P[i];
        int w = src.getWidth(), h = src.getHeight();
        float k = Math.min(1f, 1400f / Math.max(w, h));
        int nw = Math.max(1, Math.round(w * k)), nh = Math.max(1, Math.round(h * k));
        Bitmap o = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888);
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(p[0]);
        float ct = p[1], b = 128f * (1f - ct);
        m.postConcat(new ColorMatrix(new float[]{
            ct * p[6], 0, 0, 0, b,
            0, ct * p[7], 0, 0, b,
            0, 0, ct * p[8], 0, b,
            0, 0, 0, 1, 0}));
        Paint pt = new Paint(Paint.FILTER_BITMAP_FLAG);
        pt.setColorFilter(new ColorMatrixColorFilter(m));
        new Canvas(o).drawBitmap(src, null, new Rect(0, 0, nw, nh), pt);
        int lv = Math.round(p[2]);
        if (lv > 1) {
            int[] px = new int[nw * nh];
            o.getPixels(px, 0, nw, 0, 0, nw, nh);
            float st = 255f / (lv - 1);
            for (int j = 0; j < px.length; j++) {
                int v = px[j];
                px[j] = (v & 0xFF000000) | (q((v >> 16) & 255, st) << 16)
                        | (q((v >> 8) & 255, st) << 8) | q(v & 255, st);
            }
            o.setPixels(px, 0, nw, 0, 0, nw, nh);
        }
        return o;
    }

    private static Bitmap sample() {
        Bitmap b = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(0xFFCFE2F3);
        p.setColor(0xFFFFE08A);
        c.drawCircle(98, 22, 13, p);
        p.setColor(0xFF3A3F5C);
        c.drawOval(new RectF(18, 92, 102, 150), p);
        p.setColor(0xFFE8B896);
        c.drawRect(52, 76, 68, 98, p);
        p.setColor(0xFF2B2B3A);
        c.drawCircle(60, 46, 33, p);
        p.setColor(0xFFF1C9A5);
        c.drawOval(new RectF(33, 40, 87, 88), p);
        p.setColor(0xFFC98E6C);
        c.drawArc(new RectF(33, 40, 87, 88), -70, 140, true, p);
        p.setColor(0xFF22222E);
        c.drawCircle(49, 62, 3.5f, p);
        c.drawCircle(71, 62, 3.5f, p);
        p.setColor(0xFFB5554F);
        c.drawRect(53, 76, 67, 78.5f, p);
        return b;
    }

    private static Bitmap preview(int i) {
        if (PREV[i] == null) {
            Bitmap s = sample();
            Bitmap f = i == 0 ? s : fx(s, i);
            int w = f.getWidth(), h = f.getHeight();
            int[] px = new int[w * h];
            f.getPixels(px, 0, w, 0, 0, w, h);
            int st = Math.max(3, Math.round(6 * P[i][3]));
            int th = Math.max(1, Math.round(P[i][5] * 1.2f));
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int v = px[y * w + x];
                    int g = (((v >> 16) & 255) * 3 + ((v >> 8) & 255) * 6 + (v & 255)) / 10;
                    if (g < 95 * P[i][4] && (x + y) % st < th) {
                        px[y * w + x] = 0xFF1A1A22;
                    }
                }
            }
            f.setPixels(px, 0, w, 0, 0, w, h);
            PREV[i] = f;
        }
        return PREV[i];
    }

    static void pick(final Activity a, final Runnable go) {
        final float d = a.getResources().getDisplayMetrics().density;
        final int[] sel = {cur};
        final GridView gv = new GridView(a);
        gv.setNumColumns(3);
        gv.setHorizontalSpacing(Math.round(6 * d));
        gv.setVerticalSpacing(Math.round(8 * d));
        gv.setPadding(Math.round(10 * d), Math.round(8 * d), Math.round(10 * d), 0);
        final BaseAdapter ad = new BaseAdapter() {
            public int getCount() {
                return NAMES.length;
            }

            public Object getItem(int i) {
                return NAMES[i];
            }

            public long getItemId(int i) {
                return i;
            }

            public View getView(int i, View old, ViewGroup parent) {
                LinearLayout card = new LinearLayout(a);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setGravity(Gravity.CENTER_HORIZONTAL);
                int pd = Math.round(5 * d);
                card.setPadding(pd, pd, pd, pd);
                GradientDrawable g = new GradientDrawable();
                g.setCornerRadius(12 * d);
                g.setColor(i == sel[0] ? 0xFF25282E : 0xFF1C1E23);
                g.setStroke(Math.round((i == sel[0] ? 2 : 1) * d), i == sel[0] ? 0xFF4C8DF6 : 0xFF34383F);
                card.setBackground(g);
                ImageView iv = new ImageView(a);
                iv.setImageBitmap(preview(i));
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                card.addView(iv, new LinearLayout.LayoutParams(Math.round(84 * d), Math.round(84 * d)));
                TextView t = new TextView(a);
                t.setText(NAMES[i]);
                t.setTextColor(0xFFFFFFFF);
                t.setTextSize(12);
                t.setGravity(Gravity.CENTER);
                t.setMaxLines(2);
                card.addView(t);
                return card;
            }
        };
        gv.setAdapter(ad);
        gv.setOnItemClickListener((pa, v, pos, id) -> {
            sel[0] = pos;
            ad.notifyDataSetChanged();
        });
        new AlertDialog.Builder(a)
                .setTitle("Style du dessin fini")
                .setView(gv)
                .setPositiveButton("Lancer", (dl, w) -> {
                    cur = sel[0];
                    go.run();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }
}
