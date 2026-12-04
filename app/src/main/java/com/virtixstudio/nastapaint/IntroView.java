package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Animation d'ouverture de 5 s : cases manga + titre japonais tracé. */
final class IntroView extends View {

    static final long DURATION = 5000L;
    // ナスタペイント (Nasuta Peinto)
    private static final String TITLE =
            "\u30CA\u30B9\u30BF\u30DA\u30A4\u30F3\u30C8";
    private static final int INK = 0xFFFFFFFF;
    private static final int BG = 0xFF000000;
    private static final int PAPER = 0xFF000000;
    private static final int PANEL = 0xFF000000;
    private static final int ACCENT = 0xFFFF0000;
    private static final int DIM = 0xFFB00000;

    private static final class Node {
        final RectF r;
        Node a, b;
        float t0, t1;

        Node(RectF r) {
            this.r = r;
        }
    }

    private final float density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titleStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titleFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sub = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path textPath = new Path();
    private final Path seg = new Path();
    private Node root, accent;
    private RectF page;
    private float t = 0f;
    private float totalLen = 0f;
    private float subY = 0f;
    private float sw = 3f;

    IntroView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeJoin(Paint.Join.MITER);
        titleStroke.setStyle(Paint.Style.STROKE);
        titleStroke.setStrokeJoin(Paint.Join.ROUND);
        titleStroke.setStrokeCap(Paint.Cap.ROUND);
        titleStroke.setColor(INK);
        titleFill.setStyle(Paint.Style.FILL);
        titleFill.setColor(INK);
        sub.setColor(DIM);
        sub.setTextAlign(Paint.Align.CENTER);
        sub.setTypeface(Typeface.DEFAULT_BOLD);
        sub.setLetterSpacing(0.35f);
    }

    void setProgress(float p) {
        t = p;
        invalidate();
    }

    private static float cl(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float ease(float p) {
        return p * p * (3f - 2f * p);
    }

    private void split(Node n, boolean horizontal, float ratio, float g,
                       float t0, float t1) {
        RectF r = n.r;
        RectF a, b;
        if (horizontal) {
            float y = r.top + r.height() * ratio;
            a = new RectF(r.left, r.top, r.right, y - g / 2f);
            b = new RectF(r.left, y + g / 2f, r.right, r.bottom);
        } else {
            float x = r.left + r.width() * ratio;
            a = new RectF(r.left, r.top, x - g / 2f, r.bottom);
            b = new RectF(x + g / 2f, r.top, r.right, r.bottom);
        }
        n.a = new Node(a);
        n.b = new Node(b);
        n.t0 = t0;
        n.t1 = t1;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float fw = w * 0.62f;
        float fh = Math.min(h * 0.34f, fw * 1.35f);
        float cx = w / 2f;
        float cy = h * 0.42f;
        page = new RectF(cx - fw / 2f, cy - fh / 2f, cx + fw / 2f, cy + fh / 2f);
        sw = Math.max(2.5f * density, fw * 0.011f);
        float m = fw * 0.06f;
        float g = fw * 0.045f;
        root = new Node(new RectF(page.left + m, page.top + m,
                page.right - m, page.bottom - m));
        split(root, true, 0.42f, g, 0.22f, 0.34f);
        split(root.a, false, 0.58f, g, 0.34f, 0.46f);
        split(root.b, false, 0.36f, g, 0.46f, 0.58f);
        split(root.b.b, true, 0.50f, g, 0.58f, 0.70f);
        accent = root.b.b.b;

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        float size = w * 0.105f;
        tp.setTextSize(size);
        float tw = tp.measureText(TITLE);
        float x = (w - tw) / 2f;
        float y = page.bottom + h * 0.095f;
        textPath.reset();
        tp.getTextPath(TITLE, 0, TITLE.length(), x, y, textPath);
        titleStroke.setStrokeWidth(Math.max(1.5f * density, size * 0.03f));
        PathMeasure pm = new PathMeasure(textPath, false);
        totalLen = 0f;
        do {
            totalLen += pm.getLength();
        } while (pm.nextContour());
        sub.setTextSize(w * 0.036f);
        subY = y + h * 0.05f;
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(BG);
        if (root == null) {
            return;
        }
        float pIn = cl(t / 0.10f);
        float s = 0.88f + 0.12f * ease(pIn);
        c.save();
        c.scale(s, s, page.centerX(), page.centerY());
        fill.setColor(PAPER);
        fill.setAlpha((int) (255 * pIn));
        c.drawRect(page, fill);
        stroke.setColor(INK);
        stroke.setAlpha((int) (255 * pIn));
        stroke.setStrokeWidth(sw);
        c.drawRect(page, stroke);
        c.restore();

        float pa = cl((t - 0.08f) / 0.06f);
        if (pa > 0f) {
            drawNode(c, root, pa);
        }
        drawTitle(c);
    }

    private static RectF lerp(RectF a, RectF b, float e) {
        return new RectF(a.left + (b.left - a.left) * e,
                a.top + (b.top - a.top) * e,
                a.right + (b.right - a.right) * e,
                a.bottom + (b.bottom - a.bottom) * e);
    }

    private void drawNode(Canvas c, Node n, float alpha) {
        if (n.a == null || t < n.t0) {
            leaf(c, n.r, alpha, n == accent);
            return;
        }
        float p = cl((t - n.t0) / (n.t1 - n.t0));
        if (p < 1f) {
            float e = ease(p);
            leaf(c, lerp(n.r, n.a.r, e), alpha, false);
            leaf(c, lerp(n.r, n.b.r, e), alpha, false);
        } else {
            drawNode(c, n.a, alpha);
            drawNode(c, n.b, alpha);
        }
    }

    private void leaf(Canvas c, RectF r, float alpha, boolean isAccent) {
        fill.setColor(PANEL);
        fill.setAlpha((int) (255 * alpha));
        c.drawRect(r, fill);
        if (isAccent && t > 0.70f) {
            fill.setColor(ACCENT);
            fill.setAlpha((int) (255 * cl((t - 0.70f) / 0.10f)));
            c.drawRect(r, fill);
        }
        stroke.setColor(INK);
        stroke.setAlpha((int) (255 * alpha));
        stroke.setStrokeWidth(sw);
        c.drawRect(r, stroke);
    }

    private void drawTitle(Canvas c) {
        float p = cl((t - 0.72f) / 0.20f);
        if (p > 0f && totalLen > 0f) {
            float target = totalLen * p;
            seg.reset();
            PathMeasure pm = new PathMeasure(textPath, false);
            float acc = 0f;
            do {
                float len = pm.getLength();
                if (acc + len <= target) {
                    pm.getSegment(0f, len, seg, true);
                } else {
                    float rem = target - acc;
                    if (rem > 0f) {
                        pm.getSegment(0f, rem, seg, true);
                    }
                    break;
                }
                acc += len;
            } while (pm.nextContour());
            c.drawPath(seg, titleStroke);
        }
        float fa = cl((t - 0.88f) / 0.12f);
        if (fa > 0f) {
            titleFill.setAlpha((int) (255 * fa));
            c.drawPath(textPath, titleFill);
        }
        float sa = cl((t - 0.92f) / 0.08f);
        if (sa > 0f) {
            sub.setAlpha((int) (255 * sa));
            c.drawText("NASTA PAINT", getWidth() / 2f, subY, sub);
        }
    }
}
