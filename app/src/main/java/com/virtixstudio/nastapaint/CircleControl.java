package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/** Cercle : centre = couleur, moitié haute = taille, moitié basse = opacité. */
final class CircleControl extends View {

    private final Activity act;
    private final DrawingView dv;
    private final Runnable changed;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int zone;
    private float startY;
    private float startVal;
    private boolean moved;

    private android.widget.TextView big;

    private void showBig(String s) {
        if (big == null) {
            if (!(getParent() instanceof ViewGroup)) {
                return;
            }
            big = new android.widget.TextView(act);
            big.setTextColor(Color.WHITE);
            big.setTextSize(72f);
            big.setTypeface(Typeface.DEFAULT_BOLD);
            big.setGravity(Gravity.CENTER);
            big.setShadowLayer(10f * d, 0f, 0f, Color.BLACK);
            big.setClickable(false);
            big.setFocusable(false);
            ((ViewGroup) getParent()).addView(big, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END) {{ setMargins(0, 0, (int) (8 * d), (int) (170 * d)); }});
        }
        big.setText(s);
        big.setVisibility(View.VISIBLE);
    }

    private void hideBig() {
        if (big != null) {
            big.setVisibility(View.GONE);
        }
    }

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            invalidate();
            postDelayed(this, 300);
        }
    };

    private CircleControl(Activity a, DrawingView v, Runnable r) {
        super(a);
        act = a;
        dv = v;
        changed = r;
        d = a.getResources().getDisplayMetrics().density;
        setAlpha(0.65f);
    }

    static void attach(Activity a, DrawingView dv, Runnable changed) {
        if (!(dv.getParent() instanceof FrameLayout)) {
            return;
        }
        float d = a.getResources().getDisplayMetrics().density;
        int s = (int) (120 * d);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(s, s,
                Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, (int) (8 * d), (int) (8 * d));
        final CircleControl cc = new CircleControl(a, dv, changed);
        ViewGroup par = (ViewGroup) dv.getParent();
        par.addView(cc, lp);
        final android.widget.TextView h = new android.widget.TextView(a);
        h.setText("×");
        h.setTextColor(Color.WHITE);
        h.setTextSize(16f);
        h.setGravity(Gravity.CENTER);
        h.setAlpha(0.65f);
        android.graphics.drawable.GradientDrawable hg = new android.graphics.drawable.GradientDrawable();
        hg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        hg.setColor(0xF2000000);
        hg.setStroke((int) (2 * d), Color.WHITE);
        h.setBackground(hg);
        final FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                (int) (30 * d), (int) (30 * d), Gravity.BOTTOM | Gravity.END);
        hp.setMargins(0, 0, (int) (8 * d), (int) (132 * d));
        final float dd = d;
        h.setOnClickListener(x -> {
            boolean show = cc.getVisibility() != View.VISIBLE;
            cc.setVisibility(show ? View.VISIBLE : View.GONE);
            h.setText(show ? "×" : "+");
            hp.bottomMargin = (int) ((show ? 132 : 8) * dd);
            h.setLayoutParams(hp);
        });
        par.addView(h, hp);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(ticker);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(ticker);
        if (big != null && big.getParent() instanceof ViewGroup) {
            ((ViewGroup) big.getParent()).removeView(big);
        }
        big = null;
        super.onDetachedFromWindow();
    }

    private int sizeNow() {
        return Math.max(1, Math.round(dv.getToolSize()));
    }

    private int pctNow() {
        return Math.max(1, Math.round(dv.getToolOpacity() * 100f / 255f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f - 3f * d;

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xF2000000);
        c.drawCircle(cx, cy, r, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * d);
        p.setColor(Color.WHITE);
        c.drawCircle(cx, cy, r, p);
        p.setStrokeWidth(1.5f * d);
        c.drawLine(cx - r + 2 * d, cy, cx + r - 2 * d, cy, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(dv.getToolColor() | 0xFF000000);
        c.drawCircle(cx, cy, r * 0.3f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f * d);
        p.setColor(Color.WHITE);
        c.drawCircle(cx, cy, r * 0.3f, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(11f * d);
        c.drawText("Taille " + sizeNow(), cx, cy - r * 0.55f, p);
        c.drawText("Opacité " + pctNow() + "%", cx, cy + r * 0.7f, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float dx = e.getX() - cx;
                float dy = e.getY() - cy;
                float dist = (float) Math.hypot(dx, dy);
                if (dist > r) {
                    return false;
                }
                zone = dist < r * 0.35f ? 0 : (dy < 0 ? 1 : 2);
                startY = e.getY();
                startVal = zone == 1 ? sizeNow() : pctNow();
                moved = false;
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (zone == 0) {
                    return true;
                }
                float dy = startY - e.getY();
                if (Math.abs(dy) > 8 * d) {
                    moved = true;
                }
                if (!moved) {
                    return true;
                }
                if (zone == 1) {
                    int v = Math.round(startVal + dy / (2f * r) * 79f);
                    v = Math.max(1, Math.min(80, v));
                    dv.setSize(v);
                    showBig(String.valueOf(v));
                } else {
                    int pct = Math.round(startVal + dy / (2f * r) * 99f);
                    pct = Math.max(1, Math.min(100, pct));
                    dv.setToolOpacity(Math.round(pct * 255f / 100f));
                    showBig(pct + " %");
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
                hideBig();
                if (zone == 0 && !moved) {
                    ColorPickerDialog.show(act, dv.getToolColor(), col -> {
                        dv.setColor(col);
                        invalidate();
                        if (changed != null) {
                            changed.run();
                        }
                    });
                } else if (moved && changed != null) {
                    changed.run();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                hideBig();
                return true;
            default:
                return true;
        }
    }
}
