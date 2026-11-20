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

    private static SunTool current;

    private final Activity a;
    private final DrawingView dv;
    private final float d;
    private float sunX;
    private float sunY;
    private boolean multi;
    private boolean dragSun;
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
        cancel.setOnClickListener(v -> finish());
        bar.addView(apply);
        bar.addView(cancel);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = (int) (40 * d);
        host.addView(bar, lp);
        Toast.makeText(a, "Glisse le soleil, puis Appliquer. Deux doigts : la page.",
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

    private void apply() {
        int pw = dv.importPageW();
        int ph = dv.importPageH();
        float vx = pw / 2f - sunX;
        float vy = ph / 2f - sunY;
        float dist = (float) Math.hypot(vx, vy);
        if (dist < 1f) {
            Toast.makeText(a, "Éloigne le soleil du centre de la page.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        float k = Math.max(0.3f, Math.min(2f, dist / (0.5f * Math.min(pw, ph))));
        float len = 0.05f * Math.max(pw, ph) * k;
        float dx = vx / dist * len;
        float dy = vy / dist * len;
        Bitmap sil = null;
        Bitmap tmp = null;
        Bitmap out = null;
        boolean ok = false;
        try {
            sil = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
            Canvas sc = new Canvas(sil);
            Paint lp = new Paint(Paint.FILTER_BITMAP_FLAG);
            for (DrawingLayer l : dv.getLayers()) {
                if (!l.visible || !l.isValid()
                        || (l.name != null && l.name.startsWith("Ombre"))) {
                    continue;
                }
                lp.setAlpha(l.opacity);
                sc.drawBitmap(l.bitmap, 0f, 0f, lp);
            }
            tmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
            Canvas tc = new Canvas(tmp);
            Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG);
            bp.setColorFilter(new PorterDuffColorFilter(0xFF000000, PorterDuff.Mode.SRC_IN));
            int steps = 48;
            for (int i = 1; i <= steps; i++) {
                tc.drawBitmap(sil, dx * i / steps, dy * i / steps, bp);
            }
            Paint ep = new Paint();
            ep.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            tc.drawBitmap(sil, 0f, 0f, ep);
            out = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
            Paint op = new Paint(Paint.FILTER_BITMAP_FLAG);
            op.setAlpha(110);
            new Canvas(out).drawBitmap(tmp, 0f, 0f, op);
            ok = dv.addImageLayer("Ombre soleil", out);
        } catch (Throwable t) {
            ok = false;
        } finally {
            if (sil != null) {
                sil.recycle();
            }
            if (tmp != null) {
                tmp.recycle();
            }
            if (!ok && out != null && !out.isRecycled()) {
                out.recycle();
            }
        }
        Toast.makeText(a, ok ? "Calque « Ombre soleil » ajouté."
                : "Impossible de créer l'ombre (mémoire ?).", Toast.LENGTH_LONG).show();
        if (ok) {
            finish();
        }
    }

    private class SunView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        SunView(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            Matrix m = dv.importViewMatrix();
            float[] q = {sunX, sunY};
            m.mapPoints(q);
            float r = 18f * d;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(3f * d);
            p.setColor(0xFFFFB300);
            for (int i = 0; i < 8; i++) {
                double an = i * Math.PI / 4;
                float cs = (float) Math.cos(an);
                float sn = (float) Math.sin(an);
                c.drawLine(q[0] + cs * r * 1.35f, q[1] + sn * r * 1.35f,
                        q[0] + cs * r * 1.9f, q[1] + sn * r * 1.9f, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFD54F);
            c.drawCircle(q[0], q[1], r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f * d);
            p.setColor(0xFF000000);
            c.drawCircle(q[0], q[1], r, p);
            postInvalidateOnAnimation();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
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
                dragSun = Math.hypot(e.getX() - q[0], e.getY() - q[1]) < 48f * d;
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
