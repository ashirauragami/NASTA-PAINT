package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/** Couche transparente où l'on entoure une zone au doigt (contour noir et blanc). */
public class ZoneOverlay extends View {

    public interface Listener {
        void onZone(float[] xy, int n);
    }

    private final float d = getResources().getDisplayMetrics().density;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private float[] pts = new float[512];
    private int n = 0;
    private Listener listener;

    public ZoneOverlay(Context c) {
        super(c);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    private void add(float x, float y) {
        if (n + 2 > pts.length) {
            pts = java.util.Arrays.copyOf(pts, pts.length * 2);
        }
        pts[n++] = x;
        pts[n++] = y;
        if (n == 2) {
            path.moveTo(x, y);
        } else {
            path.lineTo(x, y);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX();
        float y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                n = 0;
                path.reset();
                add(x, y);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (n >= 2) {
                    float dx = x - pts[n - 2];
                    float dy = y - pts[n - 1];
                    if (dx * dx + dy * dy > 9 * d * d) {
                        add(x, y);
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                add(x, y);
                if (listener != null) {
                    listener.onZone(java.util.Arrays.copyOf(pts, n), n);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                n = 0;
                path.reset();
                invalidate();
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (n < 4) {
            return;
        }
        Path closed = new Path(path);
        closed.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x22808080);
        c.drawPath(closed, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(5f * d);
        p.setColor(0xFF000000);
        c.drawPath(closed, p);
        p.setStrokeWidth(2.5f * d);
        p.setColor(0xFFFFFFFF);
        c.drawPath(closed, p);
    }
}
