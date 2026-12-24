package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;

/** Après l'import : noir et blanc, puis suppression de l'arrière-plan. */
class ImageEffects {
    private final Activity a;
    private final DrawingView dv;
    private final DrawingLayer layer;
    private Bitmap full, small, shown, mask;
    private FrameLayout root;
    private ImageView view;
    private int tone, bg, brush, key;        // tone: 0 couleur, 1 gris, 2 N&B ; bg: 0 aucun, 1 auto, 2 couleur
    private int level = 128, tol = 40, size = 30;
    private boolean picked;
    private byte[] hand;                     // 1 effacé, 2 restauré

    ImageEffects(Activity a, DrawingView dv, DrawingLayer layer) { this.a = a; this.dv = dv; this.layer = layer; }

    void ask() {
        if (layer == null || layer.bitmap == null) return;
        new AlertDialog.Builder(a).setTitle("Transformer l'image ?")
                .setMessage("Noir et blanc, suppression de l'arrière-plan")
                .setPositiveButton("Oui", (d, w) -> open()).setNegativeButton("Non", null).show();
    }

    private void open() {
        try {
            full = layer.bitmap.copy(Bitmap.Config.ARGB_8888, true);
            float k = Math.min(1f, 900f / Math.max(full.getWidth(), full.getHeight()));
            small = Bitmap.createScaledBitmap(full, Math.max(1, Math.round(full.getWidth() * k)),
                    Math.max(1, Math.round(full.getHeight() * k)), true);
            mask = Bitmap.createBitmap(small.getWidth(), small.getHeight(), Bitmap.Config.ARGB_8888);
            hand = new byte[small.getWidth() * small.getHeight()];
        } catch (OutOfMemoryError e) { toast("Mémoire insuffisante"); return; }
        root = new FrameLayout(a);
        root.setClickable(true);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(0xFF000000);
        view = new ImageView(a);
        view.setBackgroundColor(0xFF555555);
        view.setOnTouchListener((v, e) -> touch(e));
        col.addView(view, new LinearLayout.LayoutParams(-1, 0, 1f));
        choices(col, new String[]{"Couleur", "Gris", "Noir & blanc"}, 0, i -> { tone = i; refresh(); });
        slider(col, "Seuil / luminosité", 255, level, v -> { level = v; refresh(); });
        choices(col, new String[]{"Fond gardé", "Suppr. auto", "Par couleur"}, 0, i -> {
            bg = i; brush = 0; picked = false; computeMask(); refresh();
            if (i == 2) toast("Touche la couleur à retirer");
        });
        slider(col, "Tolérance", 150, tol, v -> { tol = v; computeMask(); refresh(); });
        choices(col, new String[]{"Pinceau off", "Effacer", "Restaurer"}, 0, i -> brush = i);
        slider(col, "Taille du pinceau", 100, size, v -> size = Math.max(4, v));
        choices(col, new String[]{"✕ Annuler", "✓ Valider"}, -1, i -> { if (i == 1) apply(); close(); });
        root.addView(col);
        a.addContentView(root, new ViewGroup.LayoutParams(-1, -1));
        refresh();
    }

    private interface Pick { void on(int v); }

    private void choices(LinearLayout p, String[] names, int sel, Pick pick) {
        LinearLayout row = new LinearLayout(a);
        final Button[] b = new Button[names.length];
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            b[i] = new Button(a);
            b[i].setText(names[i]);
            b[i].setAllCaps(false);
            b[i].setTextColor(Color.WHITE);
            b[i].setBackgroundColor(i == sel ? 0xFFFF0000 : 0xFF1A1A1A);
            b[i].setOnClickListener(v -> {
                if (sel >= 0) for (int j = 0; j < b.length; j++) b[j].setBackgroundColor(j == n ? 0xFFFF0000 : 0xFF1A1A1A);
                pick.on(n);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(3, 3, 3, 3);
            row.addView(b[i], lp);
        }
        p.addView(row);
    }

    private void slider(LinearLayout p, String name, int max, int init, Pick pick) {
        TextView t = new TextView(a);
        t.setText(name);
        t.setTextColor(Color.WHITE);
        t.setPadding(24, 0, 0, 0);
        SeekBar s = new SeekBar(a);
        s.setMax(max);
        s.setProgress(init);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar x, int v, boolean user) { }
            public void onStartTrackingTouch(SeekBar x) { }
            public void onStopTrackingTouch(SeekBar x) { pick.on(x.getProgress()); }
        });
        p.addView(t);
        p.addView(s);
    }

    private static boolean near(int c, int ref, int t) {
        int r = ((c >> 16) & 255) - ((ref >> 16) & 255), g = ((c >> 8) & 255) - ((ref >> 8) & 255), b = (c & 255) - (ref & 255);
        return r * r + g * g + b * b <= 3 * t * t;
    }

    private void computeMask() {
        int w = small.getWidth(), h = small.getHeight(), n = w * h;
        int[] p = new int[n], m = new int[n];
        small.getPixels(p, 0, w, 0, 0, w, h);
        if (bg == 2 && picked) {
            for (int i = 0; i < n; i++) if (near(p[i], key, tol)) m[i] = 0xFF000000;
        } else if (bg == 1) {
            // Départ : pixels du contour de l'image ; fond = couleur la plus fréquente du contour
            int[] queue = new int[n], count = new int[4096], sample = new int[4096];
            boolean[] edge = new boolean[n], seen = new boolean[n];
            int best = 0;
            for (int i = 0; i < n; i++) {
                if ((p[i] >>> 24) < 128) continue;
                int x = i % w, y = i / w;
                edge[i] = x == 0 || y == 0 || x == w - 1 || y == h - 1 || (p[i - 1] >>> 24) < 128
                        || (p[i + 1] >>> 24) < 128 || (p[i - w] >>> 24) < 128 || (p[i + w] >>> 24) < 128;
                if (!edge[i]) continue;
                int q = ((p[i] >> 12) & 0xF00) | ((p[i] >> 8) & 0xF0) | ((p[i] >> 4) & 0xF);
                sample[q] = p[i];
                if (++count[q] > count[best]) best = q;
            }
            int ref = sample[best], head = 0, tail = 0;
            for (int i = 0; i < n; i++) if (edge[i] && near(p[i], ref, tol)) { seen[i] = true; queue[tail++] = i; }
            while (head < tail) {
                int i = queue[head++], x = i % w;
                m[i] = 0xFF000000;
                int[] next = {x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, i - w, i + w};
                for (int j : next) {
                    if (j >= 0 && j < n && !seen[j] && (p[j] >>> 24) >= 128 && near(p[j], ref, tol)) {
                        seen[j] = true;
                        queue[tail++] = j;
                    }
                }
            }
        }
        for (int i = 0; i < n; i++) if (hand[i] != 0) m[i] = hand[i] == 1 ? 0xFF000000 : 0;
        mask.setPixels(m, 0, w, 0, 0, w, h);
    }

    private Bitmap render(Bitmap in) {
        Bitmap out = in.copy(Bitmap.Config.ARGB_8888, true);
        int w = out.getWidth(), h = out.getHeight();
        if (tone != 0) {
            int[] row = new int[w];
            for (int y = 0; y < h; y++) {
                out.getPixels(row, 0, w, 0, y, w, 1);
                for (int x = 0; x < w; x++) {
                    int c = row[x];
                    int l = (((c >> 16) & 255) * 299 + ((c >> 8) & 255) * 587 + (c & 255) * 114) / 1000;
                    l = tone == 2 ? (l >= level ? 255 : 0) : Math.max(0, Math.min(255, l + level - 128));
                    row[x] = (c & 0xFF000000) | (l * 0x010101);
                }
                out.setPixels(row, 0, w, 0, y, w, 1);
            }
        }
        Paint erase = new Paint(Paint.FILTER_BITMAP_FLAG);
        erase.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        new Canvas(out).drawBitmap(mask, null, new Rect(0, 0, w, h), erase);
        return out;
    }

    private void refresh() {
        Bitmap old = shown;
        shown = render(small);
        view.setImageBitmap(shown);
        if (old != null) old.recycle();
    }

    private boolean touch(MotionEvent e) {
        Matrix inv = new Matrix();
        view.getImageMatrix().invert(inv);
        float[] q = {e.getX(), e.getY()};
        inv.mapPoints(q);
        int w = small.getWidth(), h = small.getHeight(), x = (int) q[0], y = (int) q[1];
        if (brush == 0) {
            if (bg == 2 && e.getAction() == MotionEvent.ACTION_DOWN && x >= 0 && y >= 0 && x < w && y < h) {
                key = small.getPixel(x, y);
                picked = true;
                computeMask();
                refresh();
            }
            return true;
        }
        int r = Math.max(2, size * w / 1000);
        for (int j = Math.max(0, y - r); j <= Math.min(h - 1, y + r); j++) {
            for (int i = Math.max(0, x - r); i <= Math.min(w - 1, x + r); i++) {
                if ((i - x) * (i - x) + (j - y) * (j - y) <= r * r) {
                    hand[j * w + i] = (byte) brush;
                    mask.setPixel(i, j, brush == 1 ? 0xFF000000 : 0);
                }
            }
        }
        refresh();
        return true;
    }

    private void apply() {
        try {
            if (!dv.replaceLayerContent(layer, render(full))) toast("Impossible d'appliquer");
        } catch (OutOfMemoryError e) { toast("Mémoire insuffisante"); }
    }

    private void close() { ((ViewGroup) root.getParent()).removeView(root); }

    private void toast(String s) { Toast.makeText(a, s, Toast.LENGTH_SHORT).show(); }
}
