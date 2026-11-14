package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class PaintView extends View {
    public static final int TOOL_BRUSH = 0, TOOL_ERASER = 1, TOOL_HAND = 2;

    public final List<Layer> layers = new ArrayList<>();
    public int active = 1;
    public final int docW = 1800, docH = 1800;
    public int tool = TOOL_BRUSH;
    public Brush brush = BrushLibrary.all().get(0);
    public int color = Color.BLACK;
    public float size = 24f, opacity = 1f;

    private final Matrix m = new Matrix(), inv = new Matrix();
    private final Paint layerPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint stamp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint srcPaint = new Paint();
    private final Paint paperPaint = new Paint();
    private final Random rnd = new Random();

    private static class Patch {
        int layer; Rect r; Bitmap bmp;
        Patch(int l, Rect r, Bitmap b) { layer = l; this.r = r; bmp = b; }
    }
    private final ArrayDeque<Patch> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();

    private boolean drawing, ignore, twoFingers, fitted;
    private Bitmap backup;
    private final RectF dirty = new RectF();
    private int strokeLayer;
    private float lastX, lastY, carry, px, py;
    private float gcx, gcy, gdist, gang;
    private final float[] pt = new float[2];

    public PaintView(Context c) { super(c); init(); }
    public PaintView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        srcPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
        paperPaint.setColor(Color.WHITE);
        Layer bg = new Layer("Fond", docW, docH);
        bg.canvas.drawColor(Color.WHITE);
        layers.add(bg);
        layers.add(new Layer("Calque 1", docW, docH));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (!fitted && w > 0) { resetView(); fitted = true; }
    }

    public void resetView() {
        m.reset();
        float s = Math.min(getWidth() / (float) docW, getHeight() / (float) docH) * 0.95f;
        m.postScale(s, s);
        m.postTranslate((getWidth() - docW * s) / 2f, (getHeight() - docH * s) / 2f);
        invalidate();
    }

    private float scale() {
        float[] v = new float[9];
        m.getValues(v);
        return (float) Math.hypot(v[Matrix.MSCALE_X], v[Matrix.MSKEW_Y]);
    }

    private float dist(MotionEvent e) { return (float) Math.hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)); }
    private float ang(MotionEvent e) { return (float) Math.toDegrees(Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0))); }

    private void startGesture(MotionEvent e) {
        gcx = (e.getX(0) + e.getX(1)) / 2f; gcy = (e.getY(0) + e.getY(1)) / 2f;
        gdist = dist(e); gang = ang(e);
    }

    private void updateGesture(MotionEvent e) {
        float cx = (e.getX(0) + e.getX(1)) / 2f, cy = (e.getY(0) + e.getY(1)) / 2f;
        float d = dist(e), a = ang(e);
        m.postTranslate(cx - gcx, cy - gcy);
        if (gdist > 10f) {
            float s = d / gdist, ns = scale() * s;
            if (ns > 0.02f && ns < 2000f) m.postScale(s, s, cx, cy);
            m.postRotate(a - gang, cx, cy);
        }
        gcx = cx; gcy = cy; gdist = d; gang = a;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xFF2B2B2B);
        canvas.save();
        canvas.concat(m);
        canvas.drawRect(0, 0, docW, docH, paperPaint);
        for (Layer l : layers) {
            if (!l.visible) continue;
            layerPaint.setAlpha(Math.round(255 * l.opacity));
            canvas.drawBitmap(l.bitmap, 0, 0, layerPaint);
        }
        canvas.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                ignore = false; twoFingers = false;
                if (tool == TOOL_HAND) { px = e.getX(); py = e.getY(); }
                else beginStroke(e.getX(), e.getY());
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (drawing) cancelStroke();
                ignore = true; twoFingers = true;
                startGesture(e);
                break;
            case MotionEvent.ACTION_MOVE:
                if (twoFingers && e.getPointerCount() >= 2) updateGesture(e);
                else if (!ignore) {
                    if (tool == TOOL_HAND) {
                        m.postTranslate(e.getX() - px, e.getY() - py);
                        px = e.getX(); py = e.getY();
                        invalidate();
                    } else if (drawing) {
                        for (int i = 0; i < e.getHistorySize(); i++) lineTo(e.getHistoricalX(i), e.getHistoricalY(i));
                        lineTo(e.getX(), e.getY());
                        invalidate();
                    }
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (e.getPointerCount() <= 2) twoFingers = false;
                break;
            case MotionEvent.ACTION_UP:
                if (drawing) endStroke();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (drawing) cancelStroke();
                break;
        }
        return true;
    }

    private void toDoc(float x, float y) {
        pt[0] = x; pt[1] = y;
        m.invert(inv);
        inv.mapPoints(pt);
    }

    private void preparePaint() {
        stamp.setStyle(Paint.Style.FILL);
        if (tool == TOOL_ERASER) {
            stamp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            stamp.setColor(Color.BLACK);
        } else {
            stamp.setXfermode(null);
            stamp.setColor(color);
        }
        stamp.setAlpha(Math.round(255 * opacity * brush.opacity));
    }

    private void beginStroke(float x, float y) {
        Layer l = layers.get(active);
        if (!l.visible) return;
        toDoc(x, y);
        strokeLayer = active;
        backup = l.bitmap.copy(Bitmap.Config.ARGB_8888, false);
        dirty.set(pt[0], pt[1], pt[0], pt[1]);
        lastX = pt[0]; lastY = pt[1]; carry = 0;
        drawing = true;
        preparePaint();
        stampAt(lastX, lastY, 0f);
        invalidate();
    }

    private void lineTo(float sx, float sy) {
        toDoc(sx, sy);
        float x = pt[0], y = pt[1];
        float dx = x - lastX, dy = y - lastY;
        float dist = (float) Math.hypot(dx, dy);
        if (dist == 0f) return;
        float step = Math.max(1f, size * brush.sizeScale * brush.spacing);
        float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
        float d = step - carry;
        while (d <= dist) {
            float t = d / dist;
            stampAt(lastX + dx * t, lastY + dy * t, angle);
            d += step;
        }
        carry = dist - (d - step);
        lastX = x; lastY = y;
    }

    private void stampAt(float x, float y, float angle) {
        float s = size * brush.sizeScale;
        if (brush.sizeJitter > 0f) s *= 1f - brush.sizeJitter * rnd.nextFloat();
        s = Math.max(1f, s);
        float ox = 0f, oy = 0f;
        if (brush.scatter > 0f) {
            ox = (rnd.nextFloat() - 0.5f) * 2f * size * brush.scatter;
            oy = (rnd.nextFloat() - 0.5f) * 2f * size * brush.scatter;
        }
        float a = brush.followStroke ? angle : (brush.randomAngle ? rnd.nextFloat() * 360f : 0f);
        brush.drawStamp(layers.get(strokeLayer).canvas, stamp, x + ox, y + oy, s, a);
        dirty.union(x + ox - s, y + oy - s);
        dirty.union(x + ox + s, y + oy + s);
    }

    private void endStroke() {
        drawing = false;
        Rect r = new Rect();
        dirty.roundOut(r);
        r.inset(-2, -2);
        if (backup != null) {
            if (r.intersect(0, 0, docW, docH)) {
                Bitmap before = Bitmap.createBitmap(backup, r.left, r.top, r.width(), r.height());
                undo.push(new Patch(strokeLayer, r, before));
                while (undo.size() > 30) undo.pollLast().bmp.recycle();
                clearStack(redo);
            }
            backup.recycle();
            backup = null;
        }
        invalidate();
    }

    private void cancelStroke() {
        drawing = false;
        if (backup != null) {
            layers.get(strokeLayer).canvas.drawBitmap(backup, 0, 0, srcPaint);
            backup.recycle();
            backup = null;
        }
        invalidate();
    }

    public void undo() { swap(undo, redo); }
    public void redo() { swap(redo, undo); }

    private void swap(ArrayDeque<Patch> from, ArrayDeque<Patch> to) {
        if (from.isEmpty()) return;
        Patch p = from.pop();
        if (p.layer >= layers.size()) return;
        Layer l = layers.get(p.layer);
        Bitmap cur = Bitmap.createBitmap(l.bitmap, p.r.left, p.r.top, p.r.width(), p.r.height());
        l.canvas.drawBitmap(p.bmp, p.r.left, p.r.top, srcPaint);
        p.bmp.recycle();
        to.push(new Patch(p.layer, p.r, cur));
        invalidate();
    }

    private void clearStack(ArrayDeque<Patch> s) {
        for (Patch p : s) p.bmp.recycle();
        s.clear();
    }

    private void historyReset() { clearStack(undo); clearStack(redo); invalidate(); }

    public void addLayer() {
        layers.add(active + 1, new Layer("Calque " + layers.size(), docW, docH));
        active++;
        historyReset();
    }

    public void duplicateLayer() {
        Layer c = layers.get(active).copy();
        c.name = c.name + " copie";
        layers.add(active + 1, c);
        active++;
        historyReset();
    }

    public void deleteLayer() {
        if (layers.size() <= 1) return;
        layers.remove(active).bitmap.recycle();
        active = Math.max(0, active - 1);
        historyReset();
    }

    public void moveLayer(int dir) {
        int j = active + dir;
        if (j < 0 || j >= layers.size()) return;
        Collections.swap(layers, active, j);
        active = j;
        historyReset();
    }

    public void importReference(Bitmap src) {
        Layer l = new Layer("Référence", docW, docH);
        float s = Math.min((float) docW / src.getWidth(), (float) docH / src.getHeight());
        float w = src.getWidth() * s, h = src.getHeight() * s;
        l.canvas.drawBitmap(src, null, new RectF((docW - w) / 2f, (docH - h) / 2f, (docW + w) / 2f, (docH + h) / 2f), layerPaint);
        l.isReference = true;
        l.opacity = 0.5f;
        layers.add(active + 1, l);
        active++;
        historyReset();
    }

    public Bitmap export() {
        Bitmap b = Bitmap.createBitmap(docW, docH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        for (Layer l : layers) {
            if (!l.visible || l.isReference) continue;
            layerPaint.setAlpha(Math.round(255 * l.opacity));
            c.drawBitmap(l.bitmap, 0, 0, layerPaint);
        }
        layerPaint.setAlpha(255);
        return b;
    }
}
