package com.virtixstudio.nastapaint;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Vues dessinées de l'accueil : icônes vectorielles et logo en cases de manga. */
final class HomeViews {

    static final int INK = 0xFF000000;
    static final int LINE = 0xFF000000;

    private HomeViews() {
    }

    /** Icône dessinée sur une grille 24 x 24. */
    static final class Icon extends View {
        static final int BRUSH = 0, GLOBE = 1, GEAR = 2, FB = 3, IG = 4, X = 5, REDDIT = 6, YT = 7, PLUS = 8, PLAY = 9, DOTS = 10, PENCIL = 11, BOOK = 12;

        private final int type;
        int color = INK;
        Icon tint(int c) {
            color = c;
            return this;
        }
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();

        Icon(Context c, int type) {
            super(c);
            this.type = type;
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = Math.min(getWidth(), getHeight()) / 24f;
            if (u <= 0f) {
                return;
            }
            c.save();
            c.translate(getWidth() / 2f - 12f * u, getHeight() / 2f - 12f * u);
            c.scale(u, u);
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f);
            switch (type) {
                case BRUSH:
                    p.setStrokeWidth(2.2f);
                    c.drawLine(20f, 4f, 11.5f, 12.5f, p);
                    p.setStrokeWidth(1.6f);
                    path.reset();
                    path.moveTo(10f, 12f);
                    path.cubicTo(6.5f, 12f, 6f, 15f, 5.5f, 17f);
                    path.cubicTo(5f, 19f, 4f, 20f, 3f, 20.5f);
                    path.cubicTo(7f, 21f, 11.5f, 19.5f, 12f, 15f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                case GLOBE:
                    c.drawCircle(12f, 12f, 9f, p);
                    r.set(7.5f, 3f, 16.5f, 21f);
                    c.drawOval(r, p);
                    c.drawLine(3f, 12f, 21f, 12f, p);
                    c.drawLine(12f, 3f, 12f, 21f, p);
                    c.drawLine(4.3f, 7.5f, 19.7f, 7.5f, p);
                    c.drawLine(4.3f, 16.5f, 19.7f, 16.5f, p);
                    break;
                case PLUS:
                    c.drawLine(12f, 5f, 12f, 19f, p);
                    c.drawLine(5f, 12f, 19f, 12f, p);
                    break;
                case PLAY:
                    path.reset();
                    path.moveTo(8f, 5f);
                    path.lineTo(19f, 12f);
                    path.lineTo(8f, 19f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                case BOOK:
                    path.reset();
                    path.moveTo(12f, 6f);
                    path.lineTo(12f, 19f);
                    path.moveTo(12f, 6f);
                    path.cubicTo(9f, 4f, 6f, 4f, 3f, 5f);
                    path.lineTo(3f, 18f);
                    path.cubicTo(6f, 17f, 9f, 17f, 12f, 19f);
                    path.cubicTo(15f, 17f, 18f, 17f, 21f, 18f);
                    path.lineTo(21f, 5f);
                    path.cubicTo(18f, 4f, 15f, 4f, 12f, 6f);
                    c.drawPath(path, p);
                    break;
                case PENCIL:
                    path.reset();
                    path.moveTo(4f, 20f);
                    path.lineTo(5f, 15f);
                    path.lineTo(16f, 4f);
                    path.lineTo(20f, 8f);
                    path.lineTo(9f, 19f);
                    path.close();
                    c.drawPath(path, p);
                    c.drawLine(13f, 7f, 17f, 11f, p);
                    break;
                case DOTS:
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(12f, 5f, 1.9f, p);
                    c.drawCircle(12f, 12f, 1.9f, p);
                    c.drawCircle(12f, 19f, 1.9f, p);
                    break;
                case GEAR:
                    c.drawCircle(12f, 12f, 3.2f, p);
                    c.drawCircle(12f, 12f, 7f, p);
                    p.setStrokeWidth(2.6f);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4.0;
                        float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
                        c.drawLine(12f + 7.6f * cs, 12f + 7.6f * sn,
                                12f + 9.6f * cs, 12f + 9.6f * sn, p);
                    }
                    break;
                case FB:
                    p.setStyle(Paint.Style.FILL);
                    p.setTypeface(Typeface.DEFAULT_BOLD);
                    p.setTextSize(19f);
                    p.setTextAlign(Paint.Align.CENTER);
                    c.drawText("f", 12.5f, 19f, p);
                    break;
                case IG:
                    r.set(4f, 4f, 20f, 20f);
                    c.drawRoundRect(r, 5f, 5f, p);
                    c.drawCircle(12f, 12f, 3.8f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(16.6f, 7.4f, 1.1f, p);
                    break;
                case X:
                    p.setStrokeWidth(2.4f);
                    c.drawLine(6f, 5f, 18f, 19f, p);
                    p.setStrokeWidth(1.4f);
                    c.drawLine(18f, 5f, 6f, 19f, p);
                    break;
                case REDDIT:
                    p.setStyle(Paint.Style.FILL);
                    r.set(4.5f, 9f, 19.5f, 19f);
                    c.drawOval(r, p);
                    c.drawCircle(5f, 10.5f, 1.9f, p);
                    c.drawCircle(19f, 10.5f, 1.9f, p);
                    c.drawCircle(16.8f, 4.6f, 1.5f, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.2f);
                    c.drawLine(12f, 9f, 13.2f, 4.6f, p);
                    c.drawLine(13.2f, 4.6f, 16.8f, 4.6f, p);
                    p.setColor(0xFFFFFFFF);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(9.3f, 13.5f, 1.3f, p);
                    c.drawCircle(14.7f, 13.5f, 1.3f, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.1f);
                    r.set(9f, 13.5f, 15f, 17f);
                    c.drawArc(r, 30f, 120f, false, p);
                    break;
                case YT:
                    p.setStyle(Paint.Style.FILL);
                    r.set(3f, 6f, 21f, 18f);
                    c.drawRoundRect(r, 4.5f, 4.5f, p);
                    p.setColor(0xFFFFFFFF);
                    path.reset();
                    path.moveTo(10f, 9f);
                    path.lineTo(10f, 15f);
                    path.lineTo(15.5f, 12f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                default:
                    break;
            }
            c.restore();
        }
    }

    /** Logo : 5 cases de manga qui apparaissent une à une. */
    static final class PanelLogo extends View {
        private static final float W = 272f, H = 370f;
        private static final float[][] P = {
                {0, 0, 164, 128}, {176, 0, 272, 128}, {0, 140, 272, 268},
                {0, 280, 180, 370}, {192, 280, 272, 370}};

        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final float dens;
        private float t = 0f;

        PanelLogo(Context c) {
            super(c);
            dens = c.getResources().getDisplayMetrics().density;
            fill.setColor(0xFFF8FAFC);
            shade.setColor(0xFF000000);
            stroke.setColor(LINE);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(2.2f * dens);
        }

        void play(long delay) {
            ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(900L);
            va.setStartDelay(delay);
            va.setInterpolator(new DecelerateInterpolator());
            va.addUpdateListener(a -> {
                t = (Float) a.getAnimatedValue();
                invalidate();
            });
            va.start();
        }

        @Override
        protected void onDraw(Canvas c) {
            float k = Math.min(getWidth() / W, getHeight() / H) * 0.94f;
            float ox = (getWidth() - W * k) / 2f, oy = (getHeight() - H * k) / 2f;
            float rad = 6f * dens;
            for (int i = 0; i < P.length; i++) {
                float local = Math.max(0f, Math.min(1f, t * 1.8f - i * 0.2f));
                if (local <= 0f) {
                    continue;
                }
                float[] q = P[i];
                float l = ox + q[0] * k, tp = oy + q[1] * k;
                float rr = ox + q[2] * k, b = oy + q[3] * k;
                float cx = (l + rr) / 2f, cy = (tp + b) / 2f, s = 0.85f + 0.15f * local;
                r.set(cx - (cx - l) * s, cy - (cy - tp) * s, cx + (rr - cx) * s, cy + (b - cy) * s);
                shade.setAlpha((int) (20 * local));
                r.offset(0f, 3f * dens);
                c.drawRect(r, shade);
                r.offset(0f, -3f * dens);
                int a = (int) (255 * local);
                fill.setAlpha(a);
                stroke.setAlpha(a);
                c.drawRect(r, fill);
                c.drawRect(r, stroke);
            }
        }
    }
}
