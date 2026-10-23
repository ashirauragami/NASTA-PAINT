package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Surface de dessin tactile.
 *
 * Un doigt dessine. Deux doigts déplacent et zooment la page.
 * Les traits sont conservés dans une liste pour permettre annuler / rétablir,
 * et chaque action réelle est consignée pour le futur timelapse.
 */
public class DrawingView extends View {

    public interface Listener {
        void onChanged();
    }

    public static final int TOOL_PEN = 0;
    public static final int TOOL_ERASER = 1;

    private static final int MODE_NONE = 0;
    private static final int MODE_DRAW = 1;
    private static final int MODE_TRANSFORM = 2;

    /** Au-delà, les plus anciens traits sont fondus dans l'image de base. */
    private static final int MAX_HISTORY = 300;
    private static final int FOLD_COUNT = 100;

    private static class Stroke {
        int color;
        float width;
        boolean eraser;
        boolean clear;
        float[] pts = new float[64];
        int n = 0;

        void add(float x, float y) {
            if (n + 2 > pts.length) {
                pts = Arrays.copyOf(pts, pts.length * 2);
            }
            pts[n++] = x;
            pts[n++] = y;
        }
    }

    private Bitmap base;
    private Bitmap content;
    private Canvas contentCanvas;
    private int pageW = 0;
    private int pageH = 0;
    private int logPage = 0;

    private final ArrayList<Stroke> strokes = new ArrayList<>();
    private final ArrayList<Stroke> redoStack = new ArrayList<>();
    private Stroke current;

    private int tool = TOOL_PEN;
    private int color = Color.BLACK;
    private float size = 6f;

    private final Matrix matrix = new Matrix();
    private final Matrix inverse = new Matrix();
    private final float[] values = new float[9];
    private final float[] pt = new float[2];
    private float fitScale = 1f;

    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint paperPaint = new Paint();
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PorterDuffXfermode clearMode = new PorterDuffXfermode(PorterDuff.Mode.CLEAR);
    private final Path scratchPath = new Path();

    private ScaleGestureDetector scaleDetector;
    private int mode = MODE_NONE;
    private float lastFocusX;
    private float lastFocusY;

    private final ArrayList<String> pendingLog = new ArrayList<>();
    private Listener listener;
    private boolean dirty = false;

    public DrawingView(Context context) {
        super(context);
        init();
    }

    public DrawingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paperPaint.setColor(Color.WHITE);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        scaleDetector = new ScaleGestureDetector(getContext(),
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        if (mode != MODE_TRANSFORM) {
                            return true;
                        }
                        float cur = currentScale();
                        if (cur <= 0f) {
                            return true;
                        }
                        float target = cur * detector.getScaleFactor();
                        float minScale = fitScale * 0.5f;
                        float maxScale = fitScale * 10f;
                        if (target < minScale) {
                            target = minScale;
                        }
                        if (target > maxScale) {
                            target = maxScale;
                        }
                        float factor = target / cur;
                        matrix.postScale(factor, factor, detector.getFocusX(), detector.getFocusY());
                        invalidate();
                        return true;
                    }
                });
        scaleDetector.setQuickScaleEnabled(false);
    }

    // ------------------------------------------------------------------
    // API publique
    // ------------------------------------------------------------------

    public void setListener(Listener l) {
        listener = l;
    }

    /**
     * Prépare une page. loaded peut être null pour une page vierge.
     */
    public void setPage(Bitmap loaded, int w, int h, int pageIndex) {
        pageW = w;
        pageH = h;
        logPage = pageIndex;
        if (loaded != null && loaded.getWidth() == w && loaded.getHeight() == h) {
            if (loaded.isMutable() && loaded.getConfig() == Bitmap.Config.ARGB_8888) {
                content = loaded;
            } else {
                content = loaded.copy(Bitmap.Config.ARGB_8888, true);
            }
        } else {
            content = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        }
        contentCanvas = new Canvas(content);
        base = content.copy(Bitmap.Config.ARGB_8888, true);
        strokes.clear();
        redoStack.clear();
        current = null;
        mode = MODE_NONE;
        dirty = false;
        fitToView();
        invalidate();
    }

    public void setTool(int t) {
        tool = t;
    }

    public void setColor(int c) {
        color = c;
    }

    public void setSize(float s) {
        size = Math.max(1f, s);
    }

    public boolean canUndo() {
        return current == null && !strokes.isEmpty();
    }

    public boolean canRedo() {
        return current == null && !redoStack.isEmpty();
    }

    public boolean undo() {
        if (!canUndo()) {
            return false;
        }
        Stroke s = strokes.remove(strokes.size() - 1);
        redoStack.add(s);
        rebuild();
        pendingLog.add(simpleEvent("undo"));
        markChanged();
        invalidate();
        return true;
    }

    public boolean redo() {
        if (!canRedo()) {
            return false;
        }
        Stroke s = redoStack.remove(redoStack.size() - 1);
        strokes.add(s);
        applyStroke(contentCanvas, content, s);
        pendingLog.add(simpleEvent("redo"));
        markChanged();
        invalidate();
        return true;
    }

    public void clearAll() {
        if (content == null || current != null) {
            return;
        }
        Stroke s = new Stroke();
        s.clear = true;
        applyStroke(contentCanvas, content, s);
        strokes.add(s);
        redoStack.clear();
        pendingLog.add(simpleEvent("clear"));
        markChanged();
        invalidate();
    }

    public boolean isDirty() {
        return dirty;
    }

    public void clearDirty() {
        dirty = false;
    }

    public void setDirty() {
        dirty = true;
    }

    /** Copie indépendante du contenu, utilisable dans un autre thread. */
    public Bitmap snapshot() {
        if (content == null) {
            return null;
        }
        return content.copy(Bitmap.Config.ARGB_8888, false);
    }

    /** Récupère et vide les événements de dessin en attente. */
    public List<String> drainLog() {
        List<String> out = new ArrayList<>(pendingLog);
        pendingLog.clear();
        return out;
    }

    public void fitToView() {
        if (getWidth() <= 0 || getHeight() <= 0 || pageW <= 0 || pageH <= 0) {
            return;
        }
        float margin = 12f * getResources().getDisplayMetrics().density;
        float sx = (getWidth() - 2f * margin) / pageW;
        float sy = (getHeight() - 2f * margin) / pageH;
        fitScale = Math.min(sx, sy);
        if (fitScale <= 0f) {
            fitScale = 0.01f;
        }
        matrix.reset();
        matrix.postScale(fitScale, fitScale);
        matrix.postTranslate((getWidth() - pageW * fitScale) / 2f,
                (getHeight() - pageH * fitScale) / 2f);
        invalidate();
    }

    // ------------------------------------------------------------------
    // Affichage
    // ------------------------------------------------------------------

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fitToView();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xFF1C1C1E);
        if (content == null) {
            return;
        }
        canvas.save();
        canvas.concat(matrix);
        canvas.drawRect(0f, 0f, pageW, pageH, paperPaint);
        canvas.drawBitmap(content, 0f, 0f, bitmapPaint);
        if (current != null) {
            canvas.clipRect(0f, 0f, pageW, pageH);
            configurePaint(current, true);
            drawStroke(canvas, current);
        }
        canvas.restore();
    }

    // ------------------------------------------------------------------
    // Gestes
    // ------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (content == null) {
            return false;
        }
        scaleDetector.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mode = MODE_DRAW;
                startStroke(e.getX(), e.getY());
                break;

            case MotionEvent.ACTION_POINTER_DOWN:
                if (mode == MODE_DRAW) {
                    cancelStroke();
                }
                mode = MODE_TRANSFORM;
                updateFocus(e, -1);
                break;

            case MotionEvent.ACTION_MOVE:
                if (mode == MODE_DRAW && current != null) {
                    int hs = e.getHistorySize();
                    for (int i = 0; i < hs; i++) {
                        addPoint(e.getHistoricalX(i), e.getHistoricalY(i));
                    }
                    addPoint(e.getX(), e.getY());
                    invalidate();
                } else if (mode == MODE_TRANSFORM && e.getPointerCount() >= 2) {
                    float fx = (e.getX(0) + e.getX(1)) / 2f;
                    float fy = (e.getY(0) + e.getY(1)) / 2f;
                    matrix.postTranslate(fx - lastFocusX, fy - lastFocusY);
                    lastFocusX = fx;
                    lastFocusY = fy;
                    invalidate();
                }
                break;

            case MotionEvent.ACTION_POINTER_UP:
                if (mode == MODE_TRANSFORM) {
                    updateFocus(e, e.getActionIndex());
                }
                break;

            case MotionEvent.ACTION_UP:
                if (mode == MODE_DRAW && current != null) {
                    addPoint(e.getX(), e.getY());
                    commitStroke();
                    performClick();
                }
                mode = MODE_NONE;
                break;

            case MotionEvent.ACTION_CANCEL:
                if (mode == MODE_DRAW) {
                    cancelStroke();
                }
                mode = MODE_NONE;
                break;

            default:
                break;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void updateFocus(MotionEvent e, int skipIndex) {
        float sx = 0f;
        float sy = 0f;
        int counted = 0;
        for (int i = 0; i < e.getPointerCount() && counted < 2; i++) {
            if (i == skipIndex) {
                continue;
            }
            sx += e.getX(i);
            sy += e.getY(i);
            counted++;
        }
        if (counted > 0) {
            lastFocusX = sx / counted;
            lastFocusY = sy / counted;
        }
    }

    private float currentScale() {
        matrix.getValues(values);
        return values[Matrix.MSCALE_X];
    }

    // ------------------------------------------------------------------
    // Traits
    // ------------------------------------------------------------------

    private void startStroke(float sx, float sy) {
        current = new Stroke();
        current.color = color;
        current.width = size;
        current.eraser = (tool == TOOL_ERASER);
        matrix.invert(inverse);
        addPoint(sx, sy);
        invalidate();
    }

    private void addPoint(float sx, float sy) {
        if (current == null) {
            return;
        }
        pt[0] = sx;
        pt[1] = sy;
        inverse.mapPoints(pt);
        if (current.n >= 2) {
            float dx = pt[0] - current.pts[current.n - 2];
            float dy = pt[1] - current.pts[current.n - 1];
            if (dx * dx + dy * dy < 0.0001f) {
                return;
            }
        }
        current.add(pt[0], pt[1]);
    }

    private void cancelStroke() {
        current = null;
        invalidate();
    }

    private void commitStroke() {
        Stroke s = current;
        current = null;
        if (s == null || s.n == 0) {
            invalidate();
            return;
        }
        applyStroke(contentCanvas, content, s);
        strokes.add(s);
        redoStack.clear();
        pendingLog.add(strokeEvent(s));
        trimHistory();
        markChanged();
        invalidate();
    }

    private void configurePaint(Stroke s, boolean live) {
        strokePaint.setStrokeWidth(s.width);
        if (s.eraser) {
            if (live) {
                strokePaint.setXfermode(null);
                strokePaint.setColor(Color.WHITE);
            } else {
                strokePaint.setXfermode(clearMode);
                strokePaint.setColor(Color.TRANSPARENT);
            }
        } else {
            strokePaint.setXfermode(null);
            strokePaint.setColor(s.color);
        }
    }

    private void drawStroke(Canvas c, Stroke s) {
        if (s.clear || s.n < 2) {
            return;
        }
        if (s.n == 2) {
            Paint.Style old = strokePaint.getStyle();
            strokePaint.setStyle(Paint.Style.FILL);
            c.drawCircle(s.pts[0], s.pts[1], s.width / 2f, strokePaint);
            strokePaint.setStyle(old);
            return;
        }
        scratchPath.reset();
        float px = s.pts[0];
        float py = s.pts[1];
        scratchPath.moveTo(px, py);
        for (int i = 2; i < s.n; i += 2) {
            float x = s.pts[i];
            float y = s.pts[i + 1];
            scratchPath.quadTo(px, py, (x + px) / 2f, (y + py) / 2f);
            px = x;
            py = y;
        }
        scratchPath.lineTo(px, py);
        c.drawPath(scratchPath, strokePaint);
    }

    private void applyStroke(Canvas c, Bitmap bmp, Stroke s) {
        if (s.clear) {
            bmp.eraseColor(Color.TRANSPARENT);
            return;
        }
        configurePaint(s, false);
        drawStroke(c, s);
        strokePaint.setXfermode(null);
    }

    private void rebuild() {
        content.eraseColor(Color.TRANSPARENT);
        contentCanvas.drawBitmap(base, 0f, 0f, null);
        for (Stroke s : strokes) {
            applyStroke(contentCanvas, content, s);
        }
    }

    /** Fond les plus anciens traits dans l'image de base pour limiter la mémoire. */
    private void trimHistory() {
        if (strokes.size() <= MAX_HISTORY) {
            return;
        }
        Canvas baseCanvas = new Canvas(base);
        for (int i = 0; i < FOLD_COUNT; i++) {
            Stroke s = strokes.remove(0);
            applyStroke(baseCanvas, base, s);
        }
    }

    private void markChanged() {
        dirty = true;
        if (listener != null) {
            listener.onChanged();
        }
    }

    // ------------------------------------------------------------------
    // Journal des actions (timelapse)
    // ------------------------------------------------------------------

    private String simpleEvent(String action) {
        return "{\"t\":" + System.currentTimeMillis()
                + ",\"p\":" + logPage
                + ",\"a\":\"" + action + "\"}";
    }

    private String strokeEvent(Stroke s) {
        StringBuilder sb = new StringBuilder(80 + s.n * 8);
        sb.append("{\"t\":").append(System.currentTimeMillis());
        sb.append(",\"p\":").append(logPage);
        sb.append(",\"a\":\"stroke\",\"tool\":\"").append(s.eraser ? "eraser" : "pen");
        sb.append("\",\"c\":").append(s.color);
        sb.append(",\"w\":").append(s.width);
        sb.append(",\"pts\":[");
        for (int i = 0; i < s.n; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(Math.round(s.pts[i] * 10f) / 10f);
        }
        sb.append("]}");
        return sb.toString();
    }
}
