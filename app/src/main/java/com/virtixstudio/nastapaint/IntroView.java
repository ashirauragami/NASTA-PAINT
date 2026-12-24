package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;

/**
 * Intro de 7,5 s : le logo est croqué au crayon (3 s) puis encré au stylet (3 s),
 * comme sur une vraie feuille. Les traits viennent du tracé automatique du logo.
 */
final class IntroView extends View {

    static final long DURATION = 7500L;

    private static final float T_PAPER = 0.4f;
    private static final float T_PENCIL = 3.0f;
    private static final float T_SWAP = 0.4f;
    private static final float T_INK = 3.0f;
    private static final float T_END = 0.7f;
    private static final float TOTAL = T_PAPER + T_PENCIL + T_SWAP + T_INK + T_END;
    private static final float PENCIL_START = T_PAPER;
    private static final float INK_START = T_PAPER + T_PENCIL + T_SWAP;
    private static final float INK_END = INK_START + T_INK;
    private static final float LIFT = 6f;
    private static final float PENCIL_ANGLE = -50f;
    private static final float PEN_ANGLE = -64f;

    private final float dens;
    private float progress;

    // Tracé (rempli par le fil d'arrière-plan, lu seulement quand ready == true)
    private volatile boolean ready;
    private float[] px = new float[0];
    private float[] py = new float[0];
    private float[] tt = new float[0];
    private float[] sp = new float[0];
    private float[] gl = new float[0];
    private boolean[] st = new boolean[0];
    private int n;
    private Bitmap icon;
    private float imgW = 1f;
    private float imgH = 1f;
    private boolean broken;

    // Mise en page
    private final RectF paper = new RectF();
    private final RectF dst = new RectF();
    private float sc = 1f;
    private float offX;
    private float offY;
    private Bitmap pencilBmp;
    private Bitmap inkBmp;
    private Canvas pencilC;
    private Canvas inkC;
    private int pIdx;
    private int kIdx;

    // Peintures
    private final Paint paperPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grainPaint = new Paint();
    private final Paint pLight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pDark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint layerPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint toolPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path[] pencilParts;
    private final int[] pencilCols;
    private final Path[] penParts;
    private final int[] penCols;

    IntroView(Context c) {
        super(c);
        dens = c.getResources().getDisplayMetrics().density;

        paperPaint.setColor(0xFFF4F1EA);
        paperPaint.setStyle(Paint.Style.FILL);

        pLight.setStyle(Paint.Style.STROKE);
        pLight.setStrokeCap(Paint.Cap.ROUND);
        pLight.setColor(0xFF767676);
        pDark.setStyle(Paint.Style.STROKE);
        pDark.setStrokeCap(Paint.Cap.ROUND);
        pDark.setColor(0xFF353535);
        inkPaint.setStyle(Paint.Style.STROKE);
        inkPaint.setStrokeCap(Paint.Cap.ROUND);
        inkPaint.setStrokeJoin(Paint.Join.ROUND);
        inkPaint.setColor(0xFF0B0B10);
        toolPaint.setStyle(Paint.Style.FILL);

        // Grain du papier
        Bitmap g = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Random r = new Random(7);
        int[] gp = new int[96 * 96];
        for (int i = 0; i < gp.length; i++) {
            int a = r.nextInt(44);
            int v = 60 + r.nextInt(70);
            gp[i] = (a << 24) | (v << 16) | (v << 8) | v;
        }
        g.setPixels(gp, 0, 96, 0, 0, 96, 96);
        grainPaint.setShader(new BitmapShader(g, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));

        // Crayon : pointe en (0,0), corps vers +x
        pencilParts = new Path[]{
                tri(0, 24, 4.5f), tri(0, 6.5f, 1.35f),
                rect(24, -4.5f, 128, 4.5f), rect(24, -4.5f, 128, -2.2f), rect(24, 2.4f, 128, 4.5f),
                rect(128, -4.5f, 141, 4.5f), rect(131, -4.5f, 132.5f, 4.5f), rect(135, -4.5f, 136.5f, 4.5f),
                rrect(141, -4.2f, 152, 4.2f)};
        pencilCols = new int[]{
                0xFFE9C79A, 0xFF3A3A3A,
                0xFFF2B01E, 0xFFF8CE5E, 0xFFD18F10,
                0xFFB9BDC4, 0xFF8F949B, 0xFF8F949B,
                0xFFE58B8B};
        // Stylet : pointe en (0,0)
        penParts = new Path[]{
                tri(0, 20, 2.8f), tri(0, 5, 0.9f),
                rect(20, -3.2f, 118, 3.2f), rect(20, -3.2f, 118, -1.5f),
                rect(62, -3.3f, 66, 3.3f), rrect(118, -3.4f, 128, 3.4f)};
        penCols = new int[]{
                0xFFC8CCD2, 0xFF15171B,
                0xFF1C1E24, 0xFF3A3E48,
                0xFF3B82F6, 0xFF2A2D35};

        prepare();
    }

    private Path tri(float x0, float x1, float h) {
        Path p = new Path();
        p.moveTo(x0 * dens, 0f);
        p.lineTo(x1 * dens, -h * dens);
        p.lineTo(x1 * dens, h * dens);
        p.close();
        return p;
    }

    private Path rect(float l, float t, float r, float b) {
        Path p = new Path();
        p.addRect(l * dens, t * dens, r * dens, b * dens, Path.Direction.CW);
        return p;
    }

    private Path rrect(float l, float t, float r, float b) {
        Path p = new Path();
        p.addRoundRect(new RectF(l * dens, t * dens, r * dens, b * dens), 2f * dens, 2f * dens, Path.Direction.CW);
        return p;
    }

    // ------------------------------------------------------------------
    // Préparation du tracé du logo (fil d'arrière-plan)
    // ------------------------------------------------------------------

    private void prepare() {
        final Context ctx = getContext().getApplicationContext();
        new Thread(() -> {
            try {
                Bitmap src = BitmapFactory.decodeResource(ctx.getResources(), R.mipmap.nasta_icon);
                if (src == null) {
                    return;
                }
                float s = 640f / Math.max(src.getWidth(), src.getHeight());
                int w = Math.max(8, Math.round(src.getWidth() * s));
                int h = Math.max(8, Math.round(src.getHeight() * s));
                Bitmap big = Bitmap.createScaledBitmap(src, w, h, true);
                if (big != src) {
                    src.recycle();
                }
                float[] raw = AutoTracer.trace(big, w, h);
                build(raw);
                icon = big;
                imgW = w;
                imgH = h;
                ready = true;
                postInvalidate();
            } catch (Throwable ignored) {
                // pas de tracé : on garde la feuille et le logo apparaît à la fin
            }
        }, "intro-trace").start();
    }

    private void build(float[] raw) {
        int cap = raw.length / 2 + 1;
        float[] x = new float[cap];
        float[] y = new float[cap];
        boolean[] s = new boolean[cap];
        ArrayList<int[]> strokes = new ArrayList<>();
        int m = 0;
        int start = 0;
        for (int i = 0; i + 1 < raw.length; i += 2) {
            float rx = raw[i];
            float ry = raw[i + 1];
            if (Float.isNaN(rx) || Float.isNaN(ry)) {
                if (m - start >= 2) {
                    strokes.add(new int[]{start, m});
                } else {
                    m = start;
                }
                start = m;
            } else {
                x[m] = rx;
                y[m] = ry;
                s[m] = (m == start);
                m++;
            }
        }
        if (m - start >= 2) {
            strokes.add(new int[]{start, m});
        } else {
            m = start;
        }

        float[] spn = new float[m];
        float[] gln = new float[m];
        float[] ttn = new float[m];
        float[] len = new float[strokes.size()];
        float g = 0f;
        float total = 0f;
        for (int k = 0; k < strokes.size(); k++) {
            int a0 = strokes.get(k)[0];
            int a1 = strokes.get(k)[1];
            float l = 0f;
            gln[a0] = g;
            for (int i = a0 + 1; i < a1; i++) {
                l += (float) Math.hypot(x[i] - x[i - 1], y[i] - y[i - 1]);
                spn[i] = l;
                gln[i] = g + l;
            }
            float inv = 1f / Math.max(l, 0.001f);
            for (int i = a0; i < a1; i++) {
                spn[i] *= inv;
            }
            g += l;
            len[k] = l;
            total += l + LIFT;
        }
        float acc = 0f;
        for (int k = 0; k < strokes.size(); k++) {
            int a0 = strokes.get(k)[0];
            int a1 = strokes.get(k)[1];
            for (int i = a0; i < a1; i++) {
                float u = spn[i];
                float ue = 0.4f * u + 0.6f * (u * u * (3f - 2f * u));
                ttn[i] = Math.min(1f, (acc + ue * len[k]) / total);
            }
            acc += len[k] + LIFT;
        }
        px = Arrays.copyOf(x, m);
        py = Arrays.copyOf(y, m);
        st = Arrays.copyOf(s, m);
        sp = spn;
        gl = gln;
        tt = ttn;
        n = m;
    }

    // ------------------------------------------------------------------
    // Vue
    // ------------------------------------------------------------------

    void setProgress(float p) {
        progress = cl(p);
        invalidate();
    }

    private static float cl(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float ease(float p) {
        return p * p * (3f - 2f * p);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float pw = Math.min(w * 0.86f, h * 0.74f / 1.2f);
        float ph = pw * 1.2f;
        paper.set(w / 2f - pw / 2f, h / 2f - ph / 2f, w / 2f + pw / 2f, h / 2f + ph / 2f);
        freeLayers();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        freeLayers();
    }

    private void freeLayers() {
        if (pencilBmp != null) {
            pencilBmp.recycle();
            pencilBmp = null;
        }
        if (inkBmp != null) {
            inkBmp.recycle();
            inkBmp = null;
        }
        pIdx = 0;
        kIdx = 0;
    }

    private boolean ensureLayers() {
        if (pencilBmp != null) {
            return true;
        }
        if (broken || paper.isEmpty() || imgW <= 1f) {
            return false;
        }
        try {
            sc = Math.min(paper.width() * 0.78f / imgW, paper.height() * 0.66f / imgH);
            int ow = Math.max(1, Math.round(imgW * sc));
            int oh = Math.max(1, Math.round(imgH * sc));
            offX = paper.centerX() - ow / 2f;
            offY = paper.centerY() - oh / 2f - paper.height() * 0.02f;
            dst.set(offX, offY, offX + ow, offY + oh);
            pencilBmp = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888);
            inkBmp = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888);
            pencilC = new Canvas(pencilBmp);
            inkC = new Canvas(inkBmp);
            pIdx = 0;
            kIdx = 0;
            return true;
        } catch (Throwable t) {
            broken = true;
            freeLayers();
            return false;
        }
    }

    /** Petite oscillation lente, pour que la main ne soit pas parfaitement droite. */
    private static float wob(float a, int ch) {
        return (float) (Math.sin(a * 0.05 + ch * 2.1) * 0.6 + Math.sin(a * 0.13 + ch * 4.7) * 0.4);
    }

    private void pencilSeg(int i) {
        float x0 = px[i - 1] * sc;
        float y0 = py[i - 1] * sc;
        float x1 = px[i] * sc;
        float y1 = py[i] * sc;
        float a0 = gl[i - 1];
        float a1 = gl[i];
        float j = 1.3f * dens;
        pLight.setStrokeWidth(1.7f * dens);
        pLight.setAlpha(88);
        pencilC.drawLine(x0 + wob(a0, 0) * j, y0 + wob(a0, 1) * j,
                x1 + wob(a1, 0) * j, y1 + wob(a1, 1) * j, pLight);
        float k = 0.5f * dens;
        pDark.setStrokeWidth(0.9f * dens);
        pDark.setAlpha((int) (125 + 60 * wob(a1, 5)));
        pencilC.drawLine(x0 + wob(a0, 2) * k, y0 + wob(a0, 3) * k,
                x1 + wob(a1, 2) * k, y1 + wob(a1, 3) * k, pDark);
    }

    private void inkSeg(int i) {
        float x0 = px[i - 1] * sc;
        float y0 = py[i - 1] * sc;
        float x1 = px[i] * sc;
        float y1 = py[i] * sc;
        float u = Math.max(0.03f, Math.min(0.97f, sp[i]));
        float w = (0.0075f * dst.width()) * (0.30f + 0.70f * (float) Math.sin(Math.PI * u));
        inkPaint.setStrokeWidth(Math.max(0.8f * dens, w));
        inkC.drawLine(x0, y0, x1, y1, inkPaint);
    }

    private void advance(float up, float uk) {
        float lp = up >= 1f ? 2f : up;
        float lk = uk >= 1f ? 2f : uk;
        while (pIdx < n && tt[pIdx] <= lp) {
            if (!st[pIdx] && pIdx > 0) {
                pencilSeg(pIdx);
            }
            pIdx++;
        }
        while (kIdx < n && tt[kIdx] <= lk) {
            if (!st[kIdx] && kIdx > 0) {
                inkSeg(kIdx);
            }
            kIdx++;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xFF000000);
        if (paper.isEmpty()) {
            return;
        }
        float e = progress * TOTAL;
        float pa = ease(cl(e / T_PAPER));

        c.save();
        float zs = 0.94f + 0.06f * pa;
        c.scale(zs, zs, paper.centerX(), paper.centerY());
        paperPaint.setAlpha((int) (255 * pa));
        c.drawRoundRect(paper, 3f * dens, 3f * dens, paperPaint);

        if (ready && ensureLayers()) {
            float up = cl((e - PENCIL_START) / T_PENCIL);
            float uk = cl((e - INK_START) / T_INK);
            advance(up, uk);

            float endU = cl((e - INK_END) / T_END);
            float sketchA = (1f - 0.35f * uk) * (1f - endU);
            if (sketchA > 0.01f) {
                layerPaint.setAlpha((int) (255 * sketchA));
                c.drawBitmap(pencilBmp, offX, offY, layerPaint);
            }
            float fa = ease(endU);
            if (fa > 0.005f && icon != null && !icon.isRecycled()) {
                float[] mm = {
                        0, 0, 0, 0, 10,
                        0, 0, 0, 0, 10,
                        0, 0, 0, 0, 14,
                        -0.213f * fa, -0.715f * fa, -0.072f * fa, 0, 255f * fa};
                fillPaint.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(mm)));
                c.drawBitmap(icon, null, dst, fillPaint);
            }
            layerPaint.setAlpha(255);
            c.drawBitmap(inkBmp, offX, offY, layerPaint);
        }

        // Grain du papier par-dessus le tout
        c.drawRoundRect(paper, 3f * dens, 3f * dens, grainPaint);

        if (ready && pencilBmp != null && n > 0) {
            drawCursors(c, e);
        }
        c.restore();
    }

    private void drawCursors(Canvas c, float e) {
        float tremor = (float) Math.sin(e * 41f) * 0.25f * dens;
        float far = 90f * dens;

        if (e < INK_START) {
            float appear = cl((e - (PENCIL_START - 0.25f)) / 0.25f);
            float leave = cl((e - (PENCIL_START + T_PENCIL)) / T_SWAP);
            int i = Math.max(0, Math.min(n - 1, pIdx - 1));
            drawTool(c, pencilParts, pencilCols, offX + px[i] * sc + tremor, offY + py[i] * sc,
                    PENCIL_ANGLE, ((1f - appear) + leave) * far, appear * (1f - leave));
        }

        float appearP = cl((e - (INK_START - 0.3f)) / 0.3f);
        float leaveP = cl((e - INK_END) / 0.3f);
        if (appearP > 0f && leaveP < 1f) {
            int k = Math.max(0, Math.min(n - 1, kIdx - 1));
            drawTool(c, penParts, penCols, offX + px[k] * sc + tremor, offY + py[k] * sc,
                    PEN_ANGLE, ((1f - appearP) + leaveP) * far, appearP * (1f - leaveP));
        }
    }

    private void drawTool(Canvas c, Path[] parts, int[] cols, float x, float y, float ang, float off, float alpha) {
        if (alpha <= 0.01f) {
            return;
        }
        float dx = (float) Math.cos(Math.toRadians(ang));
        float dy = (float) Math.sin(Math.toRadians(ang));
        float tx = x + dx * off;
        float ty = y + dy * off;
        float sh = 4f * dens + off * 0.15f;

        c.save();
        c.translate(tx + sh, ty + sh * 1.3f);
        c.rotate(ang);
        toolPaint.setColor(Color.BLACK);
        toolPaint.setAlpha((int) (60 * alpha));
        for (Path p : parts) {
            c.drawPath(p, toolPaint);
        }
        c.restore();

        c.save();
        c.translate(tx, ty);
        c.rotate(ang);
        for (int i = 0; i < parts.length; i++) {
            toolPaint.setColor(cols[i]);
            toolPaint.setAlpha((int) (255 * alpha));
            c.drawPath(parts[i], toolPaint);
        }
        c.restore();
    }
}
