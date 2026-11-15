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
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DrawingView extends View {

    public interface Listener {
        void onChanged();
    }

    public static final int TOOL_PEN = 0;
    public static final int TOOL_ERASER = 1;

    private static final int MODE_NONE = 0;
    private static final int MODE_DRAW = 1;
    private static final int MODE_TRANSFORM = 2;

    private static final int MAX_HISTORY = 300;
    private static final int FOLD_COUNT = 100;

    private static class Stroke {
        String layerId;
        int color;
        float width;
        boolean eraser;
        boolean clear;
        int brush = -1;
        long seed;
        float[] pts = new float[64];
        int n;

        void add(float x, float y) {
            if (n + 2 > pts.length) {
                pts = Arrays.copyOf(pts, pts.length * 2);
            }
            pts[n++] = x;
            pts[n++] = y;
        }
    }

    private final ArrayList<DrawingLayer> layers = new ArrayList<>();
    private final Map<String, Bitmap> baseBitmaps = new HashMap<>();

    private final ArrayList<Stroke> strokes = new ArrayList<>();
    private final ArrayList<Stroke> redoStack = new ArrayList<>();
    private final ArrayList<String> pendingLog = new ArrayList<>();

    private int selectedLayer = 0;
    private int pageW;
    private int pageH;
    private int logPage;

    private Stroke current;

    private int tool = TOOL_PEN;
    private int brushIndex = -1;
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
    private final PorterDuffXfermode clearMode =
            new PorterDuffXfermode(PorterDuff.Mode.CLEAR);

    private final Path scratchPath = new Path();
    private final PorterDuffXfermode dstOutMode =
            new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);

    private ScaleGestureDetector scaleDetector;
    private int mode = MODE_NONE;
    private float lastFocusX;
    private float lastFocusY;

    private Listener listener;
    private boolean dirty;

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

        scaleDetector = new ScaleGestureDetector(
                getContext(),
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
                        target = Math.max(fitScale * 0.5f,
                                Math.min(fitScale * 10f, target));

                        matrix.postScale(
                                target / cur,
                                target / cur,
                                detector.getFocusX(),
                                detector.getFocusY()
                        );

                        invalidate();
                        return true;
                    }
                }
        );

        scaleDetector.setQuickScaleEnabled(false);
    }

    // =========================================================
    // API EXISTANTE
    // =========================================================

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setTool(int tool) {
        this.tool = tool;
    }

    public void setColor(int color) {
        this.color = color;
    }

    public void setSize(float size) {
        this.size = Math.max(1f, size);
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

    public boolean canUndo() {
        return current == null && !strokes.isEmpty();
    }

    public boolean canRedo() {
        return current == null && !redoStack.isEmpty();
    }

    /**
     * Charge une ancienne page PNG dans un premier calque.
     * Compatible avec l'ancien système de projets.
     */
    public void setPage(Bitmap loaded, int width, int height, int pageIndex) {
        releaseLayers();

        pageW = width;
        pageH = height;
        logPage = pageIndex;

        if (loaded != null
                && loaded.getWidth() == width
                && loaded.getHeight() == height) {

            Bitmap bitmap;

            if (loaded.isMutable()
                    && loaded.getConfig() == Bitmap.Config.ARGB_8888) {
                bitmap = loaded;
            } else {
                bitmap = loaded.copy(Bitmap.Config.ARGB_8888, true);
            }

            addLayerInternal("layer_1", "Calque 1", bitmap);

        } else {
            addLayerInternal(
                    "layer_1",
                    "Calque 1",
                    Bitmap.createBitmap(
                            width,
                            height,
                            Bitmap.Config.ARGB_8888
                    )
            );
        }

        selectedLayer = 0;
        strokes.clear();
        redoStack.clear();
        pendingLog.clear();
        current = null;
        mode = MODE_NONE;
        dirty = false;

        fitToView();
        invalidate();
    }

    /**
     * Retourne une image composée de tous les calques visibles.
     */
    public Bitmap snapshot() {
        if (pageW <= 0 || pageH <= 0) {
            return null;
        }

        try {
            return renderComposite();
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    public List<String> drainLog() {
        List<String> result = new ArrayList<>(pendingLog);
        pendingLog.clear();
        return result;
    }

    // =========================================================
    // GESTION DES CALQUES
    // =========================================================

    private void addLayerInternal(String id, String name, Bitmap bitmap) {
        DrawingLayer layer = new DrawingLayer(id, name, bitmap);
        layers.add(layer);

        Bitmap base = bitmap.copy(Bitmap.Config.ARGB_8888, true);
        baseBitmaps.put(id, base);
    }

    public boolean addLayer(String name) {
        if (pageW <= 0 || pageH <= 0) {
            return false;
        }

        String id = UUID.randomUUID().toString();

        DrawingLayer layer = new DrawingLayer(
                id,
                name == null || name.trim().isEmpty()
                        ? "Nouveau calque"
                        : name.trim(),
                pageW,
                pageH
        );

        layers.add(layer);

        baseBitmaps.put(
                id,
                Bitmap.createBitmap(
                        pageW,
                        pageH,
                        Bitmap.Config.ARGB_8888
                )
        );

        selectedLayer = layers.size() - 1;

        pendingLog.add(simpleEvent("layer_add"));
        markChanged();
        invalidate();

        return true;
    }

    public boolean selectLayer(int index) {
        if (index < 0 || index >= layers.size()) {
            return false;
        }

        if (current != null) {
            cancelStroke();
        }

        selectedLayer = index;
        invalidate();
        return true;
    }

    public int getSelectedLayerIndex() {
        return selectedLayer;
    }

    public DrawingLayer getSelectedLayer() {
        if (selectedLayer < 0 || selectedLayer >= layers.size()) {
            return null;
        }
        return layers.get(selectedLayer);
    }

    public List<DrawingLayer> getLayers() {
        return new ArrayList<>(layers);
    }

    public boolean renameLayer(int index, String name) {
        if (!validLayer(index) || name == null || name.trim().isEmpty()) {
            return false;
        }

        layers.get(index).name = name.trim();

        pendingLog.add(simpleEvent("layer_rename"));
        markChanged();
        invalidate();
        return true;
    }

    public boolean setLayerVisibility(int index, boolean visible) {
        if (!validLayer(index)) {
            return false;
        }

        layers.get(index).visible = visible;

        pendingLog.add(simpleEvent("layer_visibility"));
        markChanged();
        invalidate();
        return true;
    }

    public boolean setLayerLocked(int index, boolean locked) {
        if (!validLayer(index)) {
            return false;
        }

        layers.get(index).locked = locked;

        if (index == selectedLayer && locked && current != null) {
            cancelStroke();
        }

        pendingLog.add(simpleEvent("layer_lock"));
        markChanged();
        invalidate();
        return true;
    }

    public boolean setLayerAlphaLocked(int index, boolean locked) {
        if (!validLayer(index)) {
            return false;
        }

        layers.get(index).alphaLocked = locked;
        markChanged();
        invalidate();
        return true;
    }

    public boolean setLayerOpacity(int index, int opacity) {
        if (!validLayer(index)) {
            return false;
        }

        layers.get(index).setOpacity(opacity);
        markChanged();
        invalidate();
        return true;
    }

    public boolean duplicateLayer(int index) {
        if (!validLayer(index)) {
            return false;
        }

        DrawingLayer source = layers.get(index);
        String id = UUID.randomUUID().toString();

        DrawingLayer copy = source.duplicate(
                id,
                source.name + " copie"
        );

        if (copy == null) {
            return false;
        }

        layers.add(index + 1, copy);

        Bitmap base = baseBitmaps.get(source.id);
        if (base != null) {
            baseBitmaps.put(
                    id,
                    base.copy(Bitmap.Config.ARGB_8888, true)
            );
        }
        ArrayList<Stroke> copiedStrokes = new ArrayList<>();
        for (Stroke stroke : strokes) {
            if (source.id.equals(stroke.layerId)) {
                Stroke duplicate = copyStroke(stroke);
                duplicate.layerId = id;
                copiedStrokes.add(duplicate);
            }
        }
        strokes.addAll(copiedStrokes);
        selectedLayer = index + 1;

        rebuildAll();
        markChanged();
        invalidate();

        return true;
    }

    public boolean deleteLayer(int index) {
        if (!validLayer(index) || layers.size() <= 1) {
            return false;
        }

        DrawingLayer removed = layers.remove(index);

        Bitmap base = baseBitmaps.remove(removed.id);
        if (base != null && !base.isRecycled()) {
            base.recycle();
        }

        Iterator<Stroke> iterator = strokes.iterator();
        while (iterator.hasNext()) {
            if (removed.id.equals(iterator.next().layerId)) {
                iterator.remove();
            }
        }

        iterator = redoStack.iterator();
        while (iterator.hasNext()) {
            if (removed.id.equals(iterator.next().layerId)) {
                iterator.remove();
            }
        }

        removed.release();

        if (selectedLayer > index) {
            selectedLayer--;
        } else if (selectedLayer == index) {
            selectedLayer = Math.max(0, index - 1);
        }

        pendingLog.add(simpleEvent("layer_delete"));
        rebuildAll();
        markChanged();
        invalidate();

        return true;
    }

    /**
     * Déplace un calque dans la pile.
     * L'index 0 correspond au calque inférieur.
     */
    public boolean moveLayer(int from, int to) {
        if (!validLayer(from) || !validLayer(to) || from == to) {
            return false;
        }

        DrawingLayer layer = layers.remove(from);
        layers.add(to, layer);

        if (selectedLayer == from) {
            selectedLayer = to;
        } else if (from < selectedLayer && to >= selectedLayer) {
            selectedLayer--;
        } else if (from > selectedLayer && to <= selectedLayer) {
            selectedLayer++;
        }

        pendingLog.add(simpleEvent("layer_move"));
        markChanged();
        invalidate();

        return true;
    }

    private boolean validLayer(int index) {
        return index >= 0 && index < layers.size();
    }

    private void releaseLayers() {
        for (DrawingLayer layer : layers) {
            layer.release();
        }

        layers.clear();

        for (Bitmap bitmap : baseBitmaps.values()) {
            if (bitmap != null && !bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }

        baseBitmaps.clear();
    }

    // =========================================================
    // ANNULER / RÉTABLIR
    // =========================================================

    public boolean undo() {
        if (!canUndo()) {
            return false;
        }

        Stroke stroke = strokes.remove(strokes.size() - 1);
        redoStack.add(stroke);

        rebuildAll();

        pendingLog.add(simpleEvent("undo"));
        markChanged();
        invalidate();

        return true;
    }

    public boolean redo() {
        if (!canRedo()) {
            return false;
        }

        Stroke stroke = redoStack.remove(redoStack.size() - 1);

        if (findLayer(stroke.layerId) == null) {
            return false;
        }

        strokes.add(stroke);
        rebuildLayer(stroke.layerId);

        pendingLog.add(simpleEvent("redo"));
        markChanged();
        invalidate();

        return true;
    }

    public void clearAll() {
        DrawingLayer layer = getSelectedLayer();

        if (layer == null || layer.locked || current != null) {
            return;
        }

        Stroke stroke = new Stroke();
        stroke.layerId = layer.id;
        stroke.clear = true;

        strokes.add(stroke);
        redoStack.clear();

        rebuildLayer(layer.id);

        pendingLog.add(simpleEvent("clear"));
        markChanged();
        invalidate();
    }

    // =========================================================
    // COMPOSITION ET RENDU
    // =========================================================

    private Bitmap renderComposite() {
        Bitmap result = Bitmap.createBitmap(
                pageW,
                pageH,
                Bitmap.Config.ARGB_8888
        );

        Canvas canvas = new Canvas(result);
        canvas.drawColor(Color.WHITE);

        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

        for (DrawingLayer layer : layers) {
            if (!layer.visible || !layer.isValid()) {
                continue;
            }

            paint.setAlpha(layer.opacity);
            canvas.drawBitmap(layer.bitmap, 0f, 0f, paint);
        }

        paint.setAlpha(255);

        if (current != null) {
            DrawingLayer active = getSelectedLayer();

            if (active != null && active.visible) {
                configurePaint(current, true);
                drawStroke(canvas, current);
                strokePaint.setXfermode(null);
            }
        }

        return result;
    }

    private DrawingLayer findLayer(String id) {
        for (DrawingLayer layer : layers) {
            if (layer.id.equals(id)) {
                return layer;
            }
        }
        return null;
    }

    private void rebuildAll() {
        for (DrawingLayer layer : layers) {
            rebuildLayer(layer.id);
        }
    }

    private void rebuildLayer(String id) {
        DrawingLayer layer = findLayer(id);
        Bitmap base = baseBitmaps.get(id);

        if (layer == null || base == null || !layer.isValid()) {
            return;
        }

        Canvas canvas = new Canvas(layer.bitmap);
        layer.bitmap.eraseColor(Color.TRANSPARENT);
        canvas.drawBitmap(base, 0f, 0f, null);

        for (Stroke stroke : strokes) {
            if (id.equals(stroke.layerId)) {
                applyStroke(canvas, layer.bitmap, stroke);
            }
        }
    }

    // =========================================================
    // ZOOM ET AFFICHAGE
    // =========================================================

    public void fitToView() {
        if (getWidth() <= 0 || getHeight() <= 0
                || pageW <= 0 || pageH <= 0) {
            return;
        }

        float margin = 12f * getResources()
                .getDisplayMetrics().density;

        float sx = (getWidth() - 2f * margin) / pageW;
        float sy = (getHeight() - 2f * margin) / pageH;

        fitScale = Math.min(sx, sy);

        if (fitScale <= 0f) {
            fitScale = 0.01f;
        }

        matrix.reset();
        matrix.postScale(fitScale, fitScale);
        matrix.postTranslate(
                (getWidth() - pageW * fitScale) / 2f,
                (getHeight() - pageH * fitScale) / 2f
        );

        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fitToView();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF1C1C1E);

        if (layers.isEmpty()) {
            return;
        }

        canvas.save();
        canvas.concat(matrix);

        canvas.drawRect(0f, 0f, pageW, pageH, paperPaint);

        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

        for (DrawingLayer layer : layers) {
            if (!layer.visible || !layer.isValid()) {
                continue;
            }

            paint.setAlpha(layer.opacity);
            canvas.drawBitmap(layer.bitmap, 0f, 0f, paint);
        }

        paint.setAlpha(255);

        if (current != null) {
            DrawingLayer active = getSelectedLayer();

            if (active != null && active.visible) {
                configurePaint(current, true);
                canvas.save();
                canvas.clipRect(0f, 0f, pageW, pageH);
                drawStroke(canvas, current);
                canvas.restore();
                strokePaint.setXfermode(null);
            }
        }

        canvas.restore();
    }

    // =========================================================
    // GESTES TACTILES
    // =========================================================

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (layers.isEmpty()) {
            return false;
        }

        scaleDetector.onTouchEvent(event);

        switch (event.getActionMasked()) {

            case MotionEvent.ACTION_DOWN:
                mode = MODE_DRAW;
                startStroke(event.getX(), event.getY());
                break;

            case MotionEvent.ACTION_POINTER_DOWN:
                if (mode == MODE_DRAW) {
                    cancelStroke();
                }

                mode = MODE_TRANSFORM;
                updateFocus(event, -1);
                break;

            case MotionEvent.ACTION_MOVE:
                if (mode == MODE_DRAW && current != null) {
                    for (int i = 0; i < event.getHistorySize(); i++) {
                        addPoint(
                                event.getHistoricalX(i),
                                event.getHistoricalY(i)
                        );
                    }

                    addPoint(event.getX(), event.getY());
                    invalidate();

                } else if (mode == MODE_TRANSFORM
                        && event.getPointerCount() >= 2) {

                    float fx = (event.getX(0) + event.getX(1)) / 2f;
                    float fy = (event.getY(0) + event.getY(1)) / 2f;

                    matrix.postTranslate(
                            fx - lastFocusX,
                            fy - lastFocusY
                    );

                    lastFocusX = fx;
                    lastFocusY = fy;

                    invalidate();
                }
                break;

            case MotionEvent.ACTION_POINTER_UP:
                if (mode == MODE_TRANSFORM) {
                    updateFocus(event, event.getActionIndex());
                }
                break;

            case MotionEvent.ACTION_UP:
                if (mode == MODE_DRAW && current != null) {
                    addPoint(event.getX(), event.getY());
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
        }

        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void updateFocus(MotionEvent event, int skipIndex) {
        float sx = 0f;
        float sy = 0f;
        int count = 0;

        for (int i = 0;
             i < event.getPointerCount() && count < 2;
             i++) {

            if (i == skipIndex) {
                continue;
            }

            sx += event.getX(i);
            sy += event.getY(i);
            count++;
        }

        if (count > 0) {
            lastFocusX = sx / count;
            lastFocusY = sy / count;
        }
    }

    private float currentScale() {
        matrix.getValues(values);
        return values[Matrix.MSCALE_X];
    }

    // =========================================================
    // TRAITS

    public void setBrush(int index) {
        brushIndex = index;
    }

    public int getBrush() {
        return brushIndex;
    }

    private void drawBrushStroke(Canvas canvas, Stroke stroke) {
        java.util.List<Brush> all = BrushLibrary.all();
        if (stroke.brush < 0 || stroke.brush >= all.size()) {
            return;
        }
        Brush b = all.get(stroke.brush);
        java.util.Random rnd = new java.util.Random(stroke.seed);

        if (stroke.eraser && strokePaint.getXfermode() == clearMode) {
            strokePaint.setXfermode(dstOutMode);
            strokePaint.setColor(Color.BLACK);
        }
        strokePaint.setAlpha(Math.round(Color.alpha(strokePaint.getColor()) * b.opacity));

        Paint.Style oldStyle = strokePaint.getStyle();
        strokePaint.setStyle(Paint.Style.FILL);

        float size = Math.max(1f, stroke.width * b.sizeScale);
        float step = Math.max(1f, size * b.spacing);
        float carry = 0f;
        float lastX = stroke.pts[0];
        float lastY = stroke.pts[1];

        brushStamp(canvas, stroke, b, rnd, lastX, lastY, 0f);

        for (int i = 2; i + 1 < stroke.n; i += 2) {
            float x = stroke.pts[i];
            float y = stroke.pts[i + 1];
            float dx = x - lastX;
            float dy = y - lastY;
            float dist = (float) Math.hypot(dx, dy);
            if (dist > 0f) {
                float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
                float d = step - carry;
                while (d <= dist) {
                    float t = d / dist;
                    brushStamp(canvas, stroke, b, rnd,
                            lastX + dx * t, lastY + dy * t, angle);
                    d += step;
                }
                carry = dist - (d - step);
                lastX = x;
                lastY = y;
            }
        }

        strokePaint.setStyle(oldStyle);
    }

    private void brushStamp(Canvas canvas, Stroke stroke, Brush b,
                            java.util.Random rnd, float x, float y, float angle) {
        float base = Math.max(1f, stroke.width);
        float s = base * b.sizeScale;
        if (b.sizeJitter > 0f) {
            s *= 1f - b.sizeJitter * rnd.nextFloat();
        }
        s = Math.max(1f, s);
        float ox = 0f;
        float oy = 0f;
        if (b.scatter > 0f) {
            ox = (rnd.nextFloat() - 0.5f) * 2f * base * b.scatter;
            oy = (rnd.nextFloat() - 0.5f) * 2f * base * b.scatter;
        }
        float a = b.followStroke ? angle : (b.randomAngle ? rnd.nextFloat() * 360f : 0f);
        b.drawStamp(canvas, strokePaint, x + ox, y + oy, s, a);
    }

    // =========================================================

    private void startStroke(float sx, float sy) {
        DrawingLayer layer = getSelectedLayer();

        if (layer == null || layer.locked || !layer.visible) {
            current = null;
            return;
        }

        current = new Stroke();
        current.layerId = layer.id;
        current.color = color;
        current.width = size;
        current.eraser = tool == TOOL_ERASER;
        current.brush = brushIndex;
        current.seed = System.nanoTime();

        if (!matrix.invert(inverse)) {
            current = null;
            return;
        }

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
        Stroke stroke = current;
        current = null;

        if (stroke == null || stroke.n == 0) {
            invalidate();
            return;
        }

        DrawingLayer layer = findLayer(stroke.layerId);

        if (layer == null || layer.locked) {
            invalidate();
            return;
        }

        strokes.add(stroke);
        redoStack.clear();

        rebuildLayer(stroke.layerId);

        pendingLog.add(strokeEvent(stroke));

        trimHistory();
        markChanged();
        invalidate();
    }

    private void configurePaint(Stroke stroke, boolean live) {
        strokePaint.setStrokeWidth(stroke.width);

        if (stroke.eraser) {
            if (live) {
                strokePaint.setXfermode(null);
                strokePaint.setColor(Color.WHITE);
            } else {
                strokePaint.setXfermode(clearMode);
                strokePaint.setColor(Color.TRANSPARENT);
            }
        } else {
            strokePaint.setXfermode(null);
            strokePaint.setColor(stroke.color);
        }
    }

    private void drawStroke(Canvas canvas, Stroke stroke) {
        if (stroke.brush >= 0 && !stroke.clear && stroke.n >= 2) {
            drawBrushStroke(canvas, stroke);
            return;
        }
        if (stroke.clear || stroke.n < 2) {
            return;
        }

        if (stroke.n == 2) {
            Paint.Style old = strokePaint.getStyle();

            strokePaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(
                    stroke.pts[0],
                    stroke.pts[1],
                    stroke.width / 2f,
                    strokePaint
            );

            strokePaint.setStyle(old);
            return;
        }

        scratchPath.reset();

        float px = stroke.pts[0];
        float py = stroke.pts[1];

        scratchPath.moveTo(px, py);

        for (int i = 2; i < stroke.n; i += 2) {
            float x = stroke.pts[i];
            float y = stroke.pts[i + 1];

            scratchPath.quadTo(
                    px,
                    py,
                    (x + px) / 2f,
                    (y + py) / 2f
            );

            px = x;
            py = y;
        }

        scratchPath.lineTo(px, py);
        canvas.drawPath(scratchPath, strokePaint);
    }

    private void applyStroke(Canvas canvas, Bitmap bitmap, Stroke stroke) {
        if (stroke.clear) {
            bitmap.eraseColor(Color.TRANSPARENT);
            return;
        }

        configurePaint(stroke, false);
        drawStroke(canvas, stroke);
        strokePaint.setXfermode(null);
    }

    private Stroke copyStroke(Stroke source) {
        Stroke copy = new Stroke();

        copy.layerId = source.layerId;
        copy.color = source.color;
        copy.width = source.width;
        copy.eraser = source.eraser;
        copy.clear = source.clear;
        copy.brush = source.brush;
        copy.seed = source.seed;
        copy.pts = Arrays.copyOf(source.pts, source.pts.length);
        copy.n = source.n;

        return copy;
    }

    private void trimHistory() {
        if (strokes.size() <= MAX_HISTORY) {
            return;
        }

        for (int i = 0; i < FOLD_COUNT && !strokes.isEmpty(); i++) {
            Stroke stroke = strokes.remove(0);

            Bitmap base = baseBitmaps.get(stroke.layerId);
            if (base == null || base.isRecycled()) {
                continue;
            }

            Canvas canvas = new Canvas(base);
            applyStroke(canvas, base, stroke);
        }

        rebuildAll();
    }

    private void markChanged() {
        dirty = true;

        if (listener != null) {
            listener.onChanged();
        }
    }

    // =========================================================
    // TIMELAPSE
    // =========================================================

    private String simpleEvent(String action) {
        return "{\"t\":" + System.currentTimeMillis()
                + ",\"p\":" + logPage
                + ",\"a\":\"" + action + "\"}";
    }

    private String strokeEvent(Stroke stroke) {
        StringBuilder sb = new StringBuilder(80 + stroke.n * 8);

        sb.append("{\"t\":").append(System.currentTimeMillis());
        sb.append(",\"p\":").append(logPage);
        sb.append(",\"a\":\"stroke\"");
        sb.append(",\"layer\":\"").append(stroke.layerId).append("\"");
        sb.append(",\"tool\":\"")
                .append(stroke.eraser ? "eraser" : "pen");
        sb.append("\",\"c\":").append(stroke.color);
        sb.append(",\"w\":").append(stroke.width);
        sb.append(",\"pts\":[");

        for (int i = 0; i < stroke.n; i++) {
            if (i > 0) {
                sb.append(',');
            }

            sb.append(
                    Math.round(stroke.pts[i] * 10f) / 10f
            );
        }

        sb.append("]}");
        return sb.toString();
    }

    // =========================================================
    // IMPORT D'IMAGE (ajout)
    // =========================================================

    public Matrix importViewMatrix() {
        return new Matrix(matrix);
    }

    public int importPageW() {
        return pageW;
    }

    public int importPageH() {
        return pageH;
    }

    public boolean addImageLayer(String name, Bitmap content) {
        if (pageW <= 0 || pageH <= 0 || content == null || content.isRecycled()
                || content.getWidth() != pageW || content.getHeight() != pageH
                || current != null) {
            return false;
        }

        Bitmap layerBitmap = content;
        if (!content.isMutable()
                || content.getConfig() != Bitmap.Config.ARGB_8888) {
            layerBitmap = content.copy(Bitmap.Config.ARGB_8888, true);
        }
        if (layerBitmap == null) {
            return false;
        }

        Bitmap base = layerBitmap.copy(Bitmap.Config.ARGB_8888, true);
        if (base == null) {
            return false;
        }

        String id = UUID.randomUUID().toString();
        DrawingLayer layer = new DrawingLayer(id, name, layerBitmap);

        int index = Math.min(layers.size(), selectedLayer + 1);
        layers.add(index, layer);
        baseBitmaps.put(id, base);
        selectedLayer = index;

        pendingLog.add(simpleEvent("layer_add"));
        markChanged();
        invalidate();

        return true;
    }
}
