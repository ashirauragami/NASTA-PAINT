package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/** Fenêtre Enregistrer : image (PNG, JPG, WebP, taille, éclaircir) et projet modifiable (.NPF, .NVP). */
public class ExportDialog {
    private static final String[] FMT = {"PNG", "JPG", "WebP"};
    private static final String[] EXT = {"png", "jpg", "webp"};
    private static final String[] NOM = {"Origine", "2K", "4K", "8K"};
    private static final int[] COTE = {0, 2048, 3840, 7680};

    public static void show(Activity a, Bitmap bmp) {
        show(a, bmp, null);
    }

    public static void show(final Activity a, final Bitmap bmp, final Project project) {
        if (bmp == null) {
            Toast.makeText(a, "Rien à enregistrer", Toast.LENGTH_SHORT).show();
            return;
        }
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        int p = dp(a, 20);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p, p, p, p);
        box.setBackground(shape(a, 0xFF151517, Ui.BORDER, Ui.R_CARD));

        TextView title = new TextView(a);
        title.setText("Enregistrer");
        title.setTextSize(18);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Ui.TEXT);
        box.addView(title);

        final int[] fmt = {0};
        final int[] sz = {0};
        final boolean[] clair = {false};

        box.addView(label(a, "IMAGE"));
        box.addView(chips(a, FMT, fmt));
        box.addView(label(a, "TAILLE"));
        box.addView(chips(a, NOM, sz));

        final TextView cl = new TextView(a);
        cl.setText("Éclaircir");
        cl.setTextSize(14);
        cl.setGravity(Gravity.CENTER);
        cl.setMinHeight(dp(a, 40));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(a, 10);
        cl.setLayoutParams(clp);
        style(a, cl, false);
        cl.setOnClickListener(v -> {
            clair[0] = !clair[0];
            style(a, cl, clair[0]);
        });
        box.addView(cl);

        TextView ok = new TextView(a);
        ok.setText("Enregistrer l'image");
        ok.setTextSize(15);
        ok.setTypeface(null, Typeface.BOLD);
        ok.setTextColor(Ui.BG);
        ok.setGravity(Gravity.CENTER);
        ok.setMinHeight(dp(a, 48));
        ok.setBackground(shape(a, Ui.TEXT, 0, Ui.R_FIELD));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(a, 16);
        ok.setLayoutParams(olp);
        ok.setOnClickListener(v -> {
            d.dismiss();
            run(a, bmp, COTE[sz[0]], clair[0], EXT[fmt[0]]);
        });
        box.addView(ok);

        if (project != null) {
            box.addView(label(a, "PROJET MODIFIABLE"));
            box.addView(fileRow(a, ".NPF", "Complet, tout le projet", () -> {
                d.dismiss();
                NastaArchive.exportProject(a, project, false);
            }));
            box.addView(fileRow(a, ".NVP", "Léger, pages en WebP", () -> {
                d.dismiss();
                NastaArchive.exportProject(a, project, true);
            }));
        }

        ScrollView sv = new ScrollView(a);
        sv.addView(box);
        d.setContentView(sv);
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.9f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static GradientDrawable shape(Activity a, int fill, int stroke, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(a, radius));
        if (stroke != 0) {
            g.setStroke(dp(a, 1), stroke);
        }
        return g;
    }

    private static TextView label(Activity a, String s) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(11);
        t.setTextColor(Ui.DIM);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(a, 18), 0, dp(a, 8));
        return t;
    }

    private static void style(Activity a, TextView t, boolean on) {
        t.setTextColor(on ? Ui.BG : Ui.TEXT);
        t.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
        t.setBackground(shape(a, on ? Ui.TEXT : 0, on ? 0 : Ui.BORDER_BTN, Ui.R_FIELD));
    }

    private static LinearLayout chips(final Activity a, String[] names, final int[] sel) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final List<TextView> all = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = new TextView(a);
            t.setText(names[i]);
            t.setTextSize(14);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(a, 40));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.leftMargin = dp(a, 6);
            }
            t.setLayoutParams(lp);
            t.setOnClickListener(v -> {
                sel[0] = idx;
                for (int k = 0; k < all.size(); k++) {
                    style(a, all.get(k), k == idx);
                }
            });
            all.add(t);
            row.addView(t);
        }
        for (int k = 0; k < all.size(); k++) {
            style(a, all.get(k), k == sel[0]);
        }
        return row;
    }

    private static View fileRow(Activity a, String ext, String desc, final Runnable r) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(a, 14), 0, dp(a, 14), 0);
        row.setMinimumHeight(dp(a, 52));
        row.setBackground(shape(a, 0, Ui.BORDER, Ui.R_FIELD));
        TextView e = new TextView(a);
        e.setText(ext);
        e.setTextSize(15);
        e.setTypeface(null, Typeface.BOLD);
        e.setTextColor(Ui.TEXT);
        e.setMinWidth(dp(a, 64));
        TextView t = new TextView(a);
        t.setText(desc);
        t.setTextSize(13);
        t.setTextColor(Ui.DIM);
        row.addView(e);
        row.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(a, 8);
        row.setLayoutParams(lp);
        row.setOnClickListener(v -> r.run());
        return row;
    }

    private static void run(final Activity a, final Bitmap src, final int cote,
                            final boolean clair, final String ext) {
        Toast.makeText(a, "Préparation…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Bitmap out = src;
            try {
                int w = src.getWidth(), h = src.getHeight();
                float k = cote == 0 ? 1f : Math.max(1f, (float) cote / Math.max(w, h));
                if (k > 1f || clair) {
                    Bitmap b = Bitmap.createBitmap(Math.round(w * k), Math.round(h * k),
                            Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(b);
                    Paint pt = new Paint(Paint.FILTER_BITMAP_FLAG);
                    if (clair) {
                        ColorMatrix m = new ColorMatrix(new float[]{
                                1.12f, 0, 0, 0, 10,
                                0, 1.12f, 0, 0, 10,
                                0, 0, 1.12f, 0, 10,
                                0, 0, 0, 1, 0});
                        pt.setColorFilter(new ColorMatrixColorFilter(m));
                    }
                    c.scale(k, k);
                    c.drawBitmap(src, 0, 0, pt);
                    out = b;
                }
            } catch (OutOfMemoryError e) {
                a.runOnUiThread(() -> Toast.makeText(a,
                        "Pas assez de mémoire : choisis une taille plus petite",
                        Toast.LENGTH_LONG).show());
                return;
            }
            final Bitmap fin = out;
            a.runOnUiThread(() -> PhoneSaver.save(a, fin, "NASTA-PAINT", ext));
        }).start();
    }
}
