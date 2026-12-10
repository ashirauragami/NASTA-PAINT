package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

/** Choix de la taille d'export (origine, 2K, 4K, 8K) et option éclaircir. */
public class ExportDialog {
    private static final String[] NOM = {"Taille d'origine", "2K (2048 px)", "4K (3840 px)", "8K (7680 px)"};
    private static final int[] COTE = {0, 2048, 3840, 7680};

    public static void show(final Activity a, final Bitmap bmp) {
        if (bmp == null) {
            Toast.makeText(a, "Rien à enregistrer", Toast.LENGTH_SHORT).show();
            return;
        }
        int p = (int) (16 * a.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p, p, p, 0);
        final RadioGroup g = new RadioGroup(a);
        for (int i = 0; i < NOM.length; i++) {
            RadioButton r = new RadioButton(a);
            r.setId(100 + i);
            r.setText(NOM[i]);
            g.addView(r);
        }
        g.check(100);
        final CheckBox cl = new CheckBox(a);
        cl.setText("Éclaircir");
        box.addView(g);
        box.addView(cl);
        new AlertDialog.Builder(a).setTitle("Enregistrer").setView(box)
                .setPositiveButton("Enregistrer", (d, w) ->
                        run(a, bmp, COTE[g.getCheckedRadioButtonId() - 100], cl.isChecked()))
                .setNegativeButton("Annuler", null).show();
    }

    private static void run(final Activity a, final Bitmap src, final int cote, final boolean clair) {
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
            a.runOnUiThread(() -> PhoneSaver.save(a, fin, "NASTA-PAINT"));
        }).start();
    }
}
