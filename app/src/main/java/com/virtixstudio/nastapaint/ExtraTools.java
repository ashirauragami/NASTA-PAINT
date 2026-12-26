package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.Toast;

import java.util.Arrays;

/** Filtres, remplissage de trame et onomatopées (résultat : un nouveau calque ou une image à placer). */
final class ExtraTools {

    private ExtraTools() {
    }

    private static void toast(Activity a, String s) {
        Toast.makeText(a, s, Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------
    // Filtres
    // ------------------------------------------------------------------

    private static final String[] FILTERS = {
            "Noir et blanc", "Sépia", "Négatif", "Seuil (noir / blanc purs)",
            "Postérisation", "Contraste +", "Flou", "Contours"
    };

    static void showFilters(final Activity a, final DrawingView dv) {
        new AlertDialog.Builder(a)
                .setTitle("Filtres")
                .setItems(FILTERS, (d, which) -> applyFilter(a, dv, which))
                .show();
    }

    private static void applyFilter(final Activity a, final DrawingView dv, final int which) {
        Bitmap src = dv.snapshot();
        if (src == null) {
            toast(a, "Rien à filtrer.");
            return;
        }
        final int w = src.getWidth();
        final int h = src.getHeight();
        final int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        toast(a, "Traitement…");
        new Thread(() -> {
            try {
                final Bitmap out = filter(px, w, h, which);
                a.runOnUiThread(() -> {
                    if (!dv.addImageLayer("Filtre " + FILTERS[which], out)) {
                        toast(a, "Impossible d'ajouter le calque.");
                    }
                });
            } catch (Throwable t) {
                a.runOnUiThread(() -> toast(a, "Échec du traitement (mémoire ?)."));
            }
        }).start();
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static int post(int v) {
        return Math.min(255, (v * 4 / 256) * 255 / 3);
    }

    private static Bitmap filter(int[] px, int w, int h, int which) {
        int n = w * h;
        int[] out = new int[n];
        Bitmap res = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);

        if (which == 6) {
            Bitmap b = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
            int f = Math.max(4, Math.min(w, h) / 150);
            Bitmap small = Bitmap.createScaledBitmap(b, Math.max(1, w / f), Math.max(1, h / f), true);
            Canvas c = new Canvas(res);
            Paint pt = new Paint(Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(small, new Rect(0, 0, small.getWidth(), small.getHeight()),
                    new Rect(0, 0, w, h), pt);
            return res;
        }

        if (which == 7) {
            int[] lum = new int[n];
            for (int i = 0; i < n; i++) {
                int c = px[i];
                lum[i] = (((c >> 16) & 255) * 299 + ((c >> 8) & 255) * 587 + (c & 255) * 114) / 1000;
            }
            Arrays.fill(out, 0xFFFFFFFF);
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    int i = y * w + x;
                    int gx = -lum[i - w - 1] - 2 * lum[i - 1] - lum[i + w - 1]
                            + lum[i - w + 1] + 2 * lum[i + 1] + lum[i + w + 1];
                    int gy = -lum[i - w - 1] - 2 * lum[i - w] - lum[i - w + 1]
                            + lum[i + w - 1] + 2 * lum[i + w] + lum[i + w + 1];
                    int v = 255 - Math.min(255, Math.abs(gx) + Math.abs(gy));
                    out[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
                }
            }
            res.setPixels(out, 0, w, 0, 0, w, h);
            return res;
        }

        for (int i = 0; i < n; i++) {
            int c = px[i];
            int a = c >>> 24;
            int r = (c >> 16) & 255;
            int g = (c >> 8) & 255;
            int b = c & 255;
            int l = (r * 299 + g * 587 + b * 114) / 1000;
            switch (which) {
                case 0:
                    r = l;
                    g = l;
                    b = l;
                    break;
                case 1: {
                    int nr = (r * 393 + g * 769 + b * 189) / 1000;
                    int ng = (r * 349 + g * 686 + b * 168) / 1000;
                    int nb = (r * 272 + g * 534 + b * 131) / 1000;
                    r = Math.min(255, nr);
                    g = Math.min(255, ng);
                    b = Math.min(255, nb);
                    break;
                }
                case 2:
                    r = 255 - r;
                    g = 255 - g;
                    b = 255 - b;
                    break;
                case 3: {
                    int v = l >= 128 ? 255 : 0;
                    r = v;
                    g = v;
                    b = v;
                    break;
                }
                case 4:
                    r = post(r);
                    g = post(g);
                    b = post(b);
                    break;
                case 5:
                    r = clamp((r - 128) * 3 / 2 + 128);
                    g = clamp((g - 128) * 3 / 2 + 128);
                    b = clamp((b - 128) * 3 / 2 + 128);
                    break;
                default:
                    break;
            }
            out[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
        res.setPixels(out, 0, w, 0, 0, w, h);
        return res;
    }

    // ------------------------------------------------------------------
    // Remplissage de trame
    // ------------------------------------------------------------------

    private static final String[] TRAMES0 = {
            "Pois 10 %", "Pois 20 %", "Pois 30 %", "Pois 50 %", "Pois 70 %",
            "Lignes 30 %", "Lignes 50 %", "Hachures croisées", "Damier"
    };
    private static final int[] T_TYPE0 = {0, 0, 0, 0, 0, 1, 1, 2, 3};
    private static final int[] T_PCT0 = {10, 20, 30, 50, 70, 30, 50, 30, 50};

    private static final String[] TRAMES;
    private static final int[] T_TYPE;
    private static final int[] T_PCT;

    static {
        String[] gn = {"Pois 45°", "Pois carrés", "Lignes 45°", "Lignes horizontales",
                "Lignes verticales", "Lignes -45°", "Hachures croisées droites",
                "Hachures croisées diagonales", "Grain", "Ondes", "Pois alignés", "Losanges", "Anneaux"};
        int[] gt = {0, 4, 1, 5, 6, 7, 8, 14, 9, 11, 12, 13, 15};
        int[][] gp = {{5, 15, 25, 40, 60, 80}, {10, 20, 30, 40, 50, 60, 70, 80},
                {10, 20, 40, 60, 70, 80}, {10, 20, 30, 40, 50, 60, 70},
                {10, 20, 30, 40, 50, 60, 70}, {10, 20, 30, 40, 50, 60},
                {10, 20, 30, 40}, {10, 20, 30, 40}, {5, 10, 15, 20, 30, 40, 50, 60},
                {30, 50, 70}, {10, 20, 30, 50, 70}, {10, 20, 30, 50, 70}, {20, 40, 60}};
        int[][] gs = {{1, 2, 3}, {1, 0, 2, 3}, {1, 0, 2, 3}, {1, 0, 2, 3}, {1, 0, 2},
                {1, 0, 2}, {1, 0, 2, 3}, {1, 0, 2, 3}, {4, 0, 5}, {0}, {1, 0, 2}, {1, 0, 2}, {1, 0, 2}};
        String[] sn = {"", " · fin", " · large", " · très large", " · très fin", " · gros"};
        java.util.ArrayList<String> nm = new java.util.ArrayList<>();
        java.util.ArrayList<Integer> ty = new java.util.ArrayList<>();
        java.util.ArrayList<Integer> pc = new java.util.ArrayList<>();
        String[] om = {"Ombre légère", "Ombre moyenne", "Ombre forte", "Ombre dégradée vers le bas", "Ombre dégradée vers le haut"};
        int[] ot = {1000, 1000, 1000, 1001, 1002};
        int[] op = {20, 40, 65, 0, 0};
        for (int i = 0; i < om.length; i++) {
            nm.add(om[i]);
            ty.add(ot[i]);
            pc.add(op[i]);
        }
        for (int i = 0; i < TRAMES0.length; i++) {
            nm.add(TRAMES0[i]);
            ty.add(T_TYPE0[i]);
            pc.add(T_PCT0[i]);
        }
        for (int g = 0; g < gn.length; g++) {
            for (int s : gs[g]) {
                for (int p : gp[g]) {
                    nm.add(gn[g] + " " + p + " %" + sn[s]);
                    ty.add(gt[g] + 100 * s);
                    pc.add(p);
                }
            }
        }
        TRAMES = nm.toArray(new String[0]);
        T_TYPE = new int[ty.size()];
        T_PCT = new int[pc.size()];
        for (int i = 0; i < T_TYPE.length; i++) {
            T_TYPE[i] = ty.get(i);
            T_PCT[i] = pc.get(i);
        }
    }

    static boolean trameArmed;
    private static int[] TCOL;
    private static int TDEF;
    private static int trameSel = -1;
    private static android.view.View trameLive;
    private static final Path liveTrace = new Path();
    private static float liveWidth = 4f;
    private static int liveColor = 0x99000000;

    private static void attachLive(Activity a, final DrawingView dv) {
        if (trameLive != null || !(dv.getParent() instanceof android.widget.FrameLayout)) {
            return;
        }
        final android.widget.FrameLayout par = (android.widget.FrameLayout) dv.getParent();
        trameLive = new android.view.View(a) {
            private final Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                if (liveTrace.isEmpty()) {
                    return;
                }
                lp.setStyle(Paint.Style.STROKE);
                lp.setStrokeCap(Paint.Cap.ROUND);
                lp.setStrokeJoin(Paint.Join.ROUND);
                lp.setStrokeWidth(liveWidth);
                lp.setColor(liveColor);
if (liveShader != null && dv.importViewMatrix() != null) { liveShader.setLocalMatrix(dv.importViewMatrix()); lp.setColor(0xFF000000); lp.setShader(liveShader); } else lp.setShader(null);
                c.drawPath(liveTrace, lp);
            }
        };
        trameLive.setClickable(false);
        trameLive.setFocusable(false);
        par.addView(trameLive, par.indexOfChild(dv) + 1, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static android.graphics.BitmapShader liveShader;

    private static void prepareLive(DrawingView dv, int which, int color) {
        liveShader = null;
        int w = dv.getPageWidth(), h = dv.getPageHeight();
        if (w <= 0 || h <= 0) return;
        new Thread(() -> {
            try {
                int cell = Math.max(6, Math.min(w, h) / 120);
                int[] px = new int[w * h];
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) px[y * w + x] = tramePixel(which, color, x, y, cell, 0, h - 1);
                Bitmap b = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
                dv.post(() -> liveShader = new android.graphics.BitmapShader(b,
                        android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
            } catch (OutOfMemoryError ignored) { }
        }).start();
    }

    private static void detachLive() {
        if (trameLive != null && trameLive.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) trameLive.getParent()).removeView(trameLive);
        }
        trameLive = null;
        liveTrace.reset();
    }

    private static void liveClear() {
        liveTrace.reset();
        if (trameLive != null) {
            trameLive.invalidate();
        }
    }

    private static float liveScale(DrawingView dv, float x, float y) {
        int w = dv.getPageWidth();
        int h = dv.getPageHeight();
        float[] a0 = toPage(dv, x, y, w, h);
        float[] a1 = toPage(dv, x + 50f, y, w, h);
        if (a0 == null || a1 == null || a1[0] == a0[0]) {
            return 1f;
        }
        return 50f / Math.abs(a1[0] - a0[0]);
    }

    private static void liveUpdate(DrawingView dv, java.util.ArrayList<float[]> pts) {
        if (trameLive == null || pts.size() < 2) {
            return;
        }
        liveWidth = Math.max(2f, dv.getPenSize()) * liveScale(dv, pts.get(0)[0], pts.get(0)[1]);
        liveTrace.reset();
        boolean fst = true;
        for (float[] p : pts) {
            if (fst) {
                liveTrace.moveTo(p[0], p[1]);
                liveTrace.lineTo(p[0] + 0.1f, p[1]);
                fst = false;
            } else {
                liveTrace.lineTo(p[0], p[1]);
            }
        }
        trameLive.invalidate();
    }

    static void disarmTrame(DrawingView dv) {
        if (trameArmed) {
            dv.setOnTouchListener(null);
            trameArmed = false;
            trameSel = -1;
            detachLive();
        }
    }

    static String toolName(int tool) {
        switch (tool) {
            case 0: return "Stylo";
            case 1: return "Flou";
            case 2: return "Remplissage";
            case 3: return "Lasso";
            case 4: return "Estompe";
            case 5: return "Gomme";
            case 6: return "Tracé auto";
            default: return "";
        }
    }

    static void setToolLabel(Activity a, DrawingView dv, String name) {
        if (!(dv.getParent() instanceof android.widget.FrameLayout)) {
            return;
        }
        android.widget.FrameLayout par = (android.widget.FrameLayout) dv.getParent();
        android.widget.TextView t = (android.widget.TextView) par.findViewWithTag("toolLabel");
        float d = a.getResources().getDisplayMetrics().density;
        if (t == null) {
            t = new android.widget.TextView(a);
            t.setTag("toolLabel");
            t.setTextColor(0xFFFFFFFF);
            t.setTextSize(11f);
            t.setAlpha(0.85f);
            t.setShadowLayer(4f * d, 0f, 0f, 0xFF000000);
            t.setClickable(false);
            t.setFocusable(false);
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL);
            lp.topMargin = (int) (8 * d);
            par.addView(t, lp);
        }
        t.setText(name);
        t.setVisibility(name == null || name.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    static void showTrame(final Activity a, final DrawingView dv) {
        final float d = a.getResources().getDisplayMetrics().density;
        int cur = dv.getToolColor() | 0xFF000000;
        if (TCOL == null || TCOL.length != TRAMES.length) {
            TCOL = new int[TRAMES.length];
            java.util.Arrays.fill(TCOL, cur);
        } else {
            for (int i = 0; i < TCOL.length; i++) {
                if (TCOL[i] == TDEF) {
                    TCOL[i] = cur;
                }
            }
        }
        TDEF = cur;
        final int[] colors = TCOL;
        final java.util.ArrayList<Integer> vus = new java.util.ArrayList<>();
        final AlertDialog[] dlg = new AlertDialog[1];
        final int[] cat = {0};
        final String[] q = {""};
        final String[] cats = {"Tout", "Ombres", "Pois", "Lignes", "Hachures", "Grain", "Autres", "★ Favoris"};
        final String[][] kw = {{}, {"ombre"}, {"pois"}, {"ligne"}, {"hachures"}, {"grain"}, {"damier", "ondes"}, {""}};
        final Runnable[] refresh = new Runnable[1];
        final android.widget.TextView titre = new android.widget.TextView(a);
        titre.setTextColor(0xFFFFFFFF);
        titre.setTextSize(20f);
        titre.setTypeface(null, android.graphics.Typeface.BOLD);
        final android.widget.ListView list = new android.widget.ListView(a);
        list.setBackgroundColor(0xFFFFFFFF);
        list.setDivider(new android.graphics.drawable.ColorDrawable(0xFFDDDDDD));
        list.setDividerHeight(1);
        final android.widget.BaseAdapter ad = new android.widget.BaseAdapter() {
            @Override public int getCount() { return vus.size(); }
            @Override public Object getItem(int i) { return TRAMES[vus.get(i)]; }
            @Override public long getItemId(int i) { return vus.get(i); }
            @Override public android.view.View getView(int i, android.view.View v,
                                                       android.view.ViewGroup p) {
                final int idx = vus.get(i);
                android.widget.LinearLayout row = new android.widget.LinearLayout(a);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                if (idx == trameSel) {
                    row.setBackgroundColor(0xFFE6E6E6);
                }
                row.setPadding((int) (8 * d), (int) (6 * d), (int) (8 * d), (int) (6 * d));
                android.widget.ImageView iv = new android.widget.ImageView(a);
                iv.setImageBitmap(tramePreview(idx, colors[idx]));
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
                iv.setFocusable(false);
                row.addView(iv, new android.widget.LinearLayout.LayoutParams((int) (56 * d), (int) (56 * d)));
                android.widget.TextView tv = new android.widget.TextView(a);
                tv.setText(TRAMES[idx]);
                tv.setTextSize(15f);
                tv.setTextColor(0xFF222222);
                tv.setPadding((int) (12 * d), 0, 0, 0);
                row.addView(tv, new android.widget.LinearLayout.LayoutParams(0,
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                android.widget.TextView dot = roundBtn(a, "●", colors[idx]);
                dot.setOnClickListener(x -> ColorPickerDialog.show(a, colors[idx], c -> {
                    colors[idx] = c | 0xFF000000;
                    notifyDataSetChanged();
                }));
                row.addView(dot);
                android.widget.TextView plus = roundBtn(a, "+", 0xFF222222);
                plus.setOnClickListener(x -> {
                    if (dlg[0] != null) {
                        dlg[0].dismiss();
                    }
                    armTrame(a, dv, idx, colors[idx]);
                });
                row.addView(plus);
                return row;
            }
        };
        list.setAdapter(ad);
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            Favoris.basculer(a, "trames", (int) id);
            android.widget.Toast.makeText(a, "Favoris mis à jour", 0).show();
            return true;
        });
        list.setOnItemClickListener((p, v, pos, id) -> {
            if (dlg[0] != null) {
                dlg[0].dismiss();
            }
            armTrame(a, dv, (int) id, colors[(int) id]);
        });
        refresh[0] = () -> {
            String[] mots = q[0].toLowerCase(java.util.Locale.FRENCH).trim().split("\\s+");
            vus.clear();
            for (int i = 0; i < TRAMES.length; i++) {
                String nom = TRAMES[i].toLowerCase(java.util.Locale.FRENCH);
                boolean ok = true;
                for (String m : mots) {
                    ok &= nom.contains(m);
                }
                if (ok && cat[0] > 0) {
                    boolean any = false;
                    for (String k : kw[cat[0]]) {
                        any |= nom.contains(k);
                    }
                    ok = any;
                }
                if (ok) {
                    if (cat[0] != 7 || Favoris.est(a, "trames", i)) vus.add(i);
                }
            }
            titre.setText("Trames (" + vus.size() + ")");
            ad.notifyDataSetChanged();
        };
        final android.widget.TextView dots = new android.widget.TextView(a);
        dots.setText("⋮");
        dots.setTextSize(26f);
        dots.setTextColor(0xFFFFFFFF);
        dots.setPadding((int) (12 * d), 0, (int) (8 * d), 0);
        final Runnable recolor = () -> ColorPickerDialog.show(a, dv.getToolColor() | 0xFF000000,
                c -> recolorer(a, dv, c | 0xFF000000));
        dots.setOnClickListener(x -> {
            android.widget.PopupMenu pm = new android.widget.PopupMenu(a, dots);
            pm.getMenu().add("Recolorer les trames posées");
            pm.getMenu().add("Quitter la trame (revenir au pinceau)");
            pm.setOnMenuItemClickListener(it -> {
                if (it.getTitle().toString().startsWith("Quitter")) {
                    disarmTrame(dv);
                } else {
                    recolor.run();
                }
                return true;
            });
            pm.show();
        });
        android.widget.LinearLayout head = new android.widget.LinearLayout(a);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        head.addView(titre, new android.widget.LinearLayout.LayoutParams(0,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(dots);
        final android.widget.EditText cherche = new android.widget.EditText(a);
        cherche.setSingleLine(true);
        cherche.setHint("Chercher : ombre, pois 30, lignes…");
        cherche.setTextSize(14f);
        cherche.setTextColor(0xFF000000);
        cherche.setHintTextColor(0xFF777777);
        cherche.setBackgroundColor(0xFFFFFFFF);
        cherche.setPadding((int) (12 * d), (int) (8 * d), (int) (12 * d), (int) (8 * d));
        cherche.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int f) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                q[0] = s.toString();
                refresh[0].run();
            }
        });
        final android.widget.LinearLayout side = new android.widget.LinearLayout(a);
        side.setOrientation(android.widget.LinearLayout.VERTICAL);
        side.setBackgroundColor(0xFF000000);
        final android.widget.TextView[] cv = new android.widget.TextView[cats.length];
        for (int i = 0; i < cats.length; i++) {
            final int ci = i;
            android.widget.TextView t = new android.widget.TextView(a);
            t.setText(cats[i]);
            t.setTextSize(12f);
            t.setGravity(android.view.Gravity.CENTER);
            t.setPadding(0, (int) (14 * d), 0, (int) (14 * d));
            t.setTextColor(i == 0 ? 0xFFFFFFFF : 0xFF888888);
            t.setBackgroundColor(i == 0 ? 0xFF333333 : 0);
            t.setOnClickListener(x -> {
                cat[0] = ci;
                for (int j = 0; j < cv.length; j++) {
                    cv[j].setTextColor(j == ci ? 0xFFFFFFFF : 0xFF888888);
                    cv[j].setBackgroundColor(j == ci ? 0xFF333333 : 0);
                }
                refresh[0].run();
            });
            cv[i] = t;
            side.addView(t, new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        android.widget.LinearLayout body = new android.widget.LinearLayout(a);
        body.addView(side, new android.widget.LinearLayout.LayoutParams((int) (76 * d),
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(list, new android.widget.LinearLayout.LayoutParams(0,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        android.widget.TextView bas = new android.widget.TextView(a);
        bas.setText("Recolorer les trames posées");
        bas.setTextColor(0xFFFFFFFF);
        bas.setTextSize(14f);
        bas.setGravity(android.view.Gravity.CENTER);
        bas.setPadding(0, (int) (12 * d), 0, (int) (12 * d));
        bas.setOnClickListener(x -> recolor.run());
        android.widget.LinearLayout root = new android.widget.LinearLayout(a);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (6 * d));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFF4A4A4A);
        bg.setCornerRadius(16 * d);
        root.setBackground(bg);
        root.addView(head);
        root.addView(cherche, new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(body, new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, (int) (360 * d)));
        root.addView(bas);
        dlg[0] = new AlertDialog.Builder(a).setView(root).create();
        dlg[0].show();
        if (dlg[0].getWindow() != null) {
            dlg[0].getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            dlg[0].getWindow().setGravity(android.view.Gravity.BOTTOM);
            root.post(() -> { root.setTranslationY(root.getHeight()); root.animate().translationY(0).setDuration(220).start(); });
            dlg[0].getWindow().setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.96f),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        refresh[0].run();
    }

    private static android.widget.TextView roundBtn(Activity a, String s, int color) {
        float d = a.getResources().getDisplayMetrics().density;
        android.widget.TextView t = new android.widget.TextView(a);
        t.setText(s);
        t.setTextSize(18f);
        t.setTextColor(color);
        t.setGravity(android.view.Gravity.CENTER);
        t.setFocusable(false);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(0xFFFFFFFF);
        g.setStroke((int) (1.5f * d), 0xFFBBBBBB);
        t.setBackground(g);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams((int) (40 * d), (int) (40 * d));
        lp.leftMargin = (int) (8 * d);
        t.setLayoutParams(lp);
        return t;
    }

    private static void recolorer(Activity a, DrawingView dv, int color) {
        DrawingLayer l = dv.calqueTrame();
        if (l == null) {
            toast(a, "Aucune trame à recolorer.");
            return;
        }
        Bitmap b = l.bitmap.copy(Bitmap.Config.ARGB_8888, true);
        new android.graphics.Canvas(b).drawColor(color, android.graphics.PorterDuff.Mode.SRC_IN);
        if (!dv.replaceLayerContent(l, b)) {
            toast(a, "Recoloriage impossible.");
        }
        b.recycle();
    }

    private static int tramePixel(int which, int color, int x, int y, int cell, int minY, int maxY) {
        int t = T_TYPE[which];
        if (t == 1000) {
            return (color & 0x00FFFFFF) | (T_PCT[which] * 255 / 100) << 24;
        }
        if (t > 1000) {
            float u = (y - minY) / (float) Math.max(1, maxY - minY);
            if (t == 1002) {
                u = 1f - u;
            }
            return toneOn(0, 5 + Math.round(65 * u), x, y, cell) ? color : 0;
        }
        return toneOn(t, T_PCT[which], x, y, cell) ? color : 0;
    }

    private static Bitmap tramePreview(int which, int color) {
        final int s = 96;
        int[] out = new int[s * s];
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                out[y * s + x] = tramePixel(which, color, x, y, 8, 0, s);
            }
        }
        Bitmap motif = Bitmap.createBitmap(out, s, s, Bitmap.Config.ARGB_8888);
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        b.eraseColor(android.graphics.Color.WHITE);
        new android.graphics.Canvas(b).drawBitmap(motif, 0f, 0f, null);
        return b;
    }

    private static void armTrame(final Activity a, final DrawingView dv, final int which, final int color) {
        toast(a, "Trame active : touche les zones. Deux doigts : déplacer la page. Change d'outil pour arrêter.");
        trameArmed = true;
        trameSel = which;
        attachLive(a, dv);
        liveColor = (color & 0xFFFFFF) | 0x99000000;
        setToolLabel(a, dv, "Trame · " + TRAMES[which]);
        final boolean[] multi = {false};
        final java.util.ArrayList<float[]> pts = new java.util.ArrayList<>();
        final boolean[] drag = {false};
        prepareLive(dv, which, color);
        dv.setOnTouchListener((v, e) -> {
            int act = e.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                multi[0] = false;
                drag[0] = false;
                pts.clear();
                pts.add(new float[]{e.getX(), e.getY()});
                liveClear();
                return true;
            }
            if (act == MotionEvent.ACTION_POINTER_DOWN || e.getPointerCount() >= 2) {
                multi[0] = true;
            }
            if (multi[0]) {
                if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                    multi[0] = false;
                }
                return false;
            }
            if (act == MotionEvent.ACTION_MOVE) {
                if (pts.isEmpty()) {
                    return true;
                }
                float[] f = pts.get(0);
                liveUpdate(dv, pts);
                float dx = e.getX() - f[0];
                float dy = e.getY() - f[1];
                if (!drag[0] && dx * dx + dy * dy > 400f) {
                    drag[0] = true;
                }
                if (drag[0]) {
                    pts.add(new float[]{e.getX(), e.getY()});
                }
                return true;
            }
            if (act == MotionEvent.ACTION_UP) {
                if (drag[0]) {
                    pts.add(new float[]{e.getX(), e.getY()});
                    paintTrame(a, dv, which, color, new java.util.ArrayList<>(pts));
                } else {
                    fillTrame(a, dv, which, color, e.getX(), e.getY());
                }
            }
            return true;
        });
    }

    /** Trame au pinceau : le glissé peint un masque, la trame n'est posée que dessus. */
    private static void paintTrame(final Activity a, final DrawingView dv, final int which,
                                   final int color, final java.util.ArrayList<float[]> pts) {
        if (trameBusy) {
            toast(a, "Remplissage en cours, patiente…");
            return;
        }
        final int w = dv.getPageWidth();
        final int h = dv.getPageHeight();
        if (w <= 0 || h <= 0 || pts.size() < 2) {
            return;
        }
        final Path path = new Path();
        boolean first = true;
        for (float[] p : pts) {
            float[] q = toPage(dv, p[0], p[1], w, h);
            if (q == null) {
                first = true;
                continue;
            }
            if (first) {
                path.moveTo(q[0], q[1]);
                path.lineTo(q[0] + 0.1f, q[1]);
                first = false;
            } else {
                path.lineTo(q[0], q[1]);
            }
        }
        final float bw = Math.max(2f, dv.getPenSize());
        trameBusy = true;
        toast(a, "Traitement…");
        new Thread(() -> {
            Bitmap mask = null;
            Bitmap bmp = null;
            try {
                mask = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
                Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG);
                pp.setStyle(Paint.Style.STROKE);
                pp.setStrokeCap(Paint.Cap.ROUND);
                pp.setStrokeJoin(Paint.Join.ROUND);
                pp.setStrokeWidth(bw);
                pp.setColor(Color.BLACK);
                new Canvas(mask).drawPath(path, pp);
                final int stride = mask.getRowBytes();
                java.nio.ByteBuffer bb = java.nio.ByteBuffer.allocate(mask.getByteCount());
                mask.copyPixelsToBuffer(bb);
                mask.recycle();
                mask = null;
                final byte[] m = bb.array();
                bb = null;
                int minY = h;
                int maxY = 0;
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        if ((m[y * stride + x] & 0xFF) > 100) {
                            minY = Math.min(minY, y);
                            maxY = Math.max(maxY, y);
                            break;
                        }
                    }
                }
                if (maxY < minY) {
                    a.runOnUiThread(() -> {
                        trameBusy = false;
                    });
                    return;
                }
                int[] px = new int[w * h];
                DrawingLayer ancien = dv.calqueTrame();
                if (ancien != null) {
                    // chaque trame = son propre calque
                }
                int cell = Math.max(6, Math.min(w, h) / 120);
                for (int y = minY; y <= maxY; y++) {
                    for (int x = 0; x < w; x++) {
                        if ((m[y * stride + x] & 0xFF) > 100) {
                            px[y * w + x] = tramePixel(which, color, x, y, cell, minY, maxY);
                        }
                    }
                }
                bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                bmp.setPixels(px, 0, w, 0, 0, w, h);
                final Bitmap done = bmp;
                a.runOnUiThread(() -> {
                    boolean ok = false;
                    liveClear();
                    try {
                        DrawingLayer cible = dv.calqueTrame();
                        ok = dv.addImageLayer("Trame", done);
                    } catch (Throwable t) {
                        ok = false;
                    }
                    if (!ok) {
                        if (!done.isRecycled()) {
                            done.recycle();
                        }
                        toast(a, "Impossible d'ajouter le calque (mémoire ?).");
                    }
                    trameBusy = false;
                });
            } catch (Throwable t) {
                if (mask != null && !mask.isRecycled()) {
                    mask.recycle();
                }
                if (bmp != null && !bmp.isRecycled()) {
                    bmp.recycle();
                }
                a.runOnUiThread(() -> {
                    trameBusy = false;
                    toast(a, "Échec du traitement (mémoire ?).");
                });
            }
        }).start();
    }

    private static float[] toPage(DrawingView dv, float vx, float vy, int w, int h) {
        Matrix m = dv.importViewMatrix();
        if (m == null) {
            return null;
        }
        float[] p = {vx, vy};
        Matrix inv = new Matrix();
        if (m.invert(inv)) {
            inv.mapPoints(p);
            if (p[0] >= 0 && p[1] >= 0 && p[0] < w && p[1] < h) {
                return p;
            }
        }
        p[0] = vx;
        p[1] = vy;
        m.mapPoints(p);
        if (p[0] >= 0 && p[1] >= 0 && p[0] < w && p[1] < h) {
            return p;
        }
        return null;
    }

    private static boolean near(int c, int c0, int tol) {
        int da = Math.abs((c >>> 24) - (c0 >>> 24));
        int dr = Math.abs(((c >> 16) & 255) - ((c0 >> 16) & 255));
        int dg = Math.abs(((c >> 8) & 255) - ((c0 >> 8) & 255));
        int db = Math.abs((c & 255) - (c0 & 255));
        return da + dr + dg + db <= tol * 4;
    }

    private static byte[] flood(int[] px, int w, int h, int sx, int sy, int tol) {
        byte[] mark = new byte[w * h];
        int c0 = px[sy * w + sx];
        int[] stack = new int[4096];
        int sp = 0;
        stack[sp++] = sy * w + sx;
        while (sp > 0) {
            int p = stack[--sp];
            int y = p / w;
            int x = p - y * w;
            if (mark[p] != 0 || !near(px[p], c0, tol)) {
                continue;
            }
            int xl = x;
            int xr = x;
            while (xl > 0 && mark[y * w + xl - 1] == 0 && near(px[y * w + xl - 1], c0, tol)) {
                xl--;
            }
            while (xr < w - 1 && mark[y * w + xr + 1] == 0 && near(px[y * w + xr + 1], c0, tol)) {
                xr++;
            }
            for (int i = xl; i <= xr; i++) {
                mark[y * w + i] = 1;
            }
            for (int yy = y - 1; yy <= y + 1; yy += 2) {
                if (yy < 0 || yy >= h) {
                    continue;
                }
                boolean in = false;
                for (int i = xl; i <= xr; i++) {
                    int q = yy * w + i;
                    boolean ok = mark[q] == 0 && near(px[q], c0, tol);
                    if (ok && !in) {
                        if (sp == stack.length) {
                            stack = Arrays.copyOf(stack, sp * 2);
                        }
                        stack[sp++] = q;
                        in = true;
                    } else if (!ok) {
                        in = false;
                    }
                }
            }
        }
        return mark;
    }

    private static byte[] grow(byte[] src, int w, int h) {
        byte[] g = src.clone();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = y * w + x;
                if (src[p] != 0) {
                    continue;
                }
                if ((x > 0 && src[p - 1] != 0) || (x < w - 1 && src[p + 1] != 0)
                        || (y > 0 && src[p - w] != 0) || (y < h - 1 && src[p + w] != 0)) {
                    g[p] = 1;
                }
            }
        }
        return g;
    }

    private static final float[] TONE_SCALE = {1f, 0.6f, 1.6f, 2.4f, 0.5f, 2f};

    private static float fr(float v) {
        return v - (float) Math.floor(v);
    }

    private static boolean toneNew(int type, int pct, int x, int y, int cell) {
        float f = pct / 100f;
        switch (type) {
            case 4: {
                float du = fr(x / (float) cell) - 0.5f;
                float dv = fr(y / (float) cell) - 0.5f;
                return du * du + dv * dv <= f / (float) Math.PI;
            }
            case 5:
                return fr(y / (float) cell) < f;
            case 6:
                return fr(x / (float) cell) < f;
            case 7:
                return fr((x - y) * 0.70710678f / cell) < f;
            case 8:
                return fr(x / (float) cell) < f * 0.5f || fr(y / (float) cell) < f * 0.5f;
            case 14: {
                float u = (x + y) * 0.70710678f / cell;
                float v = (x - y) * 0.70710678f / cell;
                return fr(u) < f * 0.5f || fr(v) < f * 0.5f;
            }
            case 9: {
                int c = Math.max(1, cell / 3);
                int h = (x / c) * 73856093 ^ (y / c) * 19349663;
                h ^= h >>> 13;
                h *= 0x5bd1e995;
                h ^= h >>> 15;
                return ((h >>> 4) & 1023) < f * 1024f;
            }
            case 12: {
                float du = fr(x / (float) cell) - 0.5f;
                float dv = fr(y / (float) cell) - 0.5f;
                return du * du + dv * dv <= f / (float) Math.PI;
            }
            case 13: {
                float du = Math.abs(fr(x / (float) cell) - 0.5f);
                float dv = Math.abs(fr(y / (float) cell) - 0.5f);
                return du + dv <= (float) Math.sqrt(f / 2f);
            }
            case 15: {
                float du = fr(x / (float) cell) - 0.5f;
                float dv = fr(y / (float) cell) - 0.5f;
                return fr((float) Math.sqrt(du * du + dv * dv) * 3f) < f;
            }
            case 11: {
                float yy = y + cell * 0.6f
                        * (float) Math.sin(x * 6.2831853f / (cell * 4f));
                return fr(yy / cell) < f;
            }
            default:
                return false;
        }
    }

    private static boolean toneOn(int type, int pct, int x, int y, int cell) {
        int sIdx = type / 100;
        type = type % 100;
        if (sIdx > 0 && sIdx < TONE_SCALE.length) {
            cell = Math.max(2, Math.round(cell * TONE_SCALE[sIdx]));
        }
        if (type >= 4) {
            return toneNew(type, pct, x, y, cell);
        }
        float f = pct / 100f;
        switch (type) {
            case 0: {
                float u = (x + y) * 0.70710678f / cell;
                float v = (x - y) * 0.70710678f / cell;
                float du = (u - (float) Math.floor(u)) - 0.5f;
                float dv = (v - (float) Math.floor(v)) - 0.5f;
                return du * du + dv * dv <= f / (float) Math.PI;
            }
            case 1: {
                float u = (x + y) * 0.70710678f / cell;
                return (u - (float) Math.floor(u)) < f;
            }
            case 2: {
                float u = (x + y) * 0.70710678f / cell;
                float v = (x - y) * 0.70710678f / cell;
                return (u - (float) Math.floor(u)) < 0.2f || (v - (float) Math.floor(v)) < 0.2f;
            }
            default: {
                int c = Math.max(2, cell / 2);
                return (((x / c) + (y / c)) % 2) == 0;
            }
        }
    }

    static int toneCount() { return TRAMES.length; } static String toneName(int i) { return TRAMES[i]; } static boolean toneUsable(int i) { return T_TYPE[i] < 1000; } static boolean toneAt(int i, int x, int y, int cell) { return toneOn(T_TYPE[i], T_PCT[i], x, y, cell); }
    private static volatile boolean trameBusy;

    private static void fillTrame(final Activity a, final DrawingView dv, final int which,
                                  final int color, float vx, float vy) {
        if (trameBusy) {
            toast(a, "Remplissage en cours, patiente…");
            return;
        }
        Bitmap src = dv.snapshotSansTrame();
        if (src == null) {
            toast(a, "Rien à remplir.");
            return;
        }
        final int w = src.getWidth();
        final int h = src.getHeight();
        float[] pt = toPage(dv, vx, vy, w, h);
        if (pt == null) {
            src.recycle();
            toast(a, "Touche à l'intérieur de la page.");
            return;
        }
        final int sx = (int) pt[0];
        final int sy = (int) pt[1];
        final int[] px;
        try {
            px = new int[w * h];
        } catch (OutOfMemoryError e) {
            src.recycle();
            toast(a, "Mémoire insuffisante : supprime ou fusionne des calques.");
            return;
        }
        src.getPixels(px, 0, w, 0, 0, w, h);
        src.recycle();
        trameBusy = true;
        toast(a, "Traitement…");
        new Thread(() -> {
            Bitmap bmp = null;
            try {
                byte[] r0 = flood(px, w, h, sx, sy, 40);
                final byte[] region = grow(r0, w, h);
                r0 = null;
                int cell = Math.max(6, Math.min(w, h) / 120);
                int minY = h;
                int maxY = 0;
                for (int i = 0; i < region.length; i++) {
                    if (region[i] != 0) {
                        minY = Math.min(minY, i / w);
                        maxY = Math.max(maxY, i / w);
                    }
                }
                DrawingLayer ancien = dv.calqueTrame();
                if (ancien != null) {
                    // chaque trame = son propre calque
                } else {
                    java.util.Arrays.fill(px, 0);
                }
                for (int y = minY; y <= maxY; y++) {
                    for (int x = 0; x < w; x++) {
                        if (region[y * w + x] != 0) {
                            px[y * w + x] = tramePixel(which, color, x, y, cell, minY, maxY);
                        }
                    }
                }
                bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                bmp.setPixels(px, 0, w, 0, 0, w, h);
                final Bitmap done = bmp;
                a.runOnUiThread(() -> {
                    boolean ok = false;
                    try {
                        DrawingLayer cible = dv.calqueTrame();
                        ok = dv.addImageLayer("Trame", done);
                    } catch (Throwable t) {
                        ok = false;
                    }
                    if (!ok) {
                        if (!done.isRecycled()) {
                            done.recycle();
                        }
                        toast(a, "Impossible d'ajouter le calque (mémoire ?).");
                    }
                    trameBusy = false;
                });
            } catch (Throwable t) {
                if (bmp != null && !bmp.isRecycled()) {
                    bmp.recycle();
                }
                a.runOnUiThread(() -> {
                    trameBusy = false;
                    toast(a, "Échec du traitement (mémoire ?).");
                });
            }
        }).start();
    }

    // ------------------------------------------------------------------
    // Onomatopées (100 modèles dessinés en vectoriel, insérés comme une image)
    // ------------------------------------------------------------------

    private static final String[] WORDS = {
            "BOUM", "BANG", "POW", "CRASH", "SPLASH", "ZOOM", "BZZZ", "TIC TAC", "DRING", "PAF",
            "CLAC", "SLAM", "BAM", "WHAM", "KABOOM", "BOOM", "SPLAT", "SMASH", "CRACK", "SNAP",
            "THUD", "WHOOSH", "VROOM", "SCREECH", "BEEP", "DING", "DONG", "KNOCK", "TOC TOC", "PLOP",
            "DRIP", "SPLOSH", "FLASH", "ZAP", "BZZT", "HISS", "GRRR", "ARGH", "HAHA", "HIHI",
            "SNIF", "ATCHOUM", "HOP", "PIM PAM", "PAN", "TCHAC", "VLAN", "CLING", "CLONK", "BADABOUM",
            "FLOP", "POUF", "CRAC", "TAC", "TOC", "PLAF", "SPLOTCH", "ZIP", "FWOOSH", "RUMBLE",
            "STOMP", "KICK", "PUNCH", "BONK", "CLANG", "TING", "TCHIC", "BIP", "RING", "BLAM",
            "BLAST", "ZING", "SWISH", "SLASH", "CHOMP", "GULP", "BURP", "HIC", "ZZZ", "TIC",
            "BRRR", "YAHOO", "WOW", "OUF", "HMM", "BOING", "SPROING", "TWANG", "POP", "FIZZ",
            "ドン", "ゴゴゴ", "ザワザワ", "ドキドキ", "ガシャン", "バキッ", "シーン", "キラキラ", "ビュン", "ドドド",
            "CLIC", "CLAP", "PSCHITT", "GLOUP", "SPLOUCH", "VROUM", "TUUT", "POUET", "DRIIING", "TCHOUF",
            "BRAOUM", "KRAK", "CRAAAC", "KLANG", "DONG DONG", "TCHAK", "SHHH", "CHUT", "PFFF", "HOURRA",
            "AÏE", "OUILLE", "BEURK", "MIAM", "SLURP", "CRUNCH", "MUNCH", "GLOUGLOU", "TCHIN", "SPLOUF",
            "VLOUF", "FLAP", "FLAP FLAP", "BATAPLAN", "PATATRAS", "TCHAF", "WHAP", "THWACK", "KLONK", "BONG",
            "RATATA", "TATATA", "PEW PEW", "BZZZT", "CRRRK", "SKRRR", "VRRRR", "SHING", "SLICE", "CHOP",
            "SWOOSH", "ZOUM", "TCHOUM", "FROUF", "FRRR", "SSSS", "PSSSS", "GRAOU", "WOUAF", "MIAOU",
            "COUIN", "BEEEH", "MEUH", "COCORICO", "CUI CUI", "CROA", "TCHIP", "GRRRR", "RRROAR", "ROAR",
            "LOL", "HAHAHA", "HEHE", "SNIFF", "BOUHOU", "SNIF SNIF", "HEIN", "EH", "OH", "AH",
            "ドーン", "バーン", "ガタン", "ゴロゴロ", "ピカッ", "ズキュン", "ニヤリ", "ワクワク", "ふわふわ", "ぷるぷる",
            "グサッ", "バシッ", "ズドン", "カチッ", "ガチャ", "ピンポン", "ゾワゾワ", "ハッ", "ギクッ", "メラメラ",
    };

    static void showOnomatopees(final Activity a, final ImageImporter imp) {
        final AlertDialog[] box = new AlertDialog[1];
        ScrollView sv = new ScrollView(a);
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(3);
        int cellW = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.84f / 3f);
        int cellH = cellW * 3 / 4;
        for (int i = 0; i < WORDS.length; i++) {
            final int idx = i;
            ImageView iv = new ImageView(a);
            iv.setImageBitmap(render(idx, 240, 180));
            iv.setBackgroundColor(0xFFFFFFFF);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cellW - 8;
            lp.height = cellH - 8;
            lp.setMargins(4, 4, 4, 4);
            iv.setLayoutParams(lp);
            iv.setOnClickListener(v -> {
                if (box[0] != null) {
                    box[0].dismiss();
                }
                imp.startWithBitmap(render(idx, 1200, 900), "Onomatopée ");
            });
            grid.addView(iv);
        }
        sv.addView(grid);
        box[0] = new AlertDialog.Builder(a)
                .setTitle("Onomatopées (200)")
                .setView(sv)
                .setNegativeButton("Fermer", null)
                .show();
    }

    private static Path burst(RectF a, int pts, float inner, int seed) {
        Path p = new Path();
        float cx = a.centerX();
        float cy = a.centerY();
        float rx = a.width() / 2f;
        float ry = a.height() / 2f;
        for (int i = 0; i < pts * 2; i++) {
            double ang = Math.PI * i / pts - Math.PI / 2;
            float k = (i % 2 == 0) ? 1f : inner;
            if (i % 2 == 0) {
                k *= 0.88f + 0.12f * (((i * 37 + seed * 11) % 10) / 9f);
            }
            float x = cx + (float) Math.cos(ang) * rx * k;
            float y = cy + (float) Math.sin(ang) * ry * k;
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.close();
        return p;
    }

    private static Path wavy(RectF a, int freq, float amp) {
        Path p = new Path();
        float cx = a.centerX();
        float cy = a.centerY();
        float rx = a.width() / 2f;
        float ry = a.height() / 2f;
        int n = 120;
        for (int i = 0; i <= n; i++) {
            double ang = 2 * Math.PI * i / n;
            float k = 1f - amp + amp * (float) Math.sin(freq * ang);
            float x = cx + (float) Math.cos(ang) * rx * k;
            float y = cy + (float) Math.sin(ang) * ry * k;
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.close();
        return p;
    }

    private static Path shapePath(int shape, RectF a, int idx) {
        switch (shape) {
            case 0:
                return burst(a, 14 + (idx % 5) * 2, 0.62f, idx);
            case 1:
                return wavy(a, 10, 0.09f);
            case 2: {
                Path p = new Path();
                float amp = Math.min(a.width(), a.height()) * 0.06f;
                float l = a.left + amp;
                float t = a.top + amp;
                float r = a.right - amp;
                float b = a.bottom - amp;
                int sx = 12;
                int sy = 8;
                p.moveTo(l, t);
                for (int i = 1; i <= sx; i++) {
                    p.lineTo(l + (r - l) * i / sx, t + ((i % 2 == 1) ? -amp : 0));
                }
                for (int i = 1; i <= sy; i++) {
                    p.lineTo(r + ((i % 2 == 1) ? amp : 0), t + (b - t) * i / sy);
                }
                for (int i = 1; i <= sx; i++) {
                    p.lineTo(r - (r - l) * i / sx, b + ((i % 2 == 1) ? amp : 0));
                }
                for (int i = 1; i <= sy; i++) {
                    p.lineTo(l + ((i % 2 == 1) ? -amp : 0), b - (b - t) * i / sy);
                }
                p.close();
                return p;
            }
            case 3: {
                float cx = a.centerX();
                float cy = a.centerY();
                float rx = a.width() / 2f;
                float ry = a.height() / 2f;
                Path cloud = new Path();
                cloud.addOval(new RectF(cx - rx * 0.62f, cy - ry * 0.62f, cx + rx * 0.62f, cy + ry * 0.62f),
                        Path.Direction.CW);
                for (int i = 0; i < 9; i++) {
                    double ang = 2 * Math.PI * i / 9;
                    Path ci = new Path();
                    ci.addCircle(cx + (float) Math.cos(ang) * rx * 0.62f,
                            cy + (float) Math.sin(ang) * ry * 0.62f,
                            Math.min(rx, ry) * 0.42f, Path.Direction.CW);
                    cloud.op(ci, Path.Op.UNION);
                }
                return cloud;
            }
            case 4:
                return wavy(a, 5, 0.07f);
            case 5:
                return burst(a, 9, 0.42f, idx);
            case 6: {
                Path p = new Path();
                float skew = a.width() * 0.12f;
                p.moveTo(a.left + skew, a.top);
                p.lineTo(a.right, a.top);
                p.lineTo(a.right - skew, a.bottom);
                p.lineTo(a.left, a.bottom);
                p.close();
                return p;
            }
            default:
                return null;
        }
    }

    static Bitmap render(int idx, int bw, int bh) {
        Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        String word = WORDS[idx];
        int shape = idx % 8;
        boolean dark = (idx % 4 == 3) && shape != 7;
        RectF area = new RectF(bw * 0.05f, bh * 0.05f, bw * 0.95f, bh * 0.95f);
        Path p = shapePath(shape, area, idx);
        float sw = Math.max(2f, bw * 0.012f);
        if (p != null) {
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(dark ? Color.BLACK : Color.WHITE);
            c.drawPath(p, fill);
            Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setStyle(Paint.Style.STROKE);
            line.setColor(Color.BLACK);
            line.setStrokeWidth(sw * 2f);
            line.setStrokeJoin(Paint.Join.ROUND);
            c.drawPath(p, line);
        }
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(100f);
        float tw = Math.max(1f, tp.measureText(word));
        float size = 100f * (p != null ? 0.60f : 0.88f) * bw / tw;
        float maxH = (p != null ? 0.40f : 0.60f) * bh;
        tp.setTextSize(Math.min(size, maxH));
        float baseY = bh / 2f - (tp.ascent() + tp.descent()) / 2f;
        float tilt = ((idx * 5) % 13) - 6;
        c.save();
        c.rotate(tilt, bw / 2f, bh / 2f);
        if (p == null) {
            Paint halo = new Paint(tp);
            halo.setStyle(Paint.Style.STROKE);
            halo.setStrokeJoin(Paint.Join.ROUND);
            halo.setStrokeWidth(tp.getTextSize() * 0.2f);
            halo.setColor(Color.WHITE);
            c.drawText(word, bw / 2f, baseY, halo);
        }
        tp.setColor(dark ? Color.WHITE : Color.BLACK);
        c.drawText(word, bw / 2f, baseY, tp);
        c.restore();
        return bmp;
    }
}
