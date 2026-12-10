package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.util.ArrayList;

/** Constellation : des etoiles posees au doigt, reliees, puis tracees avec le pinceau actuel. */
final class ConstellationView extends View {

    private final ArrayList<float[]> stars = new ArrayList<>(); // x, y, rayon
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float dp;
    private float[] picked;
    private boolean curve = true;

    private ConstellationView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    static void attach(Activity a, DrawingView dv) {
        FrameLayout host = (FrameLayout) dv.getParent();
        LinearLayout strip = a.findViewById(R.id.topStrip);
        float d = a.getResources().getDisplayMetrics().density;

        ConstellationView view = new ConstellationView(a);
        view.setVisibility(GONE);
        host.addView(view, host.indexOfChild(dv) + 1, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = new LinearLayout(a);
        bar.setBackgroundColor(0xE60B0B0C);
        bar.setVisibility(GONE);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        bl.topMargin = Math.round(48 * d);
        host.addView(bar, bl);

        ImageButton toggle = new ImageButton(a);
        toggle.setImageResource(android.R.drawable.btn_star_big_off);
        toggle.setBackgroundResource(R.drawable.bg_btn_round);
        toggle.setContentDescription("Constellation");
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(Math.round(36 * d), Math.round(36 * d));
        tl.leftMargin = Math.round(6 * d);
        strip.addView(toggle, tl);

        Runnable flip = () -> {
            boolean show = view.getVisibility() != VISIBLE;
            view.setVisibility(show ? VISIBLE : GONE);
            bar.setVisibility(show ? VISIBLE : GONE);
            toggle.setImageResource(show ? android.R.drawable.btn_star_big_on
                    : android.R.drawable.btn_star_big_off);
        };
        toggle.setOnClickListener(v -> flip.run());

        button(a, bar, "\u2212", v -> view.resize(0.85f));
        button(a, bar, "+", v -> view.resize(1.18f));
        button(a, bar, "Suppr", v -> view.remove());
        button(a, bar, "Courbe", v -> {
            view.curve = !view.curve;
            ((Button) v).setText(view.curve ? "Courbe" : "Droite");
            view.invalidate();
        });
        button(a, bar, "Valider", v -> {
            if (view.stars.size() < 2) {
                Toast.makeText(a, "Pose au moins 2 \u00e9toiles", Toast.LENGTH_SHORT).show();
            } else if (!dv.strokeFromPoints(view.line())) {
                Toast.makeText(a, "Calque verrouill\u00e9 ou masqu\u00e9", Toast.LENGTH_SHORT).show();
            } else {
                view.stars.clear();
                view.picked = null;
                flip.run();
            }
        });
    }

    private static void button(Activity a, LinearLayout bar, String text, View.OnClickListener l) {
        Button b = new Button(a);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFFF5F5F5);
        b.setBackgroundColor(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(l);
        bar.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    /** Etoile choisie : sa taille. Aucune : toute la figure. */
    private void resize(float f) {
        if (picked != null) {
            picked[2] = Math.max(5 * dp, Math.min(40 * dp, picked[2] * f));
        } else if (!stars.isEmpty()) {
            float cx = 0, cy = 0;
            for (float[] s : stars) {
                cx += s[0] / stars.size();
                cy += s[1] / stars.size();
            }
            for (float[] s : stars) {
                s[0] = cx + (s[0] - cx) * f;
                s[1] = cy + (s[1] - cy) * f;
            }
        }
        invalidate();
    }

    private void remove() {
        if (picked != null) {
            stars.remove(picked);
        } else if (!stars.isEmpty()) {
            stars.remove(stars.size() - 1);
        }
        picked = null;
        invalidate();
    }

    /** Points du trait, tous les quelques pixels (Catmull-Rom si courbe). */
    private float[] line() {
        ArrayList<Float> out = new ArrayList<>();
        int n = stars.size();
        for (int i = 0; i + 1 < n; i++) {
            float[] a = stars.get(Math.max(0, i - 1));
            float[] b = stars.get(i);
            float[] c = stars.get(i + 1);
            float[] d = stars.get(Math.min(n - 1, i + 2));
            int steps = Math.max(1, (int) (Math.hypot(c[0] - b[0], c[1] - b[1]) / 6));
            for (int s = 0; s <= steps; s++) {
                float t = s / (float) steps;
                for (int k = 0; k < 2; k++) {
                    float v = curve
                            ? 0.5f * (2 * b[k] + (c[k] - a[k]) * t
                            + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t
                            + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t)
                            : b[k] + (c[k] - b[k]) * t;
                    out.add(v);
                }
            }
        }
        float[] r = new float[out.size()];
        for (int i = 0; i < r.length; i++) {
            r[i] = out.get(i);
        }
        return r;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            picked = null;
            for (float[] s : stars) {
                if (Math.hypot(x - s[0], y - s[1]) < Math.max(22 * dp, s[2])) {
                    picked = s;
                }
            }
            if (picked == null) {
                picked = new float[] {x, y, 10 * dp};
                stars.add(picked);
            }
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && picked != null) {
            picked[0] = x;
            picked[1] = y;
        }
        invalidate();
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        float[] p = stars.size() > 1 ? line() : null;
        if (p != null) {
            path.rewind();
            path.moveTo(p[0], p[1]);
            for (int i = 2; i + 1 < p.length; i += 2) {
                path.lineTo(p[i], p[i + 1]);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * dp);
            paint.setColor(0xFF4C8DF6);
            c.drawPath(path, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        for (float[] s : stars) {
            path.rewind();
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * i / 5 - Math.PI / 2;
                float r = i % 2 == 0 ? s[2] : s[2] * 0.45f;
                float px = s[0] + r * (float) Math.cos(a);
                float py = s[1] + r * (float) Math.sin(a);
                if (i == 0) {
                    path.moveTo(px, py);
                } else {
                    path.lineTo(px, py);
                }
            }
            path.close();
            paint.setColor(s == picked ? 0xFFFF7A45 : 0xFFFFC83D);
            c.drawPath(path, paint);
        }
    }
}
