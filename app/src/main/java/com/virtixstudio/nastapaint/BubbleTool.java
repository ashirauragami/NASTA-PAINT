package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.ScrollView;

/** 100 bulles de dialogue : 20 formes x 5 queues, dessinées en vectoriel. */
final class BubbleTool {

    private static final int SHAPES = 20;
    private static final int TAILS = 5;

    private BubbleTool() {
    }

    static void show(final Activity a, final ImageImporter imp) {
        final AlertDialog[] box = new AlertDialog[1];
        ScrollView sv = new ScrollView(a);
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(3);
        int cellW = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.84f / 3f);
        int cellH = cellW * 3 / 4;
        for (int i = 0; i < SHAPES * TAILS + 200; i++) {
            final int idx = i;
            ImageView iv = new ImageView(a);
            iv.setImageBitmap(render(idx, 240, 180));
            iv.setBackgroundColor(0xFF9E9E9E);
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
                imp.startWithBitmap(render(idx, 1200, 900), "Bulle ");
            });
            iv.setTag(Recherche.bulle(idx));
            grid.addView(iv);
        }
        sv.addView(grid);
        Favoris.grille(a, grid, "bulles");
        box[0] = new AlertDialog.Builder(a)
                .setTitle("Bulles (300)")
                .setView(Recherche.grille(a, grid, sv, "Chercher : nuage, cri, haut droite…"))
                .setNegativeButton("Fermer", null)
                .show();
    }

    static Bitmap render(int idx, int w, int h) {
        if (idx >= SHAPES * TAILS) {
            return renderExtra(idx - SHAPES * TAILS, w, h);
        }
        int shape = (idx / TAILS) % SHAPES;
        int tail = idx % TAILS;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float sw = w * 0.011f;
        boolean top = tail == 2 || tail == 3;
        boolean right = tail == 1 || tail == 3;
        RectF r;
        if (tail == 4) {
            r = new RectF(w * 0.07f, h * 0.10f, w * 0.93f, h * 0.90f);
        } else if (top) {
            r = new RectF(w * 0.07f, h * 0.27f, w * 0.93f, h * 0.94f);
        } else {
            r = new RectF(w * 0.07f, h * 0.06f, w * 0.93f, h * 0.73f);
        }
        Path body = body(shape, r);
        boolean thought = shape == 7 || shape == 8;
        boolean dashed = shape == 16 || shape == 17;
        Path tp = null;
        float[] tri = null;
        if (tail != 4) {
            float tipX = right ? w * 0.80f : w * 0.20f;
            float tipY = top ? h * 0.03f : h * 0.97f;
            tp = new Path();
            if (thought) {
                float sx = tipX + (right ? -w * 0.10f : w * 0.10f);
                float sy = top ? r.top : r.bottom;
                float[] ts = {0.30f, 0.62f, 0.92f};
                float[] rs = {w * 0.045f, w * 0.032f, w * 0.022f};
                for (int i = 0; i < 3; i++) {
                    tp.addCircle(sx + (tipX - sx) * ts[i], sy + (tipY - sy) * ts[i], rs[i], Path.Direction.CW);
                }
            } else {
                float bx = tipX + (right ? -w * 0.20f : w * 0.20f);
                float by = r.centerY() + (top ? -1f : 1f) * r.height() * 0.10f;
                tri = new float[]{bx - w * 0.07f, by, tipX, tipY, bx + w * 0.07f, by};
                tp.moveTo(tri[0], tri[1]);
                tp.lineTo(tri[2], tri[3]);
                tp.lineTo(tri[4], tri[5]);
                tp.close();
            }
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeJoin(Paint.Join.ROUND);
        if (!dashed) {
            p.setStyle(Paint.Style.FILL_AND_STROKE);
            p.setStrokeWidth(sw * 2f);
            p.setColor(0xFF000000);
            c.drawPath(body, p);
            if (tp != null) {
                c.drawPath(tp, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            c.drawPath(body, p);
            if (tp != null) {
                c.drawPath(tp, p);
            }
        } else {
            DashPathEffect dash = new DashPathEffect(new float[]{sw * 3.5f, sw * 2.5f}, 0f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            if (tp != null) {
                c.drawPath(tp, p);
                if (tri != null) {
                    Path e = new Path();
                    e.moveTo(tri[0], tri[1]);
                    e.lineTo(tri[2], tri[3]);
                    e.lineTo(tri[4], tri[5]);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(sw * 1.3f);
                    p.setColor(0xFF000000);
                    p.setPathEffect(dash);
                    c.drawPath(e, p);
                    p.setPathEffect(null);
                }
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            c.drawPath(body, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(sw * 1.3f);
            p.setColor(0xFF000000);
            p.setPathEffect(dash);
            c.drawPath(body, p);
            p.setPathEffect(null);
        }
        return bmp;
    }

    private static Bitmap renderExtra(int e, int w, int h) {
        int tail = e % 5;
        int variant = (e / 5) % 4;
        int style = (e / 20) % 10;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float sw = w * 0.011f;
        boolean top = tail == 2 || tail == 3;
        boolean right = tail == 1 || tail == 3;
        RectF r;
        if (tail == 4) {
            r = new RectF(w * 0.07f, h * 0.10f, w * 0.93f, h * 0.90f);
        } else if (top) {
            r = new RectF(w * 0.07f, h * 0.27f, w * 0.93f, h * 0.94f);
        } else {
            r = new RectF(w * 0.07f, h * 0.06f, w * 0.93f, h * 0.73f);
        }
        Path body = bodyExtra(style, r);
        Path tp = null;
        if (tail != 4) {
            float tipX = right ? w * 0.80f : w * 0.20f;
            float tipY = top ? h * 0.03f : h * 0.97f;
            tp = new Path();
            if (style == 7) {
                float sx = tipX + (right ? -w * 0.10f : w * 0.10f);
                float sy = top ? r.top : r.bottom;
                float[] ts = {0.30f, 0.62f, 0.92f};
                float[] rs = {w * 0.045f, w * 0.032f, w * 0.022f};
                for (int i = 0; i < 3; i++) {
                    tp.addCircle(sx + (tipX - sx) * ts[i], sy + (tipY - sy) * ts[i],
                            rs[i], Path.Direction.CW);
                }
            } else {
                float bx = tipX + (right ? -w * 0.20f : w * 0.20f);
                float by = r.centerY() + (top ? -1f : 1f) * r.height() * 0.10f;
                tp.moveTo(bx - w * 0.07f, by);
                tp.lineTo(tipX, tipY);
                tp.lineTo(bx + w * 0.07f, by);
                tp.close();
            }
        }
        boolean dark = variant == 3;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeWidth(variant == 1 ? sw * 3.4f : sw * 2f);
        p.setColor(0xFF000000);
        c.drawPath(body, p);
        if (tp != null) {
            c.drawPath(tp, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(dark ? 0xFF000000 : 0xFFFFFFFF);
        c.drawPath(body, p);
        if (tp != null) {
            c.drawPath(tp, p);
        }
        if (variant >= 2) {
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setScale(0.92f, 0.92f, r.centerX(), r.centerY());
            Path in = new Path(body);
            in.transform(m);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(sw * 0.9f);
            p.setColor(dark ? 0xFFFFFFFF : 0xFF000000);
            c.drawPath(in, p);
        }
        return bmp;
    }

    private static Path bodyExtra(int s, RectF r) {
        Path p = new Path();
        float cx = r.centerX();
        float cy = r.centerY();
        float rx = r.width() / 2f;
        float ry = r.height() / 2f;
        switch (s) {
            case 0:
                p.addOval(new RectF(cx - rx * 0.85f, cy - ry, cx + rx * 0.85f, cy + ry),
                        Path.Direction.CW);
                break;
            case 1: {
                float rr = Math.min(rx, ry * 0.6f);
                p.moveTo(cx, cy - ry);
                p.quadTo(cx + rx * 0.35f, cy - ry * 0.2f, cx + rr, cy + ry - rr);
                p.arcTo(new RectF(cx - rr, cy + ry - 2 * rr, cx + rr, cy + ry), 0f, 180f);
                p.quadTo(cx - rx * 0.35f, cy - ry * 0.2f, cx, cy - ry);
                p.close();
                break;
            }
            case 2: {
                float cut = ry * 0.15f;
                p.moveTo(r.left + cut, r.top);
                p.lineTo(r.right - cut, r.top);
                p.lineTo(r.right, r.top + cut);
                p.lineTo(r.right, r.bottom - cut);
                p.lineTo(r.right - cut, r.bottom);
                p.lineTo(r.left + cut, r.bottom);
                p.lineTo(r.left, r.bottom - cut);
                p.lineTo(r.left, r.top + cut);
                p.close();
                break;
            }
            case 3:
                burst(p, cx, cy, rx, ry, 24, 0.86f);
                break;
            case 4: {
                for (int i = 0; i <= 120; i++) {
                    double a = 2 * Math.PI * i / 120;
                    float k = 1f + 0.06f * (float) Math.sin(14 * a);
                    float x = cx + (float) (rx * k * Math.cos(a));
                    float y = cy + (float) (ry * k * Math.sin(a));
                    if (i == 0) {
                        p.moveTo(x, y);
                    } else {
                        p.lineTo(x, y);
                    }
                }
                p.close();
                break;
            }
            case 5: {
                for (int i = 0; i <= 100; i++) {
                    double t = 2 * Math.PI * i / 100;
                    double hx = 16 * Math.pow(Math.sin(t), 3);
                    double hy = 13 * Math.cos(t) - 5 * Math.cos(2 * t)
                            - 2 * Math.cos(3 * t) - Math.cos(4 * t);
                    float x = cx + (float) (hx * rx / 16.5);
                    float y = cy - (float) ((hy + 2.5) * ry / 14.8);
                    if (i == 0) {
                        p.moveTo(x, y);
                    } else {
                        p.lineTo(x, y);
                    }
                }
                p.close();
                break;
            }
            case 6: {
                for (int i = 0; i < 10; i++) {
                    double a = Math.PI * i / 5 - Math.PI / 2;
                    float k = (i % 2 == 0) ? 1f : 0.45f;
                    float x = cx + (float) (rx * k * Math.cos(a));
                    float y = cy + (float) (ry * k * Math.sin(a));
                    if (i == 0) {
                        p.moveTo(x, y);
                    } else {
                        p.lineTo(x, y);
                    }
                }
                p.close();
                break;
            }
            case 7:
                cloud(p, cx, cy, rx, ry, 14);
                break;
            case 8:
                p.addRoundRect(r, ry * 0.25f, ry * 0.25f, Path.Direction.CW);
                break;
            default: {
                int n = 28;
                for (int i = 0; i < n; i++) {
                    double a = 2 * Math.PI * i / n - Math.PI / 2;
                    float k = 0.78f + 0.22f * ((i * 37) % 11) / 10f;
                    float x = cx + (float) (rx * k * Math.cos(a));
                    float y = cy + (float) (ry * k * Math.sin(a));
                    if (i == 0) {
                        p.moveTo(x, y);
                    } else {
                        p.lineTo(x, y);
                    }
                }
                p.close();
                break;
            }
        }
        return p;
    }

    private static Path body(int s, RectF r) {
        Path p = new Path();
        float cx = r.centerX();
        float cy = r.centerY();
        float rx = r.width() / 2f;
        float ry = r.height() / 2f;
        switch (s) {
            case 0:
            case 16:
                p.addOval(r, Path.Direction.CW);
                break;
            case 1:
            case 17:
                p.addRoundRect(r, ry * 0.45f, ry * 0.45f, Path.Direction.CW);
                break;
            case 2:
                p.addRoundRect(r, 6f, 6f, Path.Direction.CW);
                break;
            case 3:
                p.addRoundRect(r, ry, ry, Path.Direction.CW);
                break;
            case 4:
                p.addCircle(cx, cy, Math.min(rx, ry), Path.Direction.CW);
                break;
            case 5:
            case 7:
                cloud(p, cx, cy, rx, ry, 10);
                break;
            case 6:
            case 8:
                cloud(p, cx, cy, rx, ry, 7);
                break;
            case 9:
                burst(p, cx, cy, rx, ry, 12, 0.66f);
                break;
            case 10:
                burst(p, cx, cy, rx, ry, 18, 0.80f);
                break;
            case 11:
                burst(p, cx, cy, rx, ry, 8, 0.55f);
                break;
            case 12:
                burst(p, cx, cy, rx, ry, 10, 0.42f);
                break;
            case 13:
                poly(p, cx, cy, rx, ry, 8, Math.PI / 8);
                break;
            case 14:
                poly(p, cx, cy, rx, ry, 6, 0);
                break;
            case 15:
                poly(p, cx, cy, rx, ry, 4, 0);
                break;
            case 18:
                cloud(p, cx, cy, rx, ry, 30);
                break;
            default: {
                float cut = ry * 0.35f;
                p.moveTo(r.left + cut, r.top);
                p.lineTo(r.right - cut, r.top);
                p.lineTo(r.right, r.top + cut);
                p.lineTo(r.right, r.bottom - cut);
                p.lineTo(r.right - cut, r.bottom);
                p.lineTo(r.left + cut, r.bottom);
                p.lineTo(r.left, r.bottom - cut);
                p.lineTo(r.left, r.top + cut);
                p.close();
                break;
            }
        }
        return p;
    }

    private static void cloud(Path p, float cx, float cy, float rx, float ry, int n) {
        double circ = 2 * Math.PI * Math.sqrt((rx * rx + ry * ry) / 2.0);
        float br = (float) Math.min(0.62 * circ / n, ry * 0.8);
        p.addOval(new RectF(cx - rx + br, cy - ry + br, cx + rx - br, cy + ry - br), Path.Direction.CW);
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            p.addCircle(cx + (float) ((rx - br) * Math.cos(a)), cy + (float) ((ry - br) * Math.sin(a)),
                    br, Path.Direction.CW);
        }
    }

    private static void burst(Path p, float cx, float cy, float rx, float ry, int pts, float inner) {
        for (int i = 0; i < pts * 2; i++) {
            double a = Math.PI * i / pts - Math.PI / 2;
            float k = (i % 2 == 0) ? 1f : inner;
            if (i % 2 == 0) {
                k -= 0.07f * ((i / 2 * 5) % 3) / 2f;
            }
            float x = cx + (float) (rx * k * Math.cos(a));
            float y = cy + (float) (ry * k * Math.sin(a));
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.close();
    }

    private static void poly(Path p, float cx, float cy, float rx, float ry, int n, double start) {
        for (int i = 0; i < n; i++) {
            double a = start + 2 * Math.PI * i / n;
            float x = cx + (float) (rx * Math.cos(a));
            float y = cy + (float) (ry * Math.sin(a));
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.close();
    }
}
