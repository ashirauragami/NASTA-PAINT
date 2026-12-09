package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

/** Soleil déplaçable : « Appliquer » crée un calque d'ombres. */
final class SunTool {

    private static final int SHADOW = 0xFF1C2452;
    private static final int CORE = 0xFF2B2A5C;
    private static final int RIM = 0xFFFFE2A0;
    private static final float SUN_FRAC = 0.035f;
    private static final float WORK = 1024f;

    private static SunTool current;

    private final Activity a;
    private final DrawingView dv;
    private final float d;
    private float sunX;
    private float sunY;
    private boolean multi;
    private boolean dragSun;
    private boolean busy;
    private SunView view;
    private LinearLayout bar;

    static void start(Activity a, DrawingView dv) {
        if (current != null) {
            current.finish();
        }
        if (!(dv.getParent() instanceof FrameLayout) || dv.importPageW() <= 0
                || dv.importPageH() <= 0) {
            Toast.makeText(a, "Soleil indisponible ici", Toast.LENGTH_SHORT).show();
            return;
        }
        ExtraTools.disarmTrame(dv);
        current = new SunTool(a, dv);
        current.begin();
    }

    private SunTool(Activity a, DrawingView dv) {
        this.a = a;
        this.dv = dv;
        this.d = a.getResources().getDisplayMetrics().density;
    }

    private void begin() {
        sunX = dv.importPageW() * 0.8f;
        sunY = dv.importPageH() * 0.15f;
        FrameLayout host = (FrameLayout) dv.getParent();
        view = new SunView(a);
        host.addView(view, host.indexOfChild(dv) + 1,
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        Button apply = new Button(a);
        apply.setText("✓ Appliquer");
        apply.setOnClickListener(v -> apply());
        Button cancel = new Button(a);
        cancel.setText("✕");
        cancel.setOnClickListener(v -> {
            if (!busy) {
                finish();
            }
        });
        bar.addView(apply);
        bar.addView(cancel);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = (int) (40 * d);
        host.addView(bar, lp);
        Toast.makeText(a, "Glisse le soleil : le trait pointillé montre où tombent les ombres. Deux doigts : la page.",
                Toast.LENGTH_LONG).show();
    }

    private void finish() {
        if (view != null && view.getParent() instanceof ViewGroup) {
            ((ViewGroup) view.getParent()).removeView(view);
        }
        if (bar != null && bar.getParent() instanceof ViewGroup) {
            ((ViewGroup) bar.getParent()).removeView(bar);
        }
        view = null;
        bar = null;
        if (current == this) {
            current = null;
        }
    }

    // ------------------------------------------------------------------
    // Application : 3 couches d'ombrage + le soleil
    // ------------------------------------------------------------------

    private void apply() {
        if (busy) {
            return;
        }
        final int pw = dv.importPageW();
        final int ph = dv.importPageH();
        float vx = pw / 2f - sunX;
        float vy = ph / 2f - sunY;
        float dist = (float) Math.hypot(vx, vy);
        if (dist < 1f) {
            Toast.makeText(a, "Éloigne le soleil du centre de la page.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        float k = Math.max(0.3f, Math.min(2f, dist / (0.5f * Math.min(pw, ph))));
        float len = 0.06f * Math.max(pw, ph) * k;
        final float sc = Math.min(1f, WORK / Math.max(pw, ph));
        final int w = Math.max(1, Math.round(pw * sc));
        final int h = Math.max(1, Math.round(ph * sc));
        final Bitmap sil;
        try {
            sil = silhouette(w, h, sc);
        } catch (Throwable t) {
            Toast.makeText(a, "Mémoire insuffisante.", Toast.LENGTH_LONG).show();
            return;
        }
        final float ux = vx / dist;
        final float uy = vy / dist;
        final float lenW = len * sc;
        final float sx = sunX * sc;
        final float sy = sunY * sc;
        busy = true;
        Toast.makeText(a, "Calcul de la lumière…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Bitmap[] res = null;
            try {
                res = shade(sil, ux, uy, lenW, sx, sy);
            } catch (Throwable t) {
                res = null;
            } finally {
                sil.recycle();
            }
            final Bitmap[] fin = res;
            a.runOnUiThread(() -> done(fin, pw, ph));
        }).start();
    }

    private void done(Bitmap[] fin, int pw, int ph) {
        busy = false;
        if (fin == null) {
            Toast.makeText(a, "Impossible de créer les ombres (mémoire ?).",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = {"Ombre soleil 2 - portée", "Ombre soleil 1 - propre",
                "Ombre soleil 3 - lumière", "Soleil"};
        int[] alpha = {165, 125, 190, 255};
        boolean ok = true;
        for (int i = 0; i < 4 && ok; i++) {
            Bitmap o = null;
            try {
                o = up(fin[i], pw, ph, alpha[i]);
                ok = dv.addImageLayer(names[i], o);
            } catch (Throwable t) {
                ok = false;
            }
            if (!ok && o != null && !o.isRecycled()) {
                o.recycle();
            }
        }
        for (Bitmap b : fin) {
            if (b != null && !b.isRecycled()) {
                b.recycle();
            }
        }
        Toast.makeText(a, ok ? "3 calques d'ombre + soleil ajoutés."
                : "Impossible de tout créer (mémoire ?).", Toast.LENGTH_LONG).show();
        if (ok) {
            finish();
        }
    }

    private static Bitmap up(Bitmap small, int pw, int ph, int alpha) {
        Bitmap o = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setAlpha(alpha);
        new Canvas(o).drawBitmap(small, null, new android.graphics.Rect(0, 0, pw, ph), p);
        return o;
    }

    // ------------------------------------------------------------------
    // Silhouette du dessin (basse résolution = rapide)
    // ------------------------------------------------------------------

    private boolean isBackground(Bitmap b) {
        int x = b.getWidth() - 1;
        int y = b.getHeight() - 1;
        return (b.getPixel(0, 0) >>> 24) == 255 && (b.getPixel(x, 0) >>> 24) == 255
                && (b.getPixel(0, y) >>> 24) == 255 && (b.getPixel(x, y) >>> 24) == 255;
    }

    private Bitmap silhouette(int w, int h, float s) {
        Bitmap sil = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas sc = new Canvas(sil);
        sc.scale(s, s);
        Paint lp = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (DrawingLayer l : dv.getLayers()) {
            if (!l.visible || !l.isValid() || isBackground(l.bitmap)
                    || (l.name != null && (l.name.startsWith("Ombre")
                    || l.name.startsWith("Soleil")))) {
                continue;
            }
            lp.setAlpha(l.opacity);
            sc.drawBitmap(l.bitmap, 0f, 0f, lp);
        }
        return sil;
    }

    // ------------------------------------------------------------------
    // Calcul des couches
    // ------------------------------------------------------------------

    private static Bitmap[] shade(Bitmap sil, float ux, float uy, float len,
                                  float sx, float sy) {
        int w = sil.getWidth();
        int h = sil.getHeight();
        float big = Math.max(w, h);
        Bitmap[] out = new Bitmap[4];
        try {
            out[0] = castShadow(sil, ux, uy, len);
            out[1] = band(sil, CORE, -ux * 0.04f * big, -uy * 0.04f * big, 2);
            float sd2 = Math.max(3f, 0.012f * big);
            out[2] = band(sil, RIM, ux * sd2, uy * sd2, 1);
            out[3] = sunGlow(w, h, sx, sy, SUN_FRAC * big);
            return out;
        } catch (Throwable t) {
            for (Bitmap b : out) {
                if (b != null) {
                    b.recycle();
                }
            }
            return null;
        }
    }

    /** Ombre portée : nette près de l'objet, floue et plus claire au loin. */
    private static Bitmap castShadow(Bitmap sil, float ux, float uy, float len) {
        int w = sil.getWidth();
        int h = sil.getHeight();
        Bitmap[] lv = new Bitmap[5];
        lv[0] = sil;
        Bitmap cast = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
            for (int i = 1; i < 5; i++) {
                lv[i] = soft(sil, i);
            }
            Canvas c = new Canvas(cast);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            p.setColorFilter(new PorterDuffColorFilter(SHADOW, PorterDuff.Mode.SRC_IN));
            int n = (int) Math.max(8f, Math.min(56f, len));
            for (int i = n; i >= 1; i--) {
                float t = i / (float) n;
                int lvl = Math.min(4, (int) (t * 5f));
                p.setAlpha((int) (255f * (1f - 0.45f * t)));
                c.drawBitmap(lv[lvl], ux * len * t, uy * len * t, p);
            }
            Paint o = new Paint(Paint.FILTER_BITMAP_FLAG);
            o.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            c.drawBitmap(sil, 0f, 0f, o);
        } finally {
            for (int i = 1; i < 5; i++) {
                if (lv[i] != null) {
                    lv[i].recycle();
                }
            }
        }
        return cast;
    }

    /** Bande d'ombre propre ou de lumière rasante, adoucie, limitée au dessin. */
    private static Bitmap band(Bitmap sil, int color, float dx, float dy, int hv) {
        int w = sil.getWidth();
        int h = sil.getHeight();
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint tint = new Paint(Paint.FILTER_BITMAP_FLAG);
        tint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        c.drawBitmap(sil, 0f, 0f, tint);
        Paint out = new Paint(Paint.FILTER_BITMAP_FLAG);
        out.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        c.drawBitmap(sil, dx, dy, out);
        Bitmap sb = soft(b, hv);
        b.recycle();
        Paint in = new Paint();
        in.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        new Canvas(sb).drawBitmap(sil, 0f, 0f, in);
        return sb;
    }

    /** Flou rapide : on réduit par moitiés puis on réagrandit. */
    private static Bitmap soft(Bitmap src, int halvings) {
        int[] ws = new int[halvings + 1];
        int[] hs = new int[halvings + 1];
        ws[0] = src.getWidth();
        hs[0] = src.getHeight();
        Bitmap cur = src;
        for (int i = 1; i <= halvings; i++) {
            ws[i] = Math.max(1, ws[i - 1] / 2);
            hs[i] = Math.max(1, hs[i - 1] / 2);
            cur = resize(cur, src, ws[i], hs[i]);
        }
        for (int i = halvings - 1; i >= 0; i--) {
            cur = resize(cur, src, ws[i], hs[i]);
        }
        if (cur == src || !cur.isMutable()) {
            Bitmap m = cur.copy(Bitmap.Config.ARGB_8888, true);
            if (cur != src) {
                cur.recycle();
            }
            cur = m;
        }
        return cur;
    }

    private static Bitmap resize(Bitmap cur, Bitmap src, int w, int h) {
        Bitmap n = Bitmap.createScaledBitmap(cur, w, h, true);
        if (n != cur && cur != src) {
            cur.recycle();
        }
        return n;
    }

    /** Soleil : couronne lumineuse, rayons doux, disque dégradé. */
    private static Bitmap sunGlow(int w, int h, float sx, float sy, float r) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new android.graphics.RadialGradient(sx, sy, r * 9f,
                new int[]{0xCCFFF3CF, 0x66FFD27A, 0x22FFA94D, 0x00FFA94D},
                new float[]{0f, 0.12f, 0.45f, 1f}, android.graphics.Shader.TileMode.CLAMP));
        c.drawCircle(sx, sy, r * 9f, p);
        p.setShader(new android.graphics.RadialGradient(sx, sy, r * 7f,
                new int[]{0x88FFF6DA, 0x00FFF6DA}, null,
                android.graphics.Shader.TileMode.CLAMP));
        android.graphics.Path path = new android.graphics.Path();
        for (int i = 0; i < 14; i++) {
            double an = i * Math.PI * 2 / 14 + 0.2;
            float lr = r * (4f + 3f * ((i * 5) % 7) / 6f);
            double wd = 0.035;
            path.reset();
            path.moveTo(sx, sy);
            path.lineTo(sx + (float) Math.cos(an - wd) * lr, sy + (float) Math.sin(an - wd) * lr);
            path.lineTo(sx + (float) Math.cos(an + wd) * lr, sy + (float) Math.sin(an + wd) * lr);
            path.close();
            c.drawPath(path, p);
        }
        p.setShader(new android.graphics.RadialGradient(sx, sy, r,
                new int[]{0xFFFFFFFF, 0xFFFFF7D6, 0xFFFFDE85, 0xFFFFB347},
                new float[]{0f, 0.5f, 0.88f, 1f}, android.graphics.Shader.TileMode.CLAMP));
        c.drawCircle(sx, sy, r, p);
        return b;
    }

    // ------------------------------------------------------------------
    // Aperçu et déplacement
    // ------------------------------------------------------------------

    private class SunView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private android.graphics.RadialGradient corona;
        private android.graphics.RadialGradient disk;
        private float shaderR = -1f;

        SunView(Context c) {
            super(c);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(1.5f * d);
            line.setColor(0x88000000);
            line.setPathEffect(new android.graphics.DashPathEffect(
                    new float[]{8f * d, 6f * d}, 0f));
        }

        private float screenR() {
            Matrix m = dv.importViewMatrix();
            float pageR = SUN_FRAC * Math.max(dv.importPageW(), dv.importPageH());
            return Math.max(10f * d, pageR * m.mapRadius(1f));
        }

        @Override
        protected void onDraw(Canvas c) {
            Matrix m = dv.importViewMatrix();
            float[] q = {sunX, sunY};
            m.mapPoints(q);
            float[] ctr = {dv.importPageW() / 2f, dv.importPageH() / 2f};
            m.mapPoints(ctr);
            c.drawLine(q[0], q[1], ctr[0], ctr[1], line);
            float r = screenR();
            if (r != shaderR) {
                shaderR = r;
                corona = new android.graphics.RadialGradient(0f, 0f, r * 9f,
                        new int[]{0xCCFFF3CF, 0x66FFD27A, 0x22FFA94D, 0x00FFA94D},
                        new float[]{0f, 0.12f, 0.45f, 1f},
                        android.graphics.Shader.TileMode.CLAMP);
                disk = new android.graphics.RadialGradient(0f, 0f, r,
                        new int[]{0xFFFFFFFF, 0xFFFFF7D6, 0xFFFFDE85, 0xFFFFB347},
                        new float[]{0f, 0.5f, 0.88f, 1f},
                        android.graphics.Shader.TileMode.CLAMP);
            }
            c.save();
            c.translate(q[0], q[1]);
            p.setShader(corona);
            c.drawCircle(0f, 0f, r * 9f, p);
            p.setShader(disk);
            c.drawCircle(0f, 0f, r, p);
            c.restore();
            postInvalidateOnAnimation();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (busy) {
                return true;
            }
            int act = e.getActionMasked();
            if (e.getPointerCount() > 1 || act == MotionEvent.ACTION_POINTER_DOWN
                    || act == MotionEvent.ACTION_POINTER_UP) {
                multi = true;
            }
            if (multi) {
                dragSun = false;
                dv.onTouchEvent(e);
                if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                    multi = false;
                }
                return true;
            }
            Matrix m = dv.importViewMatrix();
            if (act == MotionEvent.ACTION_DOWN) {
                float[] q = {sunX, sunY};
                m.mapPoints(q);
                float hit = Math.max(48f * d, screenR() * 1.5f);
                dragSun = Math.hypot(e.getX() - q[0], e.getY() - q[1]) < hit;
            } else if (act == MotionEvent.ACTION_MOVE && dragSun) {
                Matrix inv = new Matrix();
                if (m.invert(inv)) {
                    float[] q = {e.getX(), e.getY()};
                    inv.mapPoints(q);
                    sunX = q[0];
                    sunY = q[1];
                }
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                dragSun = false;
            }
            return true;
        }
    }
}
