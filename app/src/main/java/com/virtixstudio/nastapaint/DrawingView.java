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
    public static final int TOOL_BLUR = 2, TOOL_SMUDGE = 3, TOOL_FILL = 4, TOOL_LASSO = 5;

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
        int opacity = 255;
        byte[] fillData;
        boolean clear;
        int brush = -1;
        int kind;
        long seed;
        long seq;
        boolean twin;
        Bitmap source; // image dont le trait prend les couleurs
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

    // =========================================================
    // HISTORIQUE D'ACTIONS (undo/redo universel)
    // =========================================================
    private static final int ACT_ADD = 1, ACT_DEL = 2, ACT_MOVE = 3,
            ACT_OPACITY = 4, ACT_VIS = 5, ACT_LOCK = 6;
    private static final int MAX_ACTIONS = 10;

    private static class Action {
        int type;
        long seq;
        int group;
        String id;
        int a;
        int b;
        int index;
        long time;
        boolean held;
        boolean snapped;
        DrawingLayer layer;
        Bitmap base;
        ArrayList<Stroke> strokes;
    }

    private final ArrayList<Action> actions = new ArrayList<>();
    private final ArrayList<Action> redoActions = new ArrayList<>();
    private long seqCounter = 0;
    private int groupId = 0;
    private int groupCounter = 0;

    /** Regroupe plusieurs actions en un seul pas d'annulation. */
    public void beginGroup() {
        groupId = ++groupCounter;
    }

    public void endGroup() {
        groupId = 0;
    }

    /** Change la visibilité sans toucher à l'historique (masquage temporaire). */
    public boolean setLayerVisibilitySilent(int index, boolean v) {
        if (!validLayer(index)) {
            return false;
        }
        layers.get(index).visible = v;
        invalidate();
        return true;
    }

    private void pushAction(int type, String id, int a, int b) {
        Action x = new Action();
        x.type = type;
        x.id = id;
        x.a = a;
        x.b = b;
        x.seq = ++seqCounter;
        x.group = groupId;
        x.time = System.currentTimeMillis();
        commitAction(x);
    }

    private void pushOpacity(String id, int oldV, int newV) {
        newV = Math.max(0, Math.min(255, newV));
        long now = System.currentTimeMillis();
        if (!actions.isEmpty()) {
            Action l = actions.get(actions.size() - 1);
            if (l.type == ACT_OPACITY && l.id.equals(id) && l.seq == seqCounter
                    && l.group == groupId && now - l.time < 2000) {
                l.b = newV;
                l.time = now;
                return;
            }
        }
        if (oldV != newV) {
            pushAction(ACT_OPACITY, id, oldV, newV);
        }
    }

    private void commitAction(Action x) {
        actions.add(x);
        clearRedo();
        while (actions.size() > MAX_ACTIONS) {
            discard(actions.remove(0));
        }
    }

    private void clearRedo() {
        redoStack.clear();
        for (Action r : redoActions) {
            discard(r);
        }
        redoActions.clear();
    }

    private void clearActions() {
        for (Action a : actions) {
            discard(a);
        }
        actions.clear();
        clearRedo();
    }

    private void discard(Action x) {
        if (x.held) {
            if (x.layer != null) {
                x.layer.release();
            }
            if (x.base != null && !x.base.isRecycled()) {
                x.base.recycle();
            }
        }
        x.layer = null;
        x.base = null;
        x.strokes = null;
        x.held = false;
    }

    private int layerIndexOf(String id) {
        for (int i = 0; i < layers.size(); i++) {
            if (layers.get(i).id.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void insertBySeq(Stroke s) {
        int i = strokes.size();
        while (i > 0 && strokes.get(i - 1).seq > s.seq) {
            i--;
        }
        strokes.add(i, s);
    }

    private void removeLayerInto(Action x) {
        int idx = layerIndexOf(x.id);
        if (idx < 0 || layers.size() <= 1) {
            return;
        }
        x.index = idx;
        x.layer = layers.remove(idx);
        x.base = baseBitmaps.remove(x.id);
        ArrayList<Stroke> mine = new ArrayList<>();
        java.util.Iterator<Stroke> it = strokes.iterator();
        while (it.hasNext()) {
            Stroke s = it.next();
            if (x.id.equals(s.layerId)) {
                mine.add(s);
                it.remove();
            }
        }
        x.strokes = mine;
        x.held = true;
        if (selectedLayer > idx) {
            selectedLayer--;
        } else if (selectedLayer == idx) {
            selectedLayer = Math.max(0, idx - 1);
        }
        if (selectedLayer >= layers.size()) {
            selectedLayer = Math.max(0, layers.size() - 1);
        }
    }

    private void restoreLayerFrom(Action x) {
        if (x.layer == null) {
            return;
        }
        int idx = Math.max(0, Math.min(x.index, layers.size()));
        layers.add(idx, x.layer);
        if (x.base != null) {
            baseBitmaps.put(x.id, x.base);
        }
        if (x.strokes != null) {
            for (Stroke s : x.strokes) {
                insertBySeq(s);
            }
        }
        x.layer = null;
        x.base = null;
        x.strokes = null;
        x.held = false;
        selectedLayer = idx;
        rebuildLayer(x.id);
    }

    private void moveRaw(int from, int to) {
        if (!validLayer(from) || !validLayer(to) || from == to) {
            return;
        }
        DrawingLayer l = layers.remove(from);
        layers.add(to, l);
        if (selectedLayer == from) {
            selectedLayer = to;
        } else if (from < selectedLayer && to >= selectedLayer) {
            selectedLayer--;
        } else if (from > selectedLayer && to <= selectedLayer) {
            selectedLayer++;
        }
    }

    private void revertAction(Action x) {
        int i = layerIndexOf(x.id);
        switch (x.type) {
            case ACT_ADD: removeLayerInto(x); break;
            case ACT_DEL: restoreLayerFrom(x); break;
            case ACT_MOVE: moveRaw(x.b, x.a); break;
            case ACT_OPACITY: if (i >= 0) { layers.get(i).setOpacity(x.a); } break;
            case ACT_VIS: if (i >= 0) { layers.get(i).visible = (x.a == 1); } break;
            case ACT_LOCK: if (i >= 0) { layers.get(i).locked = (x.a == 1); } break;
            default: break;
        }
    }

    private void applyAction(Action x) {
        int i = layerIndexOf(x.id);
        switch (x.type) {
            case ACT_ADD: restoreLayerFrom(x); break;
            case ACT_DEL: removeLayerInto(x); break;
            case ACT_MOVE: moveRaw(x.a, x.b); break;
            case ACT_OPACITY: if (i >= 0) { layers.get(i).setOpacity(x.b); } break;
            case ACT_VIS: if (i >= 0) { layers.get(i).visible = (x.b == 1); } break;
            case ACT_LOCK: if (i >= 0) { layers.get(i).locked = (x.b == 1); } break;
            default: break;
        }
    }

    public boolean deleteLayer(int index) {
        if (!validLayer(index) || layers.size() <= 1) {
            return false;
        }
        Action x = new Action();
        x.type = ACT_DEL;
        x.id = layers.get(index).id;
        x.seq = ++seqCounter;
        x.group = groupId;
        x.time = System.currentTimeMillis();
        removeLayerInto(x);
        if (!x.held) {
            return false;
        }
        commitAction(x);
        logSnapBlank(x.id);
        x.snapped = true;
        pendingLog.add(simpleEvent("layer_delete"));
        rebuildAll();
        markChanged();
        invalidate();
        return true;
    }

    public boolean undo() {
        if (autoBusy || !canUndo()) {
            return false;
        }
        Stroke st = strokes.isEmpty() ? null : strokes.get(strokes.size() - 1);
        Action ac = actions.isEmpty() ? null : actions.get(actions.size() - 1);
        if (ac == null || (st != null && ac.seq < st.seq)) {
            return undoStroke();
        }
        int g = ac.group;
        while (!actions.isEmpty()) {
            Action x = actions.remove(actions.size() - 1);
            revertAction(x);
            if (x.snapped) { pendingLog.add(simpleEvent("undo")); }
            redoActions.add(x);
            if (g == 0 || actions.isEmpty() || actions.get(actions.size() - 1).group != g) {
                break;
            }
        }
        markChanged();
        invalidate();
        return true;
    }

    public boolean redo() {
        if (autoBusy || !canRedo()) {
            return false;
        }
        Stroke st = redoStack.isEmpty() ? null : redoStack.get(redoStack.size() - 1);
        Action ac = redoActions.isEmpty() ? null : redoActions.get(redoActions.size() - 1);
        if (ac == null || (st != null && st.seq < ac.seq)) {
            return redoStroke();
        }
        int g = ac.group;
        while (!redoActions.isEmpty()) {
            Action x = redoActions.remove(redoActions.size() - 1);
            applyAction(x);
            if (x.snapped) { pendingLog.add(simpleEvent("redo")); }
            actions.add(x);
            if (g == 0 || redoActions.isEmpty() || redoActions.get(redoActions.size() - 1).group != g) {
                break;
            }
        }
        markChanged();
        invalidate();
        return true;
    }

    private int tool = TOOL_PEN;
    private int brushIndex = -1;
    private int color = Color.BLACK;
    private float size = 6f;
    private float penSz = 6f, eraserSz = 6f;
    private int penOp = 255, eraserOp = 255, toolOpacity = 255;
    private int fillTolerance = 12, fillExpand = 1, fillGap = 0;
    private boolean fillAllLayers = true;

    private final Matrix matrix = new Matrix();
    private static final int KIND_LASSO_CUT = 9001;
    private final Matrix inverse = new Matrix();
    public interface LassoListener {
        void onLasso(float[] pts, int n, String layerId);
    }

    private LassoListener lassoListener;

    public void setLassoListener(LassoListener l) {
        lassoListener = l;
    }
    private final Paint drawPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private float lastDist = 0f;
    private float lastAng = 0f;

    private void storePair(MotionEvent e, int skip) {
        int a = -1;
        int b = -1;
        for (int i = 0; i < e.getPointerCount(); i++) {
            if (i == skip) { continue; }
            if (a < 0) { a = i; } else if (b < 0) { b = i; }
        }
        if (a >= 0 && b >= 0) {
            float dx = e.getX(b) - e.getX(a);
            float dy = e.getY(b) - e.getY(a);
            lastDist = (float) Math.hypot(dx, dy);
            lastAng = (float) Math.toDegrees(Math.atan2(dy, dx));
        }
    }

    private void applyTwoFingers(MotionEvent e) {
        float dx = e.getX(1) - e.getX(0);
        float dy = e.getY(1) - e.getY(0);
        float dist = (float) Math.hypot(dx, dy);
        float ang = (float) Math.toDegrees(Math.atan2(dy, dx));
        float cur = currentScale();
        if (lastDist > 1f && dist > 1f && cur > 0f) {
            float s = dist / lastDist;
            float target = cur * s;
            float max = fitScale * 4000f;
            float min = fitScale * 0.5f;
            if (target > max) { s = max / cur; }
            if (target < min) { s = min / cur; }
            float dAng = ang - lastAng;
            if (dAng > 180f) { dAng -= 360f; }
            if (dAng < -180f) { dAng += 360f; }
            matrix.postScale(s, s, lastFocusX, lastFocusY);
            matrix.postRotate(dAng, lastFocusX, lastFocusY);
        }
        lastDist = dist;
        lastAng = ang;
    }
    private final float[] values = new float[9];
    private final float[] pt = new float[2];

    private float fitScale = 1f;

    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint paperPaint = new Paint();
    private int paperMode = 0;
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PorterDuffXfermode clearMode =
            new PorterDuffXfermode(PorterDuff.Mode.CLEAR);

    private final Path scratchPath = new Path();
    private final PorterDuffXfermode dstOutMode =
            new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);

    private ScaleGestureDetector scaleDetector;
    public boolean pipetteOn = true;
    public boolean symmetry;
    private final Paint axisPaint = new Paint();
    private final Paint guidePaint = new Paint();
    public boolean guides;

    public void setGuides(boolean on) { guides = on; invalidate(); }

    public void setSymmetry(boolean on) { symmetry = on; invalidate(); }
    private float pdX, pdY;
    private float tipX, tipY;
    private boolean tipOn;
    private final Paint tipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path penShape = new android.graphics.Path();
    private float penLean, penLastX;
    private float penAngle = 28f, penScale = 1f, penTip = 26f;

    public void setPenStyle(float angle, float scale, float tip) {
        penAngle = angle;
        penScale = scale;
        penTip = tip;
        invalidate();
    }

    private void penPart(Canvas c, int col, float... p) {
        penShape.rewind();
        penShape.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) {
            penShape.lineTo(p[i], p[i + 1]);
        }
        penShape.close();
        tipPaint.setColor(col);
        c.drawPath(penShape, tipPaint);
    }

    /** Vrai crayon : la mine est sur le point dessine, le corps descend vers le doigt. */
    private void drawTip(Canvas c) {
        if (!tipOn || penLen <= 0f) { penLastX = Float.NaN; penLean = 0f; return; }
        float y = tipY - penLen;
        float dx = Float.isNaN(penLastX) ? 0f : tipX - penLastX;
        penLastX = tipX;
        penLean += (Math.max(-14f, Math.min(14f, dx * 0.7f)) - penLean) * 0.2f;
        float r = Math.max(3f, matrix.mapRadius(size * 0.5f));
        tipPaint.setStyle(Paint.Style.STROKE);
        tipPaint.setStrokeWidth(2f);
        tipPaint.setColor(0x99888888);
        c.drawCircle(tipX, y, r, tipPaint);
        tipPaint.setStyle(Paint.Style.FILL);
        float u = getResources().getDisplayMetrics().density;
        c.save();
        c.translate(tipX, y);
        c.rotate(penLean - penAngle);
        c.scale(u * penScale, u * penScale);
        float t = penTip, m = t * 0.35f;
        penPart(c, 0x33000000, 3, 4, 17, t + 2, 17, t + 134, 3, t + 134);
        penPart(c, 0xFFE8C08A, 0, 0, 9, t, -9, t);
        penPart(c, 0xFFC99A62, 0, 0, 9, t, 3, t - 3);
        penPart(c, 0xFF000000 | color, 0, 0, 3.2f, m, -3.2f, m);
        c.translate(0, t - 26);
        penPart(c, 0xFFFFD23F, -9, 26, -3, 23, -3, 132, -9, 132);
        penPart(c, 0xFFF2B21B, -3, 23, 3, 23, 3, 132, -3, 132);
        penPart(c, 0xFFC98A0C, 3, 23, 9, 26, 9, 132, 3, 132);
        penPart(c, 0xFFB9BEC6, -9, 132, 9, 132, 9, 146, -9, 146);
        penPart(c, 0xFF80868F, -9, 136, 9, 136, 9, 138, -9, 138);
        penPart(c, 0xFF80868F, -9, 141, 9, 141, 9, 143, -9, 143);
        penPart(c, 0xFFE9808F, -9, 146, 9, 146, 9, 156, 5, 160, -5, 160, -9, 156);
        c.restore();
    }

    private final Runnable pipetteRun = () -> {
        if (this.mode != MODE_DRAW) { return; }
        cancelStroke();
        this.mode = MODE_NONE;
        try {
            if (!this.matrix.invert(this.inverse)) { return; }
            float[] q = {pdX, pdY};
            this.inverse.mapPoints(q);
            Bitmap c = renderComposite();
            int x = Math.max(0, Math.min(c.getWidth() - 1, (int) q[0]));
            int y = Math.max(0, Math.min(c.getHeight() - 1, (int) q[1]));
            int px = c.getPixel(x, y);
            c.recycle();
            if ((px >>> 24) > 0) { setColor(px | 0xFF000000); }
        } catch (Throwable t) { return; }
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        invalidate();
        if (this.listener != null) { this.listener.onChanged(); }
    };
    private float penLen;
    private float stabK = 1f, stX, stY;
    public void setStabilizer(int lvl) {
        float[] k = {1f, 0.6f, 0.4f, 0.25f, 0.15f};
        stabK = k[Math.max(0, Math.min(4, lvl))];
    }
    private float penDy() { return penLen; }
    public void setPen(float px) { penLen = Math.max(0f, px); }
    private long tapT;
    private int tapMax;
    private float tapMove;

    /** Remplace le contenu d'un calque existant (utilisé par l'outil Cases). */
    public boolean replaceLayerContent(DrawingLayer l, Bitmap content) {
        if (l == null || content == null || content.isRecycled() || !layers.contains(l)
                || !l.isValid() || content.getWidth() != l.bitmap.getWidth()
                || content.getHeight() != l.bitmap.getHeight()) {
            return false;
        }
        Bitmap base = baseBitmaps.get(l.id);
        if (base == null || base.isRecycled()) {
            return false;
        }
        l.bitmap.eraseColor(Color.TRANSPARENT);
        new Canvas(l.bitmap).drawBitmap(content, 0f, 0f, null);
        base.eraseColor(Color.TRANSPARENT);
        new Canvas(base).drawBitmap(content, 0f, 0f, null);
        logSnap(l.id);
        markChanged();
        invalidate();
        return true;
    }

    private long snapSeq = 0;
    private final java.util.concurrent.atomic.AtomicInteger snapPending = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.ExecutorService snapIo =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    private void logSnapBlank(String layerId) {
        pendingLog.add("{\"t\":" + System.currentTimeMillis() + ",\"p\":" + logPage
                + ",\"a\":\"snap\",\"layer\":\"" + layerId + "\",\"f\":\"\"}");
    }

    private void logSnap(String layerId) {
        try {
            DrawingLayer l = findLayer(layerId);
            if (l == null || !l.isValid() || pageW <= 0 || pageH <= 0) {
                return;
            }
            float s = Math.min(1f, 1200f / Math.max(pageW, pageH));
            int sw = Math.max(1, Math.round(pageW * s));
            int sh = Math.max(1, Math.round(pageH * s));
            Bitmap sm;
            if (sw == l.bitmap.getWidth() && sh == l.bitmap.getHeight()) {
                sm = l.bitmap.copy(Bitmap.Config.ARGB_8888, false);
            } else {
                sm = Bitmap.createScaledBitmap(l.bitmap, sw, sh, true);
            }
            if (sm == null) {
                return;
            }
            if (snapPending.incrementAndGet() > 4) {
                snapPending.decrementAndGet();
                sm.recycle();
                return;
            }
            final Bitmap small = sm;
            java.io.File dir = new java.io.File(getContext().getFilesDir(), "tl_snaps");
            dir.mkdirs();
            final java.io.File f = new java.io.File(dir,
                    System.currentTimeMillis() + "_" + (++snapSeq) + ".png");
            snapIo.execute(() -> {
                try {
                    java.io.FileOutputStream o = new java.io.FileOutputStream(f);
                    small.compress(Bitmap.CompressFormat.PNG, 90, o);
                    o.close();
                } catch (Throwable ignored) {
                    // image non enregistrée : le rejeu l'ignorera
                }
                small.recycle();
                snapPending.decrementAndGet();
            });
            pendingLog.add("{\"t\":" + System.currentTimeMillis() + ",\"p\":" + logPage
                    + ",\"a\":\"snap\",\"layer\":\"" + layerId + "\",\"f\":\""
                    + f.getAbsolutePath() + "\""
                    + (l.name != null && l.name.startsWith("Image ") ? ",\"img\":1" : "") + "}");
        } catch (Throwable ignored) {
            // mémoire insuffisante : on saute cette image
        }
    }

    private void snapAdd(String id, String name) {
        if (name == null || name.startsWith("Image ")) {
            return;
        }
        logSnap(id);
        if (!actions.isEmpty()) {
            actions.get(actions.size() - 1).snapped = true;
        }
    }

    private float curX;
    private float curY;
    private boolean curShow;
    private final Paint curPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int a9 = ev.getActionMasked();
        if (a9 == MotionEvent.ACTION_DOWN
                || (a9 == MotionEvent.ACTION_MOVE && ev.getPointerCount() == 1)) {
            curX = ev.getX();
            curY = ev.getY();
            curShow = true;
        } else if (a9 == MotionEvent.ACTION_UP || a9 == MotionEvent.ACTION_CANCEL
                || a9 == MotionEvent.ACTION_POINTER_DOWN) {
            curShow = false;
            invalidate();
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void draw(Canvas c) {
        super.draw(c);
        if (!curShow || current == null || (tool != TOOL_PEN && tool != TOOL_ERASER)) {
            return;
        }
        float d9 = getResources().getDisplayMetrics().density;
        float r9 = Math.max(2f * d9, matrix.mapRadius(size / 2f));
        curPaint.setStyle(Paint.Style.STROKE);
        curPaint.setStrokeWidth(3f * d9);
        curPaint.setColor(0xFF000000);
        c.drawCircle(curX, curY, r9, curPaint);
        curPaint.setStrokeWidth(1.5f * d9);
        curPaint.setColor(0xFFFFFFFF);
        c.drawCircle(curX, curY, r9, curPaint);
    }

    /** Zoome la page autour d'un point (import d'image : deux doigts hors de l'image). */
    public void zoomPage(float f, float fx, float fy) {
        float[] v = new float[9];
        matrix.getValues(v);
        float s = v[Matrix.MSCALE_X];
        if (s <= 0f) {
            return;
        }
        float ns = Math.max(0.05f, Math.min(64f, s * f));
        float k = ns / s;
        matrix.postScale(k, k, fx, fy);
        invalidate();
    }

    /** Fait pivoter la page autour d'un point (import d'image, deux doigts hors de l'image). */
    public void rotatePage(float deg, float fx, float fy) {
        matrix.postRotate(deg, fx, fy);
        invalidate();
    }

    /** Déplace la page (utilisé par l'import d'image : trois doigts). */
    public void panBy(float dx, float dy) {
        matrix.postTranslate(dx, dy);
        invalidate();
    }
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
        applyToolValues();
    }

    public boolean toggleSketch() { DrawingLayer l = getSelectedLayer(); if (l == null) return false; l.sketch = !l.sketch; invalidate(); return l.sketch; }

    public void setColor(int color) {
        this.color = color;
    }

    public void setSize(float size) {
        this.size = Math.max(0.1f, size);
        if (tool == TOOL_ERASER) {
            eraserSz = this.size;
        } else {
            penSz = this.size;
        }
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
        return current == null && (!strokes.isEmpty() || !actions.isEmpty());
    }

    public boolean canRedo() {
        return current == null && (!redoStack.isEmpty() || !redoActions.isEmpty());
    }

    /**
     * Charge une ancienne page PNG dans un premier calque.
     * Compatible avec l'ancien système de projets.
     */
    public void setPage(Bitmap loaded, int width, int height, int pageIndex) {
        cancelAutoTrace();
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
        strokes.clear(); clearActions();
        clearRedo();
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
    /** Calque de trame le plus haut, réutilisé à chaque remplissage. */
    DrawingLayer calqueTrame() {
        for (int i = layers.size() - 1; i >= 0; i--) {
            DrawingLayer l = layers.get(i);
            if (l.name.startsWith("Trame") && l.visible && !l.locked) {
                return l;
            }
        }
        return null;
    }

    /** Image de la page sans les trames, pour que les points n'arrêtent pas le remplissage. */
    Bitmap snapshotSansTrame() {
        ArrayList<DrawingLayer> caches = new ArrayList<>();
        for (DrawingLayer l : layers) {
            if (l.visible && l.name.startsWith("Trame")) {
                l.visible = false;
                caches.add(l);
            }
        }
        Bitmap b = snapshot();
        for (DrawingLayer l : caches) {
            l.visible = true;
        }
        return b;
    }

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

        pushAction(ACT_ADD, id, 0, 0);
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

        if (layers.get(index).visible != visible) { pushAction(ACT_VIS, layers.get(index).id, visible ? 0 : 1, visible ? 1 : 0); }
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

        if (layers.get(index).locked != locked) { pushAction(ACT_LOCK, layers.get(index).id, locked ? 0 : 1, locked ? 1 : 0); }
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

        pushOpacity(layers.get(index).id, layers.get(index).opacity, opacity);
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
                duplicate.seq = ++seqCounter;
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

    private boolean deleteLayerOld(int index) {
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

        pushAction(ACT_MOVE, layer.id, from, to);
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

    private boolean undoStroke() {
        if (autoBusy) { return false; }
        if (!canUndo()) {
            return false;
        }

        Stroke stroke = strokes.remove(strokes.size() - 1); Stroke orig = null; if (stroke.twin) { if (!strokes.isEmpty()) { orig = strokes.remove(strokes.size() - 1); } }
        redoStack.add(stroke); if (orig != null) { redoStack.add(orig); pendingLog.add(simpleEvent("undo")); }

        rebuildAll();

        pendingLog.add(simpleEvent("undo"));
        markChanged();
        invalidate();

        return true;
    }

    private boolean redoStroke() {
        if (autoBusy) { return false; }
        if (!canRedo()) {
            return false;
        }

        Stroke stroke = redoStack.remove(redoStack.size() - 1);

        if (findLayer(stroke.layerId) == null) {
            return false;
        }

        if (stroke.seq == 0) { stroke.seq = ++seqCounter; }
        strokes.add(stroke);
        rebuildLayer(stroke.layerId);

        pendingLog.add(simpleEvent("redo")); if (!redoStack.isEmpty()) { Stroke tw = redoStack.get(redoStack.size() - 1); if (tw.twin) { redoStack.remove(redoStack.size() - 1); strokes.add(tw); rebuildLayer(tw.layerId); pendingLog.add(simpleEvent("redo")); } }
        markChanged();
        invalidate();

        return true;
    }

    public void clearAll() {
        if (autoBusy) { return; }
        DrawingLayer layer = getSelectedLayer();

        if (layer == null || layer.locked || current != null) {
            return;
        }

        Stroke stroke = new Stroke();
        stroke.layerId = layer.id;
        stroke.clear = true;

        if (stroke.seq == 0) { stroke.seq = ++seqCounter; }
        strokes.add(stroke);
        clearRedo();

        rebuildLayer(layer.id);

        pendingLog.add(simpleEvent("clear"));
        markChanged();
        invalidate();
    }

    // =========================================================
    // COMPOSITION ET RENDU
    // =========================================================

    private boolean previewing;
    private Bitmap previewFrame;
    private Runnable previewStop;

    /** Lecture de l'animation directement sur la toile. */
    public void showPreview(Bitmap frame, Runnable onTouchStop) {
        previewing = true;
        previewFrame = frame;
        previewStop = onTouchStop;
        invalidate();
    }

    public void hidePreview() {
        previewing = false;
        previewFrame = null;
        invalidate();
    }

    private Bitmap onionPrev;
    private Bitmap onionNext;

    public void setOnionFrames(Bitmap prev, Bitmap next) {
        onionPrev = prev;
        onionNext = next;
        invalidate();
    }

    public Bitmap exportBitmap() {
        return renderComposite();
    }

    private boolean paper; private Paint grain, speck;
    public void togglePaper() { paper = !paper; invalidate(); }
    private Paint tile(boolean light) { java.util.Random r = new java.util.Random(7); int[] p = new int[65536]; for (int i = 0; i < p.length; i++) { int g = 255 - r.nextInt(22); p[i] = light ? (r.nextInt(3) == 0 ? (60 + r.nextInt(100)) << 24 | 0xFFFFFF : 0) : Color.rgb(g, g - 2, g - 7); } Paint q = new Paint(); q.setShader(new android.graphics.BitmapShader(Bitmap.createBitmap(p, 256, 256, Bitmap.Config.ARGB_8888), android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)); if (!light) q.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.MULTIPLY)); return q; }
    private void drawPaper(Canvas c) { if (!paper) return; if (grain == null) { grain = tile(false); speck = tile(true); } c.drawRect(0, 0, pageW, pageH, speck); c.drawRect(0, 0, pageW, pageH, grain); Paint l = new Paint(); l.setShader(new android.graphics.LinearGradient(0, 0, pageW, pageH, new int[]{0x00000000, 0x00000000, 0x22000000, 0x00000000, 0x18000000}, new float[]{0f, .46f, .5f, .54f, 1f}, android.graphics.Shader.TileMode.CLAMP)); c.drawRect(0, 0, pageW, pageH, l); }

    private Bitmap renderComposite() {
        Bitmap result = Bitmap.createBitmap(
                pageW,
                pageH,
                Bitmap.Config.ARGB_8888
        );

        Canvas canvas = new Canvas(result);
        if (paperMode == 0) { canvas.drawColor(Color.WHITE); } else if (paperMode == 2) { canvas.drawColor(0xFF404040); }

        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

        for (DrawingLayer layer : layers) {
            if (!layer.visible || layer.sketch || !layer.isValid()) {
                continue;
            }

            paint.setAlpha(layer.sketch ? layer.opacity / 2 : layer.opacity); paint.setColorFilter(layer.sketch ? DrawingLayer.SKETCH_FILTER : null);
            paint.setXfermode(layer.xfermode());
            canvas.drawBitmap(layer.bitmap, 0f, 0f, paint);
        }

        paint.setAlpha(255); paint.setColorFilter(null);

        if (current != null) {
            DrawingLayer active = getSelectedLayer();

            if (active != null && active.visible) {
                configurePaint(current, true);
                drawStroke(canvas, current); if (symmetry) { if (current.kind == 0) { drawStroke(canvas, mirrorOf(current)); } }
                strokePaint.setXfermode(null);
            }
        }

        drawPaper(canvas);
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
        canvas.drawColor(0xFFBFBFBF);

        if (layers.isEmpty()) {
            return;
        }

        canvas.save();
        canvas.concat(matrix);

        canvas.drawRect(0f, 0f, pageW, pageH, paperPaint);

        if (previewing) {
            if (previewFrame != null) {
                canvas.drawBitmap(previewFrame, null,
                        new android.graphics.RectF(0f, 0f, pageW, pageH), null);
            }
            canvas.restore();
            return;
        }

        Paint paint = drawPaint;
        paint.setFilterBitmap(mode != MODE_TRANSFORM);

        for (DrawingLayer layer : layers) {
            if (!layer.visible || !layer.isValid()) {
                continue;
            }

            paint.setAlpha(layer.sketch ? layer.opacity / 2 : layer.opacity); paint.setColorFilter(layer.sketch ? DrawingLayer.SKETCH_FILTER : null);
            paint.setXfermode(layer.xfermode());
            drawLayerLive(canvas, layer, paint);
        }

        paint.setAlpha(255); paint.setColorFilter(null);
        if (onionPrev != null) canvas.drawBitmap(onionPrev, null, new android.graphics.RectF(0f, 0f, pageW, pageH), null);
        if (onionNext != null) canvas.drawBitmap(onionNext, null, new android.graphics.RectF(0f, 0f, pageW, pageH), null);
        if (filterPreview != null) canvas.drawBitmap(filterPreview, null, new android.graphics.RectF(0f, 0f, pageW, pageH), null);

        if (current != null) {
            DrawingLayer active = getSelectedLayer();

            if (active != null && active.visible && current.kind != 0) {
                configurePaint(current, true);
                canvas.save();
                canvas.clipRect(0f, 0f, pageW, pageH);
                drawStroke(canvas, current); if (symmetry) { if (current.kind == 0) { drawStroke(canvas, mirrorOf(current)); } }
                canvas.restore();
                strokePaint.setXfermode(null);
            }
        }

        drawPaper(canvas);
        canvas.restore();
        if (guides && pageW > 0 && pageH > 0) {
            guidePaint.setStyle(Paint.Style.STROKE);
            guidePaint.setStrokeWidth(0f);
            guidePaint.setColor(0x99808080);
            canvas.save();
            canvas.concat(matrix);
            float safe = pageW * 0.06f, edge = pageW * 0.02f;
            canvas.drawRect(safe, safe, pageW - safe, pageH - safe, guidePaint);
            guidePaint.setPathEffect(new android.graphics.DashPathEffect(new float[]{10f, 10f}, 0f));
            canvas.drawRect(edge, edge, pageW - edge, pageH - edge, guidePaint);
            guidePaint.setPathEffect(null);
            canvas.restore();
        }
        if (symmetry) { axisPaint.setColor(0x99000000); canvas.save(); canvas.concat(matrix); canvas.drawLine(pageW / 2f, 0f, pageW / 2f, pageH, axisPaint); canvas.restore(); }
        drawTip(canvas);
    }

    // =========================================================
    // GESTES TACTILES
    // =========================================================

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (previewing) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && previewStop != null) {
                previewStop.run();
            }
            return true;
        }
        if (layers.isEmpty()) {
            return false;
        }


        int am0 = event.getActionMasked();
        if (am0 == MotionEvent.ACTION_DOWN) { pdX = event.getX(); pdY = event.getY(); if (pipetteOn) { postDelayed(pipetteRun, 700); }; }
        else if (am0 == MotionEvent.ACTION_MOVE) { if (Math.abs(event.getX() - pdX) + Math.abs(event.getY() - pdY) > 24) { removeCallbacks(pipetteRun); } }
        else { removeCallbacks(pipetteRun); }
        tipX = event.getX(); tipY = event.getY(); tipOn = am0 != MotionEvent.ACTION_UP && am0 != MotionEvent.ACTION_CANCEL; if (penLen > 0f) { invalidate(); }
        switch (event.getActionMasked()) {

            case MotionEvent.ACTION_DOWN:
                tapT = event.getEventTime(); tapMax = 1; tapMove = 0;
                if (autoBusy) { mode = MODE_NONE; break; }
                mode = MODE_DRAW;
                startStroke(event.getX(), event.getY() - penDy());
                break;

            case MotionEvent.ACTION_POINTER_DOWN:
                tapMax = Math.max(tapMax, event.getPointerCount());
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
                                event.getHistoricalY(i) - penDy()
                        );
                    }

                    addPoint(event.getX(), event.getY() - penDy());
                    invalidate();

                } else if (mode == MODE_TRANSFORM
                        && event.getPointerCount() >= 2) {

                    float fx = (event.getX(0) + event.getX(1)) / 2f;
                    float fy = (event.getY(0) + event.getY(1)) / 2f;
applyTwoFingers(event);

                    matrix.postTranslate(
                            fx - lastFocusX,
                            fy - lastFocusY
                    );

                    tapMove += Math.abs(fx - lastFocusX) + Math.abs(fy - lastFocusY);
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
                if (mode == MODE_TRANSFORM) { if (event.getEventTime() - tapT < 300 && tapMove < 30) { if (tapMax == 2) { undo(); } else if (tapMax >= 3) { redo(); } } postInvalidateDelayed(60); }
                if (mode == MODE_DRAW && current != null) {
                    addPoint(event.getX(), event.getY() - penDy());
                    commitStroke();
                    performClick();
                }

                mode = MODE_NONE;
                break;

            case MotionEvent.ACTION_CANCEL:
                if (mode == MODE_TRANSFORM) { postInvalidateDelayed(60); }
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
storePair(event, skipIndex);
        }
    }

    private float currentScale() {
        matrix.getValues(values);
        return (float) Math.hypot(values[Matrix.MSCALE_X], values[Matrix.MSKEW_Y]);
    }

    // =========================================================
    // TRAITS

    public void setBrush(int index) {
        brushIndex = index;
    }

    public int getBrush() {
        return brushIndex;
    }

    private void drawPixelStroke(Canvas canvas, Stroke s, int fixedCell) {
        int cell = fixedCell > 0 ? fixedCell : Math.max(1, Math.round(s.width));
        Paint.Style style = strokePaint.getStyle();
        boolean aa = strokePaint.isAntiAlias();
        android.graphics.MaskFilter mask = strokePaint.getMaskFilter();
        strokePaint.setStyle(Paint.Style.FILL);
        strokePaint.setAntiAlias(false);
        strokePaint.setMaskFilter(null);
        java.util.HashSet<Long> done = new java.util.HashSet<>();
        int x = (int) Math.floor(s.pts[0] / cell), y = (int) Math.floor(s.pts[1] / cell);
        for (int i = 0; i + 1 < s.n; i += 2) {
            int tx = (int) Math.floor(s.pts[i] / cell), ty = (int) Math.floor(s.pts[i + 1] / cell);
            int dx = Math.abs(tx - x), dy = -Math.abs(ty - y), sx = x < tx ? 1 : -1, sy = y < ty ? 1 : -1;
            int err = dx + dy;
            while (true) {
                if (done.add(((long) x << 32) | (y & 0xffffffffL))) {
                    canvas.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, strokePaint);
                }
                if (x == tx && y == ty) break;
                int e2 = 2 * err;
                if (e2 >= dy) { err += dy; x += sx; }
                if (e2 <= dx) { err += dx; y += sy; }
            }
        }
        strokePaint.setStyle(style);
        strokePaint.setAntiAlias(aa);
        strokePaint.setMaskFilter(mask);
    }

    private volatile Bitmap toneMask; private volatile int toneMaskIdx = -1, toneBuilding = -1; private Bitmap toneMaskFor(final int idx) { Bitmap m = toneMask; if (m != null && toneMaskIdx == idx && m.getWidth() == pageW && m.getHeight() == pageH) { return m; } final int w = pageW, h = pageH; if (w <= 0 || h <= 0 || toneBuilding == idx) { return null; } toneBuilding = idx; new Thread(() -> { try { int cell = Math.max(6, Math.min(w, h) / 120); Bitmap nm = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8); java.nio.ByteBuffer bb = java.nio.ByteBuffer.allocate(nm.getByteCount()); int stride = nm.getRowBytes(); for (int y = 0; y < h; y++) { for (int x = 0; x < w; x++) { if (ExtraTools.toneAt(idx, x, y, cell)) { bb.put(y * stride + x, (byte) 255); } } } bb.rewind(); nm.copyPixelsFromBuffer(bb); toneMask = nm; toneMaskIdx = idx; } catch (Throwable t) { } toneBuilding = -1; postInvalidate(); }).start(); return null; } private void drawBrushStroke(Canvas canvas, Stroke stroke) { java.util.List<Brush> all = BrushLibrary.all(); Brush tb = stroke.brush >= 0 && stroke.brush < all.size() ? all.get(stroke.brush) : null; if (tb != null && tb.tone >= 0) { Bitmap m = toneMaskFor(tb.tone); if (m != null) { strokePaint.setShader(new android.graphics.BitmapShader(m, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)); } try { drawBrushStroke0(canvas, stroke); } finally { strokePaint.setShader(null); } return; } drawBrushStroke0(canvas, stroke); }
    private void drawBrushStroke0(Canvas canvas, Stroke stroke) {
        java.util.List<Brush> all = BrushLibrary.all();
        if (stroke.brush < 0 || stroke.brush >= all.size()) {
            return;
        }
        Brush b = all.get(stroke.brush);
        if (b.pixel) { drawPixelStroke(canvas, stroke, b.pixelCell); return; }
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
        float total = 0f, traveled = 0f;
        for (int i = 2; i + 1 < stroke.n; i += 2) {
            total += (float) Math.hypot(stroke.pts[i] - stroke.pts[i - 2], stroke.pts[i + 1] - stroke.pts[i - 1]);
        }
        boolean live = stroke == current;

        stampScale = taperAt(b, size, 0f, total, live);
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
                    stampScale = taperAt(b, size, traveled + d, total, live);
                    brushStamp(canvas, stroke, b, rnd,
                            lastX + dx * t, lastY + dy * t, angle);
                    d += step;
                }
                carry = dist - (d - step);
                lastX = x;
                lastY = y;
                traveled += dist;
            }
        }
        stampScale = 1f;

        strokePaint.setStyle(oldStyle);
    }

    private float stampScale = 1f;

    /** Facteur de taille selon la position le long du trait (pointe fine au debut et a la fin). */
    private static float taperAt(Brush b, float size, float pos, float total, boolean live) {
        if (total < size) {
            return 1f;
        }
        float f = 1f;
        if (b.taperIn > 0f) {
            f = Math.min(f, b.tipMin + (1f - b.tipMin) * Math.min(1f, pos / (b.taperIn * size)));
        }
        if (b.taperOut > 0f && !live) {
            f = Math.min(f, b.tipMin + (1f - b.tipMin) * Math.min(1f, (total - pos) / (b.taperOut * size)));
        }
        return Math.max(0.05f, f);
    }

    private void brushStamp(Canvas canvas, Stroke stroke, Brush b,
                            java.util.Random rnd, float x, float y, float angle) {
        float base = Math.max(1f, stroke.width);
        float s = base * b.sizeScale;
        if (b.sizeJitter > 0f) {
            s *= 1f - b.sizeJitter * rnd.nextFloat();
        }
        s *= stampScale;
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
        current.opacity = toolOpacity;
        current.eraser = tool == TOOL_ERASER;
        current.kind = tool >= TOOL_BLUR ? tool : 0;
        current.brush = brushIndex;
        current.seed = System.nanoTime();
        if (current.kind == 0 && !current.eraser) {
            current.source = autoColorSource;
        }

        if (!matrix.invert(inverse)) {
            current = null;
            return;
        }

        addPoint(sx, sy);
        invalidate();
    }

    private void addPoint(float sx, float sy) {
        if (stabK < 1f && current != null) {
            if (current.n < 2) { stX = sx; stY = sy; }
            else { stX += (sx - stX) * stabK; stY += (sy - stY) * stabK; sx = stX; sy = stY; }
        }
        if (current == null) {
            return;
        }

        pt[0] = sx;
        pt[1] = sy;
        inverse.mapPoints(pt);

        if (shapeType != SHAPE_FREE && current.kind == 0) {
            shapePoint(pt[0], pt[1]);
            return;
        }

        if (current.n >= 2) {
            float dx = pt[0] - current.pts[current.n - 2];
            float dy = pt[1] - current.pts[current.n - 1];

            if (dx * dx + dy * dy < 0.0001f) {
                return;
            }
        }

        current.add(pt[0], pt[1]);
    }

    // FORMES : ligne, rectangle, ellipse (trait normal : undo, symetrie, pinceaux OK)
    public static final int SHAPE_FREE = 0, SHAPE_LINE = 1, SHAPE_RECT = 2, SHAPE_ELLIPSE = 3;
    private int shapeType = SHAPE_FREE;
    private float shX, shY;

    public void setShape(int type) { shapeType = type; }

    public int getShape() { return shapeType; }

    private void shapePoint(float x, float y) {
        if (current.n == 0) {
            shX = x;
            shY = y;
            current.add(x, y);
            return;
        }
        current.n = 0;
        if (shapeType == SHAPE_LINE) {
            current.add(shX, shY);
            current.add(x, y);
        } else if (shapeType == SHAPE_RECT) {
            float[] c = {shX, shY, x, shY, x, y, shX, y, shX, shY};
            for (int i = 0; i < c.length; i += 2) {
                current.add(c[i], c[i + 1]);
                current.add(c[i], c[i + 1]);
            }
        } else {
            float cx = (shX + x) / 2f, cy = (shY + y) / 2f;
            float rx = Math.abs(x - shX) / 2f, ry = Math.abs(y - shY) / 2f;
            for (int i = 0; i <= 72; i++) {
                double a = i * Math.PI * 2 / 72;
                current.add(cx + (float) Math.cos(a) * rx, cy + (float) Math.sin(a) * ry);
            }
        }
    }

    private Stroke mirrorOf(Stroke s) {
        Stroke m = new Stroke();
        m.layerId = s.layerId; m.color = s.color; m.width = s.width; m.eraser = s.eraser;
        m.opacity = s.opacity; m.brush = s.brush; m.kind = s.kind; m.seed = s.seed + 1;
        m.pts = new float[Math.max(2, s.n)];
        for (int i = 0; i + 1 < s.n; i += 2) { m.pts[i] = pageW - s.pts[i]; m.pts[i + 1] = s.pts[i + 1]; }
        m.n = s.n;
        m.twin = true;
        m.source = s.source;
        return m;
    }

    /** Trace des points ecran avec le pinceau actuel (sans stabilisateur). */
    public boolean strokeFromPoints(float[] xy) {
        if (current != null || xy.length < 2) {
            return false;
        }
        float k = stabK;
        stabK = 1f;
        startStroke(xy[0], xy[1]);
        boolean ok = current != null;
        if (ok) {
            for (int i = 2; i + 1 < xy.length; i += 2) {
                addPoint(xy[i], xy[i + 1]);
            }
            commitStroke();
        }
        stabK = k;
        return ok;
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

        if (stroke.kind == TOOL_LASSO) {
            if (lassoListener != null && stroke.n >= 6) {
                lassoListener.onLasso(stroke.pts.clone(), stroke.n, stroke.layerId);
            }
            invalidate();
            return;
        }

        if (stroke.kind == TOOL_FILL && !prepareFill(stroke, layer)) {
            invalidate();
            return;
        }
        if (stroke.seq == 0) { stroke.seq = ++seqCounter; }
        strokes.add(stroke);
        clearRedo();

        rebuildLayer(stroke.layerId);

        if (stroke.kind < TOOL_BLUR) { pendingLog.add(strokeEvent(stroke)); } else { logSnap(stroke.layerId); } if (symmetry) { if (stroke.kind == 0) { Stroke mir = mirrorOf(stroke); mir.seq = ++seqCounter; strokes.add(mir); rebuildLayer(mir.layerId); pendingLog.add(strokeEvent(mir)); } }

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
                strokePaint.setAlpha(stroke.opacity);
            } else {
                strokePaint.setXfermode(clearMode);
                strokePaint.setColor(Color.TRANSPARENT);
                if (stroke.opacity < 255) {
                    strokePaint.setXfermode(dstOutMode);
                    strokePaint.setColor(Color.BLACK);
                    strokePaint.setAlpha(stroke.opacity);
                }
            }
        } else {
            strokePaint.setXfermode(null);
            strokePaint.setColor(stroke.color);
            strokePaint.setAlpha(Math.round(Color.alpha(stroke.color) * stroke.opacity / 255f));
        }
    }

    private Bitmap autoColorSource;
    private final Paint sourcePaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    /** Active ou coupe les couleurs automatiques ; renvoie le nouvel etat. */
    public boolean toggleAutoColor() {
        if (autoColorSource != null) {
            autoColorSource = null;
            return false;
        }
        try {
            autoColorSource = renderComposite();
        } catch (OutOfMemoryError e) {
            return false;
        }
        addLayer("Couleurs auto");
        return true;
    }

    private void drawStroke(Canvas canvas, Stroke stroke) {
        if (stroke.source == null || stroke.n < 2) {
            drawPlainStroke(canvas, stroke);
            return;
        }
        drawAutoColorStroke(canvas, stroke);
    }

    // Couleurs auto : le trait prend la couleur MOYENNE de l'image sous le pinceau (aplats), sans copier l'image ; le blanc est ignore
    private void drawAutoColorStroke(Canvas canvas, Stroke s) {
        int np = s.n / 2;
        float step = Math.max(s.width * 0.8f, 6f);
        int start = 0;
        float acc = 0f;
        for (int p = 0; p < np; p++) {
            if (p > 0) {
                acc += (float) Math.hypot(s.pts[2 * p] - s.pts[2 * p - 2], s.pts[2 * p + 1] - s.pts[2 * p - 1]);
            }
            if (p == np - 1 || acc >= step) {
                autoChunk(canvas, s, start, p);
                start = p;
                acc = 0f;
            }
        }
    }

    private void autoChunk(Canvas canvas, Stroke s, int a, int b) {
        float mx = 0f, my = 0f;
        for (int i = a; i <= b; i++) { mx += s.pts[2 * i]; my += s.pts[2 * i + 1]; }
        int cnt = b - a + 1;
        int col = averageColor(s.source, mx / cnt, my / cnt, Math.max(s.width / 2f, 3f));
        if (col == 0) {
            return;
        }
        Stroke c = new Stroke();
        c.layerId = s.layerId; c.width = s.width; c.opacity = s.opacity; c.brush = s.brush;
        c.kind = s.kind; c.seed = s.seed; c.twin = s.twin; c.color = col;
        c.pts = new float[Math.max(2, cnt * 2)];
        System.arraycopy(s.pts, a * 2, c.pts, 0, cnt * 2);
        c.n = cnt * 2;
        drawPlainStroke(canvas, c);
    }

    /** Moyenne des pixels non blancs autour de (cx, cy) ; 0 si presque rien de colore. */
    private static int averageColor(Bitmap bmp, float cx, float cy, float r) {
        long sr = 0, sg = 0, sb = 0;
        int n = 0;
        for (int gy = -2; gy <= 2; gy++) {
            for (int gx = -2; gx <= 2; gx++) {
                int x = Math.round(cx + gx * r / 2f), y = Math.round(cy + gy * r / 2f);
                if (x < 0 || y < 0 || x >= bmp.getWidth() || y >= bmp.getHeight()) { continue; }
                int px = bmp.getPixel(x, y);
                int pr = Color.red(px), pg = Color.green(px), pb = Color.blue(px);
                if (Color.alpha(px) < 128 || (pr > 235 && pg > 235 && pb > 235)) { continue; }
                sr += pr; sg += pg; sb += pb; n++;
            }
        }
        if (n < 4) {
            return 0;
        }
        return Color.rgb((int) (sr / n), (int) (sg / n), (int) (sb / n));
    }

    private void drawLayerLive(Canvas canvas, DrawingLayer layer, Paint paint) {
        if (current == null || current.kind != 0 || layer != getSelectedLayer()) {
            canvas.drawBitmap(layer.bitmap, 0f, 0f, paint);
            return;
        }
        int save = canvas.saveLayer(0f, 0f, pageW, pageH, paint);
        canvas.clipRect(0f, 0f, pageW, pageH);
        canvas.drawBitmap(layer.bitmap, 0f, 0f, null);
        configurePaint(current, false);
        drawStroke(canvas, current);
        if (symmetry) drawStroke(canvas, mirrorOf(current));
        strokePaint.setXfermode(null);
        canvas.restoreToCount(save);
    }

    private void drawPlainStroke(Canvas canvas, Stroke stroke) {
        if (stroke.kind >= TOOL_BLUR) { drawSpecialPreview(canvas, stroke); return; }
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

        if (stroke.kind >= TOOL_BLUR) { applySpecial(canvas, bitmap, stroke); return; }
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
        copy.opacity = source.opacity;
        copy.fillData = source.fillData;
        copy.clear = source.clear;
        copy.brush = source.brush;
        copy.kind = source.kind;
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

    /** Découpe la zone du lasso dans le calque et retourne son contenu (rogné à la zone). */
    public Bitmap cutLasso(float[] pts, int n, String layerId) {
        DrawingLayer layer = findLayer(layerId);
        if (layer == null || layer.locked || !layer.isValid() || n < 6 || current != null) {
            return null;
        }
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int i = 0; i + 1 < n; i += 2) {
            minX = Math.min(minX, pts[i]);
            maxX = Math.max(maxX, pts[i]);
            minY = Math.min(minY, pts[i + 1]);
            maxY = Math.max(maxY, pts[i + 1]);
        }
        int l = Math.max(0, (int) Math.floor(minX));
        int t = Math.max(0, (int) Math.floor(minY));
        int r = Math.min(layer.bitmap.getWidth(), (int) Math.ceil(maxX));
        int b = Math.min(layer.bitmap.getHeight(), (int) Math.ceil(maxY));
        if (r - l < 2 || b - t < 2) {
            return null;
        }
        Bitmap out;
        try {
            out = Bitmap.createBitmap(r - l, b - t, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            return null;
        }
        Path path = new Path();
        path.moveTo(pts[0], pts[1]);
        for (int i = 2; i + 1 < n; i += 2) {
            path.lineTo(pts[i], pts[i + 1]);
        }
        path.close();
        path.offset(-l, -t);
        Canvas c = new Canvas(out);
        c.save();
        c.clipPath(path);
        c.drawBitmap(layer.bitmap, -l, -t, null);
        c.restore();

        Stroke s = new Stroke();
        s.layerId = layerId;
        s.kind = KIND_LASSO_CUT;
        s.pts = Arrays.copyOf(pts, n);
        s.n = n;
        if (s.seq == 0) { s.seq = ++seqCounter; }
        strokes.add(s);
        clearRedo();
        rebuildLayer(layerId);
        logSnap(layerId);
        trimHistory();
        markChanged();
        invalidate();
        return out;
    }

    /** Ajoute une image centrée et ajustée à la page sur un nouveau calque. */
    public boolean addFittedLayer(String name, Bitmap src) {
        if (pageW <= 0 || pageH <= 0 || src == null) {
            return false;
        }
        Bitmap page = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888);
        float e = Math.min(pageW / (float) src.getWidth(), pageH / (float) src.getHeight());
        float w = src.getWidth() * e, h = src.getHeight() * e;
        float x = (pageW - w) / 2f, y = (pageH - h) / 2f;
        new android.graphics.Canvas(page).drawBitmap(src, null,
                new android.graphics.RectF(x, y, x + w, y + h),
                new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
        return addImageLayer(name, page);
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

        pushAction(ACT_ADD, id, 0, 0);
        snapAdd(id, name);
        pendingLog.add(simpleEvent("layer_add"));
        markChanged();
        invalidate();

        return true;
    }

    // =========================================================
    // OUTILS : FLOU, ESTOMPE, REMPLISSAGE, LASSO, TRACÉ AUTOMATIQUE
    // =========================================================

    private static final int KIND_AUTO = 6;

    private final android.os.Handler autoHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Paint fxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean autoBusy;
    private int autoToken;
    private Stroke autoStroke;
    private int autoPos;
    private int autoStep;
    private int autoSpeed = 1;
    public void setAutoSpeed(int s) { autoSpeed = Math.max(0, Math.min(3, s)); }
    private boolean autoHasPrev;
    private float autoPrevX;
    private float autoPrevY;
    private float autoMidX;
    private float autoMidY;

    /** Applique un trait spécial (flou, estompe, remplissage, lasso, tracé auto) sur un calque. */
    private void applySpecial(Canvas canvas, Bitmap bitmap, Stroke s) {
        switch (s.kind) {
            case TOOL_BLUR:
                ToolFx.blur(bitmap, s.pts, s.n, s.width);
                break;
            case TOOL_SMUDGE:
                ToolFx.smudge(bitmap, s.pts, s.n, s.width);
                break;
            case TOOL_FILL:
                if (s.n >= 2) {
                    if (s.fillData != null) {
                        FillEngine.apply(bitmap, s.fillData, s.color, s.opacity);
                    } else {
                        ToolFx.fill(bitmap, s.pts[s.n - 2], s.pts[s.n - 1], s.color);
                    }
                }
                break;
            case KIND_LASSO_CUT:
                cutPath(canvas, s);
                break;
            case TOOL_LASSO:
                fillLasso(canvas, s);
                break;
            case KIND_AUTO:
                drawAuto(canvas, s);
                break;
            default:
                break;
        }
    }

    private void cutPath(Canvas canvas, Stroke s) {
        if (s.n < 6) {
            return;
        }
        Path path = new Path();
        path.moveTo(s.pts[0], s.pts[1]);
        for (int i = 2; i + 1 < s.n; i += 2) {
            path.lineTo(s.pts[i], s.pts[i + 1]);
        }
        path.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setXfermode(clearMode);
        canvas.drawPath(path, p);
    }

    private void fillLasso(Canvas canvas, Stroke s) {
        if (s.n < 6) {
            return;
        }
        fxPaint.setStyle(Paint.Style.FILL);
        fxPaint.setColor(s.color);
        Path path = new Path();
        path.moveTo(s.pts[0], s.pts[1]);
        for (int i = 2; i + 1 < s.n; i += 2) {
            path.lineTo(s.pts[i], s.pts[i + 1]);
        }
        path.close();
        canvas.drawPath(path, fxPaint);
    }

    private void setupAutoPaint(Stroke s) {
        fxPaint.setStyle(Paint.Style.STROKE);
        fxPaint.setColor(s.color);
        fxPaint.setStrokeWidth(Math.max(1f, s.width));
        fxPaint.setStrokeCap(Paint.Cap.ROUND);
        fxPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    private void drawAuto(Canvas canvas, Stroke s) {
        setupAutoPaint(s);
        Path path = new Path();
        boolean has = false;
        float px = 0f;
        float py = 0f;
        for (int i = 0; i + 1 < s.n; i += 2) {
            float x = s.pts[i];
            float y = s.pts[i + 1];
            if (Float.isNaN(x)) {
                if (has) {
                    path.lineTo(px, py);
                }
                has = false;
                continue;
            }
            if (!has) {
                path.moveTo(x, y);
                has = true;
            } else {
                path.quadTo(px, py, (x + px) / 2f, (y + py) / 2f);
            }
            px = x;
            py = y;
        }
        if (has) {
            path.lineTo(px, py);
        }
        canvas.drawPath(path, fxPaint);
    }

    /** Aperçu pendant que le doigt dessine (le résultat réel est calculé au relâchement). */
    private void drawSpecialPreview(Canvas canvas, Stroke s) {
        if (s.n < 2) {
            return;
        }
        if (s.kind == TOOL_FILL) {
            fxPaint.setStyle(Paint.Style.STROKE);
            fxPaint.setStrokeWidth(2f);
            fxPaint.setColor(0xFF3B82F6);
            canvas.drawCircle(s.pts[s.n - 2], s.pts[s.n - 1], 10f, fxPaint);
            return;
        }
        Path path = new Path();
        path.moveTo(s.pts[0], s.pts[1]);
        if (s.n == 2) {
            path.lineTo(s.pts[0] + 0.01f, s.pts[1]);
        }
        for (int i = 2; i + 1 < s.n; i += 2) {
            path.lineTo(s.pts[i], s.pts[i + 1]);
        }
        fxPaint.setStyle(Paint.Style.STROKE);
        fxPaint.setStrokeCap(Paint.Cap.ROUND);
        fxPaint.setStrokeJoin(Paint.Join.ROUND);
        if (s.kind == TOOL_LASSO) {
            fxPaint.setStyle(Paint.Style.FILL); fxPaint.setColor(0x333B82F6); canvas.drawPath(path, fxPaint); fxPaint.setStyle(Paint.Style.STROKE);
            fxPaint.setStrokeWidth(2f);
            fxPaint.setColor(0xFF3B82F6);
            canvas.drawPath(path, fxPaint);
            return;
        }
        fxPaint.setStrokeWidth(Math.max(8f, s.width * 2f));
        fxPaint.setColor(0x33808080);
        canvas.drawPath(path, fxPaint);
    }

    private int autoTotal, autoDone;

    /** Progression du tracé auto en % (0-100), ou -1 pendant l'analyse. */
    public int autoProgress() {
        if (!autoBusy || autoTotal <= 0) {
            return -1;
        }
        int cur = autoStroke == null ? 0 : autoPos;
        return Math.min(100, (int) ((autoDone + cur) * 100L / autoTotal));
    }

    public boolean isAutoTracing() {
        return autoBusy;
    }

    /**
     * Tracé automatique : détecte les contours de ce qui est visible (l'image importée) et les
     * dessine progressivement sur le calque sélectionné. Retourne false si c'est impossible.
     */
    private final java.util.ArrayList<ColorPass.Part> autoQueue = new java.util.ArrayList<>();
    private boolean autoFills = true;
    private String autoLastTag, autoLayerId;
    private TraceAlgorithm.Mode autoMode = TraceAlgorithm.Mode.FILLS_LINES;
    public void setAutoMode(TraceAlgorithm.Mode m) { autoMode = m; }

    public void setAutoFills(boolean on) {
        autoFills = on;
    }

    private void beginNextAuto(int token, String layerId) {
        if (autoQueue.isEmpty()) {
            return;
        }
        ColorPass.Part p = autoQueue.remove(0);
        autoBusy = true;
        if (p.tag != null && !p.tag.equals(autoLastTag) && addLayer(p.tag)) {
            autoLastTag = p.tag;
            DrawingLayer nl = getSelectedLayer();
            autoLayerId = nl == null ? null : nl.id;
        }
        String lid = (p.tag != null && autoLayerId != null) ? autoLayerId : layerId;
        beginAutoAnimation(token, lid, p.color, p.width, java.util.Arrays.copyOf(p.pts, p.n));
    }

    private Bitmap filterPreview;
    private float[] filterGray;
    private int filterW;
    private int filterH;
    private int filterToken;

    /** Aperçu en direct du filtre de tracé (mode lu dans TracePrep.mode) ; k < 0 ferme l'aperçu. */
    public void traceFilterPreview(final int k) {
        final int token = ++filterToken;
        if (k < 0) {
            filterPreview = null;
            filterGray = null;
            invalidate();
            return;
        }
        Bitmap c0 = null;
        if (filterGray == null) {
            try {
                c0 = renderComposite();
            } catch (OutOfMemoryError e) {
                return;
            }
        }
        final Bitmap comp = c0;
        new Thread(() -> {
            try {
                if (comp != null) {
                    float sc = Math.min(1f, 800f / Math.max(comp.getWidth(), comp.getHeight()));
                    int ww = Math.max(1, Math.round(comp.getWidth() * sc));
                    int hh = Math.max(1, Math.round(comp.getHeight() * sc));
                    Bitmap s = Bitmap.createScaledBitmap(comp, ww, hh, true);
                    int[] px = new int[ww * hh];
                    s.getPixels(px, 0, ww, 0, 0, ww, hh);
                    float[] gg = new float[ww * hh];
                    for (int i = 0; i < gg.length; i++) {
                        int p = px[i];
                        float a = (p >>> 24) / 255f;
                        float lum = 0.299f * ((p >> 16) & 255) + 0.587f * ((p >> 8) & 255) + 0.114f * (p & 255);
                        gg[i] = lum * a + 255f * (1f - a);
                    }
                    filterW = ww;
                    filterH = hh;
                    filterGray = gg;
                }
                float[] g = filterGray;
                if (g == null) {
                    return;
                }
                int w = filterW;
                int h = filterH;
                float[] o = TracePrep.run(g, w, h);
                int[] out = new int[w * h];
                for (int i = 0; i < out.length; i++) {
                    int v = Math.max(0, Math.min(255, (int) o[i]));
                    out[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
                }
                final Bitmap b = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
                post(() -> {
                    if (token == filterToken) {
                        filterPreview = b;
                        invalidate();
                    }
                });
            } catch (Throwable t) {
                // Aperçu abandonné : le tracé reste possible.
            }
        }).start();
    }

    public boolean startAutoTrace() {
        if (autoBusy || current != null) {
            return false;
        }
        DrawingLayer layer = getSelectedLayer();
        if (layer == null || layer.locked || !layer.visible || !layer.isValid()) {
            return false;
        }
        final Bitmap composite;
        try {
            composite = renderComposite();
        } catch (OutOfMemoryError e) {
            return false;
        }
        final String layerId = layer.id;
        final int traceColor = color;
        final float traceWidth = size;
        final int pw = pageW;
        final int ph = pageH;
        autoBusy = true;
        final int token = ++autoToken; autoTotal = 0; autoDone = 0;
        autoLastTag = null;
        autoLayerId = null;
        autoQueue.clear();
        final android.graphics.Path zoneCopy = autoZone == null ? null : new android.graphics.Path(autoZone);
        final boolean zoneIn = autoZoneInside;
        autoZone = null;
        new Thread(() -> {
            float[] result;
            try {
                result = AutoTracer.trace(composite, pw, ph);
                if (zoneCopy != null) {
                    try {
                        result = ZoneFilter.filter(result, zoneCopy, pw, ph, zoneIn);
                    } catch (Throwable t2) {
                        result = new float[0];
                    }
                }
            } catch (Throwable t) {
                result = new float[0];
            }
            java.util.ArrayList<ColorPass.Part> fills = new java.util.ArrayList<>();
            if (autoFills && zoneCopy == null) {
                try {
                    fills = TraceAlgorithm.run(autoMode, composite, pw, ph, traceColor, traceWidth);
                } catch (Throwable t3) {
                    fills = new java.util.ArrayList<>();
                }
            }
            composite.recycle();
            final float[] pts = result;
            final java.util.ArrayList<ColorPass.Part> fillsF = fills;
            autoHandler.post(() -> {
                if (token != autoToken) {
                    return;
                }
                autoQueue.clear();
                autoQueue.addAll(fillsF);
                if (pts.length > 0) {
                    ColorPass.Part line = new ColorPass.Part();
                    line.color = traceColor;
                    line.width = traceWidth;
                    line.tag = TraceAlgorithm.layered(autoMode) ? "Contours" : null;
                    line.pts = pts;
                    line.n = pts.length;
                    if (TraceStyle.style == 0) {
                        autoQueue.add(line);
                    } else {
                        autoQueue.addAll(TraceStyle.build(pts, traceColor, traceWidth, TraceAlgorithm.layered(autoMode)));
                    }
                }
                autoDone = 0; autoTotal = 0; for (ColorPass.Part q : autoQueue) { autoTotal += q.n; } if (autoQueue.isEmpty()) { autoTotal = pts.length; }
                if (autoQueue.isEmpty()) {
                    beginAutoAnimation(token, layerId, traceColor, traceWidth, pts);
                } else {
                    beginNextAuto(token, layerId);
                }
            });
        }).start();
        return true;
    }

    private void beginAutoAnimation(int token, String layerId, int c, float w, float[] pts) {
        if (token != autoToken || !autoBusy) {
            return;
        }
        DrawingLayer layer = findLayer(layerId);
        if (pts.length == 0 || layer == null || layer.locked || !layer.isValid()) {
            autoBusy = false;
            if (pts.length == 0) {
                android.widget.Toast.makeText(getContext(), "Aucun contour détecté.",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
            return;
        }
        Stroke s = new Stroke();
        s.layerId = layerId;
        s.color = c;
        s.width = w;
        s.kind = KIND_AUTO;
        s.pts = pts;
        s.n = pts.length;
        autoStroke = s;
        autoPos = 0;
        autoHasPrev = false;
        int base = Math.max(3, (pts.length / 2) / 150); autoStep = autoSpeed == 0 ? Math.max(1, base / 3) : autoSpeed == 2 ? base * 3 : autoSpeed == 3 ? base * 8 : base;
        autoHandler.post(autoTick);
    }

    private android.graphics.Path autoZone;
    private boolean autoZoneInside = true;

    /** Limite le prochain tracé automatique à l'intérieur ou à l'extérieur d'une zone (coordonnées page). */
    public void setAutoZone(float[] xy, int n, boolean inside) {
        if (xy == null || n < 6) {
            autoZone = null;
            return;
        }
        android.graphics.Path z = new android.graphics.Path();
        z.moveTo(xy[0], xy[1]);
        for (int i = 2; i + 1 < n; i += 2) {
            z.lineTo(xy[i], xy[i + 1]);
        }
        z.close();
        autoZone = z;
        autoZoneInside = inside;
    }

    public void clearAutoZone() {
        autoZone = null;
    }

    private final Runnable autoTick = new Runnable() {
        @Override
        public void run() {
            Stroke s = autoStroke;
            if (!autoBusy || s == null) {
                return;
            }
            DrawingLayer layer = findLayer(s.layerId);
            if (layer == null || layer.locked || !layer.isValid()) {
                cancelAutoTrace();
                return;
            }
            Canvas canvas = new Canvas(layer.bitmap);
            setupAutoPaint(s);
            Path seg = new Path();
            int budget = autoStep;
            while (budget > 0 && autoPos + 1 < s.n) {
                float x = s.pts[autoPos];
                float y = s.pts[autoPos + 1];
                autoPos += 2;
                budget--;
                if (Float.isNaN(x)) {
                    if (autoHasPrev) {
                        seg.reset();
                        seg.moveTo(autoMidX, autoMidY);
                        seg.lineTo(autoPrevX, autoPrevY);
                        canvas.drawPath(seg, fxPaint);
                    }
                    autoHasPrev = false;
                    continue;
                }
                if (!autoHasPrev) {
                    autoPrevX = x;
                    autoPrevY = y;
                    autoMidX = x;
                    autoMidY = y;
                    autoHasPrev = true;
                } else {
                    float mx = (x + autoPrevX) / 2f;
                    float my = (y + autoPrevY) / 2f;
                    seg.reset();
                    seg.moveTo(autoMidX, autoMidY);
                    seg.quadTo(autoPrevX, autoPrevY, mx, my);
                    canvas.drawPath(seg, fxPaint);
                    autoMidX = mx;
                    autoMidY = my;
                    autoPrevX = x;
                    autoPrevY = y;
                }
            }
            if (autoPos + 1 >= s.n) {
                finishAutoTrace();
            } else {
                invalidate();
                autoHandler.postDelayed(this, 16);
            }
        }
    };

    private void finishAutoTrace() {
        if (autoStroke != null) { autoDone += autoStroke.n; }
        Stroke s = autoStroke;
        autoStroke = null;
        autoBusy = false;
        if (s == null) {
            return;
        }
        DrawingLayer layer = findLayer(s.layerId);
        if (layer == null || layer.locked) {
            invalidate();
            return;
        }
        if (s.seq == 0) { s.seq = ++seqCounter; }
        strokes.add(s);
        clearRedo();
        rebuildLayer(s.layerId);
        logSnap(s.layerId);
        trimHistory();
        markChanged();
        invalidate();
        if (!autoQueue.isEmpty()) {
            beginNextAuto(autoToken, s.layerId);
        }
    }

    /** Arrête le tracé automatique et enlève ce qui était déjà dessiné. */
    public void cancelAutoTrace() {
        if (!autoBusy) {
            return;
        }
        autoToken++;
        autoQueue.clear();
        autoHandler.removeCallbacks(autoTick);
        String id = autoStroke != null ? autoStroke.layerId : null;
        autoStroke = null;
        autoBusy = false;
        if (id != null) {
            rebuildLayer(id);
        }
        invalidate();
    }

    // =========================================================
    // SAUVEGARDE / CHARGEMENT DES CALQUES
    // =========================================================

    /** Charge une page avec tous ses calques (ordre : bas vers haut). */
    public void setPageLayers(List<DrawingLayer> loaded, int selected,
                              int width, int height, int pageIndex) {
        cancelAutoTrace();
        releaseLayers();

        pageW = width;
        pageH = height;
        logPage = pageIndex;

        if (loaded != null) {
            for (DrawingLayer src : loaded) {
                if (src == null || !src.isValid()) {
                    continue;
                }
                addLayerInternal(src.id, src.name, src.bitmap);
                DrawingLayer l = layers.get(layers.size() - 1);
                l.visible = src.visible;
                l.locked = src.locked;
                l.alphaLocked = src.alphaLocked;
                l.setOpacity(src.opacity);
                l.blendMode = src.blendMode;
            }
        }
        if (layers.isEmpty()) {
            addLayerInternal("layer_1", "Calque 1",
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888));
        }

        selectedLayer = Math.max(0, Math.min(selected, layers.size() - 1));
        strokes.clear(); clearActions();
        clearRedo();
        pendingLog.clear();
        current = null;
        mode = MODE_NONE;
        dirty = false;

        fitToView();
        invalidate();
    }

    /** Copie indépendante de tous les calques, pour enregistrer sans bloquer le dessin. */
    public List<DrawingLayer> snapshotLayers() {
        try {
            List<DrawingLayer> out = new ArrayList<>();
            for (DrawingLayer l : layers) {
                DrawingLayer c = l.duplicate(l.id, l.name);
                if (c == null) {
                    continue;
                }
                c.locked = l.locked;
                out.add(c);
            }
            return out;
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    // =========================================================
    // OPTIONS SUPPLÉMENTAIRES DES CALQUES
    // =========================================================

    public boolean setLayerBlendMode(int index, int mode) {
        if (!validLayer(index)) {
            return false;
        }
        layers.get(index).blendMode = Math.max(0, mode);
        markChanged();
        invalidate();
        return true;
    }

    private void dropStrokesOf(String id) {
        java.util.Iterator<Stroke> it = strokes.iterator();
        while (it.hasNext()) {
            if (id.equals(it.next().layerId)) {
                it.remove();
            }
        }
        it = redoStack.iterator();
        while (it.hasNext()) {
            if (id.equals(it.next().layerId)) {
                it.remove();
            }
        }
    }

    /** Efface tout le contenu d'un calque (non annulable). */
    public void setPaperMode(int m) {
        paperMode = m;
        paperPaint.setColor(m == 0 ? Color.WHITE : (m == 1 ? Color.TRANSPARENT : 0xFF404040));
        invalidate();
    }

    public int getPaperMode() {
        return paperMode;
    }

    public boolean flipLayer(int index, boolean horizontal) {
        if (!validLayer(index) || current != null) {
            return false;
        }
        DrawingLayer layer = layers.get(index);
        if (layer.locked || !layer.isValid()) {
            return false;
        }
        dropStrokesOf(layer.id);
        android.graphics.Matrix mx = new android.graphics.Matrix();
        if (horizontal) {
            mx.setScale(-1f, 1f, layer.bitmap.getWidth() / 2f, 0f);
        } else {
            mx.setScale(1f, -1f, 0f, layer.bitmap.getHeight() / 2f);
        }
        Bitmap src = layer.bitmap.copy(Bitmap.Config.ARGB_8888, false);
        layer.bitmap.eraseColor(Color.TRANSPARENT);
        new Canvas(layer.bitmap).drawBitmap(src, mx, null);
        src.recycle();
        pendingLog.add(simpleEvent("layer_flip"));
        markChanged();
        invalidate();
        return true;
    }

    public boolean clearLayer(int index) {
        if (!validLayer(index) || current != null) {
            return false;
        }
        DrawingLayer layer = layers.get(index);
        if (layer.locked || !layer.isValid()) {
            return false;
        }
        dropStrokesOf(layer.id);
        layer.bitmap.eraseColor(Color.TRANSPARENT);
        Bitmap base = baseBitmaps.get(layer.id);
        if (base != null && !base.isRecycled()) {
            base.eraseColor(Color.TRANSPARENT);
        }
        pendingLog.add(simpleEvent("layer_clear"));
        markChanged();
        invalidate();
        return true;
    }

    /** Fusionne le calque avec celui du dessous (non annulable). */
    public boolean mergeLayerDown(int index) {
        if (!validLayer(index) || index < 1 || current != null) {
            return false;
        }
        DrawingLayer top = layers.get(index);
        DrawingLayer low = layers.get(index - 1);
        if (!top.isValid() || !low.isValid() || low.locked) {
            return false;
        }
        if (top.visible) {
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            p.setAlpha(top.opacity);
            p.setXfermode(top.xfermode());
            new Canvas(low.bitmap).drawBitmap(top.bitmap, 0f, 0f, p);
        }
        Bitmap newBase = low.bitmap.copy(Bitmap.Config.ARGB_8888, true);
        if (newBase == null) {
            return false;
        }
        dropStrokesOf(top.id);
        dropStrokesOf(low.id);
        Bitmap oldBase = baseBitmaps.put(low.id, newBase);
        if (oldBase != null && !oldBase.isRecycled()) {
            oldBase.recycle();
        }
        Bitmap topBase = baseBitmaps.remove(top.id);
        if (topBase != null && !topBase.isRecycled()) {
            topBase.recycle();
        }
        layers.remove(index);
        top.release();
        selectedLayer = index - 1;
        pendingLog.add(simpleEvent("layer_merge"));
        markChanged();
        invalidate();
        return true;
    }

    // =========================================================
    // RÉGLAGES TAILLE / OPACITÉ PAR OUTIL (stylo, gomme)
    // =========================================================

    private void applyToolValues() {
        if (tool == TOOL_ERASER) {
            size = eraserSz;
            toolOpacity = eraserOp;
        } else {
            size = penSz;
            toolOpacity = penOp;
        }
    }

    public void setToolOpacity(int value) {
        toolOpacity = Math.max(1, Math.min(255, value));
        if (tool == TOOL_ERASER) {
            eraserOp = toolOpacity;
        } else {
            penOp = toolOpacity;
        }
    }

    public boolean isEraser() {
        return tool == TOOL_ERASER;
    }

    public int getToolOpacity() {
        return toolOpacity;
    }

    public float getToolSize() {
        return size;
    }

    public int getPageWidth() {
        return pageW;
    }

    public int getPageHeight() {
        return pageH;
    }

    public float getPenSize() {
        return penSz;
    }

    public float getEraserSize() {
        return eraserSz;
    }

    public int getPenOpacity() {
        return penOp;
    }

    public int getEraserOpacity() {
        return eraserOp;
    }

    public void setToolSettings(float pSize, int pOp, float eSize, int eOp) {
        penSz = Math.max(1f, pSize);
        eraserSz = Math.max(1f, eSize);
        penOp = Math.max(1, Math.min(255, pOp));
        eraserOp = Math.max(1, Math.min(255, eOp));
        applyToolValues();
    }

    /** Couleur actuellement choisie pour dessiner. */
    public int getToolColor() {
        return color;
    }

    // =========================================================
    // REMPLISSAGE PRÉCIS
    // =========================================================

    public void setFillOptions(int tolerance, int expand, int gap, boolean allLayers) {
        fillTolerance = Math.max(0, Math.min(100, tolerance));
        fillExpand = Math.max(0, Math.min(5, expand));
        fillGap = Math.max(0, Math.min(6, gap));
        fillAllLayers = allLayers;
    }

    public boolean isFillToolActive() {
        return tool == TOOL_FILL;
    }

    /** Calcule la zone à remplir une seule fois, au relâchement du doigt. */
    private boolean prepareFill(Stroke stroke, DrawingLayer layer) {
        if (stroke.n < 2 || !layer.isValid()) {
            return false;
        }
        int sx = (int) Math.floor(stroke.pts[stroke.n - 2]);
        int sy = (int) Math.floor(stroke.pts[stroke.n - 1]);
        int w = pageW;
        int h = pageH;
        if (sx < 0 || sy < 0 || sx >= w || sy >= h
                || layer.bitmap.getWidth() != w || layer.bitmap.getHeight() != h) {
            return false;
        }
        Bitmap comp = null;
        try {
            int[] target = new int[w * h];
            layer.bitmap.getPixels(target, 0, w, 0, 0, w, h);
            int[] ref = target;
            if (fillAllLayers) {
                comp = renderComposite();
                ref = new int[w * h];
                comp.getPixels(ref, 0, w, 0, 0, w, h);
            }
            int tol = Math.round(fillTolerance * 2.55f);
            byte[] data = FillEngine.compute(ref, target, w, h, sx, sy,
                    tol, fillExpand, fillGap);
            if (data == null) {
                return false;
            }
            stroke.fillData = data;
            return true;
        } catch (OutOfMemoryError e) {
            return false;
        } finally {
            if (comp != null) {
                comp.recycle();
            }
        }
    }
}
