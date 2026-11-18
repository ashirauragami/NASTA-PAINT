package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Cadre à poignées : on tire les coins et les côtés pour former la toile. */
public class FrameSizeView extends View {

    public interface Listener {
        void onSize(int w, int h);
    }

    private final float d = getResources().getDisplayMetrics().density;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final int[] masks = {3, 6, 9, 12, 1, 4, 2, 8};
    private float scale = 1f, bx0, by0, box;
    private int hit, wantW = 1240, wantH = 1754;
    private Listener listener;

    public FrameSizeView(Context c) {
        super(c);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setSize(int w, int h) {
        wantW = w;
        wantH = h;
        place();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        box = Math.min(w, h) - 44 * d;
        scale = box / PageFormat.MAX_SIDE;
        bx0 = (w - box) / 2f;
        by0 = (h - box) / 2f;
        place();
    }

    private void place() {
        if (box <= 0) return;
        int w = Math.max(PageFormat.MIN_SIDE, Math.min(PageFormat.MAX_SIDE, wantW));
        int h = Math.max(PageFormat.MIN_SIDE, Math.min(PageFormat.MAX_SIDE, wantH));
        float cx = bx0 + box / 2f, cy = by0 + box / 2f;
        r.set(cx - w * scale / 2f, cy - h * scale / 2f, cx + w * scale / 2f, cy + h * scale / 2f);
        invalidate();
    }

    private int snap(float v) {
        int s = Math.round(v / scale / 10f) * 10;
        return Math.max(PageFormat.MIN_SIDE, Math.min(PageFormat.MAX_SIDE, s));
    }

    private float hx(int m) {
        return (m & 1) != 0 ? r.left : (m & 4) != 0 ? r.right : r.centerX();
    }

    private float hy(int m) {
        return (m & 2) != 0 ? r.top : (m & 8) != 0 ? r.bottom : r.centerY();
    }

    private int pick(float x, float y) {
        int best = 0;
        float bd = 30 * d * 30 * d;
        for (int m : masks) {
            float dx = x - hx(m), dy = y - hy(m);
            float dd = dx * dx + dy * dy;
            if (dd < bd) {
                bd = dd;
                best = m;
            }
        }
        return best;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                hit = pick(e.getX(), e.getY());
                if (hit == 0) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (hit == 0) return false;
                drag(e.getX(), e.getY());
                return true;
            default:
                hit = 0;
                return true;
        }
    }

    private void drag(float x, float y) {
        float mn = PageFormat.MIN_SIDE * scale, mx = box;
        float l = r.left, t = r.top, rt = r.right, b = r.bottom;
        if ((hit & 1) != 0) l = Math.max(Math.max(bx0, rt - mx), Math.min(x, rt - mn));
        if ((hit & 4) != 0) rt = Math.min(Math.min(bx0 + box, l + mx), Math.max(x, l + mn));
        if ((hit & 2) != 0) t = Math.max(Math.max(by0, b - mx), Math.min(y, b - mn));
        if ((hit & 8) != 0) b = Math.min(Math.min(by0 + box, t + mx), Math.max(y, t + mn));
        r.set(l, t, rt, b);
        invalidate();
        if (listener != null) listener.onSize(snap(r.width()), snap(r.height()));
    }

    @Override
    protected void onDraw(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        p.setColor(0xFFFFFFFF);
        p.setPathEffect(new DashPathEffect(new float[]{6 * d, 6 * d}, 0));
        c.drawRect(bx0, by0, bx0 + box, by0 + box, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        c.drawRect(r, p);
        p.setColor(0xFF000000);
        p.setTextSize(15 * d);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(snap(r.width()) + " × " + snap(r.height()) + " px", r.centerX(), r.centerY() + 5 * d, p);
        for (int m : masks) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF000000);
            c.drawCircle(hx(m), hy(m), 9 * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * d);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(hx(m), hy(m), 9 * d, p);
        }
    }
}
