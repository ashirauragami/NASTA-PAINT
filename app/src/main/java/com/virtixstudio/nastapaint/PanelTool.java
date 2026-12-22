package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Diviseur de cases (comme Ibis Paint) : un trait coupe une case en deux. */
final class PanelTool {

    private boolean dragging;
    private float pxv;
    private float pyv;
    private android.view.View previewView;

    private void invPrev() {
        if (previewView != null) {
            previewView.invalidate();
        }
    }

    private void attachPreview() {
        if (previewView != null || !(dv.getParent() instanceof FrameLayout)) {
            return;
        }
        FrameLayout par = (FrameLayout) dv.getParent();
        previewView = new Preview(a);
        par.addView(previewView, par.indexOfChild(dv) + 1,
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void detachPreview() {
        dragging = false;
        if (previewView != null && previewView.getParent() instanceof ViewGroup) {
            ((ViewGroup) previewView.getParent()).removeView(previewView);
        }
        previewView = null;
    }

    private class Preview extends android.view.View {
        private final Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);

        Preview(android.content.Context ctx) {
            super(ctx);
            setClickable(false);
            setFocusable(false);
        }

        private void poly(Canvas c, List<PointF> pts, int fill) {
            Path path = new Path();
            for (int i = 0; i < pts.size(); i++) {
                PointF q = pts.get(i);
                if (i == 0) {
                    path.moveTo(q.x, q.y);
                } else {
                    path.lineTo(q.x, q.y);
                }
            }
            path.close();
            fp.setStyle(Paint.Style.FILL);
            fp.setColor(fill);
            c.drawPath(path, fp);
            fp.setStyle(Paint.Style.STROKE);
            fp.setStrokeWidth(Math.max(1, vals[0]));
            fp.setStrokeJoin(Paint.Join.MITER);
            fp.setColor(0xFF000000);
            c.drawPath(path, fp);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (!dragging || Math.hypot(pxv - sx, pyv - sy) < dp(24)) {
                return;
            }
            Matrix m = dv.importViewMatrix();
            Matrix inv = new Matrix();
            if (m == null || !m.invert(inv)) {
                return;
            }
            float[] p = {sx, sy, pxv, pyv};
            inv.mapPoints(p);
            float x0 = p[0], y0 = p[1], x1 = p[2], y1 = p[3];
            float mx = (x0 + x1) / 2f;
            float my = (y0 + y1) / 2f;
            float dx = x1 - x0;
            float dy = y1 - y0;
            double ang = Math.abs(Math.toDegrees(Math.atan2(dy, dx)));
            if (ang < 4 || ang > 176) {
                dx = 1;
                dy = 0;
            } else if (Math.abs(ang - 90) < 4) {
                dx = 0;
                dy = 1;
            }
            float len = (float) Math.hypot(dx, dy);
            boolean ok = len != 0;
            ArrayList<PointF> pa = null;
            ArrayList<PointF> pb = null;
            if (ok) {
                float nx = -dy / len;
                float ny = dx / len;
                int idx = -1;
                for (int i = 0; i < cases.size(); i++) {
                    if (contains(cases.get(i), x0, y0)) {
                        idx = i;
                        break;
                    }
                }
                if (idx < 0) {
                    for (int i = 0; i < cases.size(); i++) {
                        if (contains(cases.get(i), mx, my)) {
                            idx = i;
                            break;
                        }
                    }
                }
                if (idx < 0) {
                    ok = false;
                } else {
                    float off = vals[1] / 2f;
                    pa = clip(cases.get(idx), mx, my, nx, ny, off, 1);
                    pb = clip(cases.get(idx), mx, my, nx, ny, off, -1);
                    ok = area(pa) >= 400 && area(pb) >= 400;
                }
            }
            if (ok) {
                c.save();
                c.concat(m);
                poly(c, pa, 0x6642A5F5);
                poly(c, pb, 0x6666BB6A);
                c.restore();
            }
            float d = getResources().getDisplayMetrics().density;
            fp.setStyle(Paint.Style.STROKE);
            fp.setStrokeWidth(2f * d);
            fp.setColor(ok ? 0xFFFFFFFF : 0xFFFF3B30);
            c.drawLine(sx, sy, pxv, pyv, fp);
        }
    }

    private static PanelTool current;
    private static PanelTool last;

    private final Activity a;
    private final DrawingView dv;
    private final float density;
    private int[] vals = new int[4];
    private int frameColor = 0xFF000000;
    private LinearLayout setPanel;
    private ArrayList<ArrayList<PointF>> cases = new ArrayList<>();
    private final ArrayList<ArrayList<ArrayList<PointF>>> history = new ArrayList<>();
    private DrawingLayer layer;
    private LinearLayout bar;
    private float sx, sy;
    private boolean multi;

    private static final java.util.HashMap<Integer, Integer> avant = new java.util.HashMap<>();
    private static void barres(Activity a, boolean montrer) {
        for (int id : new int[]{R.id.bottomBar, R.id.barToggle, R.id.btnToggleBars, R.id.fillBar, R.id.pageBar}) {
            android.view.View v = a.findViewById(id);
            if (v == null) continue;
            if (montrer) {
                Integer e = avant.remove(id);
                if (e != null) v.setVisibility(e);
            } else {
                if (!avant.containsKey(id)) avant.put(id, v.getVisibility());
                v.setVisibility(android.view.View.GONE);
            }
        }
    }

    static void start(Activity a, DrawingView dv) {
        if (dv.importPageW() <= 0 || dv.importPageH() <= 0) {
            Toast.makeText(a, "Page non prête.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (current != null) {
            current.finish();
        }
        if (last != null && last.a == a && last.dv == dv && last.layer != null && dv.getLayers().contains(last.layer)) {
            current = last;
            barres(a, false); current.resume();
            return;
        }
        current = new PanelTool(a, dv);
        barres(a, false); current.askFrame();
    }

    private PanelTool(Activity a, DrawingView dv) {
        this.a = a;
        this.dv = dv;
        this.density = a.getResources().getDisplayMetrics().density;
    }

    private int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    // ---------------- Réglages ----------------

    private android.widget.TextView askChip, askBubble;

    private void clearAsk() {
        for (android.view.View v : new android.view.View[]{askChip, askBubble})
            if (v != null && v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
        askChip = null;
        askBubble = null;
    }

    private android.widget.TextView pill(String s) {
        android.widget.TextView t = new android.widget.TextView(a);
        t.setText(s);
        t.setTextColor(0xFFFFFFFF);
        t.setPadding(dp(16), dp(10), dp(16), dp(10));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0xF0222222);
        g.setCornerRadius(dp(18));
        t.setBackground(g);
        return t;
    }

    private void askFrame() {
        final ViewGroup root = (ViewGroup) a.findViewById(android.R.id.content);
        askChip = pill("Cases sélectionné : touche la page   ✕");
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = dp(72);
        root.addView(askChip, lp);
        askChip.setOnClickListener(v -> { finish(); });
        dv.setOnTouchListener((v, e) -> {
            if (e.getPointerCount() > 1) return false;
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                if (askBubble != null) root.removeView(askBubble);
                int[] o = new int[2];
                root.getLocationOnScreen(o);
                askBubble = pill("Ajouter un cadre");
                FrameLayout.LayoutParams b = new FrameLayout.LayoutParams(-2, -2);
                b.leftMargin = Math.max(0, Math.min((int) e.getRawX() - o[0] - dp(70), root.getWidth() - dp(160)));
                b.topMargin = Math.max(0, (int) e.getRawY() - o[1] - dp(56));
                root.addView(askBubble, b);
                askBubble.setOnClickListener(x -> {
                    clearAsk();
                    dv.setOnTouchListener(null);
                    showSettings();
                });
            }
            return true;
        });
    }

    private void showSettings() {
        int w = dv.importPageW();
        int h = dv.importPageH();
        vals[0] = Math.max(3, w / 300);
        vals[1] = Math.max(8, w / 60);
        vals[2] = Math.max(10, w / 20);
        vals[3] = Math.max(10, w / 20);
        frameColor = 0xFF000000;

        ViewGroup content = (ViewGroup) a.findViewById(android.R.id.content);
        setPanel = new LinearLayout(a);
        setPanel.setOrientation(LinearLayout.VERTICAL);
        setPanel.setPadding(dp(14), dp(10), dp(14), dp(14));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xEE000000);
        bg.setStroke(dp(2), 0xFFFF1E1E);
        float r = dp(18);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        setPanel.setBackground(bg);

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = new TextView(a);
        title.setText("Ajouter un Cadre");
        title.setTextColor(0xFFFF1E1E);
        title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView no = new TextView(a);
        no.setText("✕");
        no.setTextColor(0xFFFFFFFF);
        no.setTextSize(24);
        no.setPadding(dp(14), 0, dp(14), 0);
        no.setOnClickListener(v -> cancelSettings());
        TextView ok = new TextView(a);
        ok.setText("✓");
        ok.setTextColor(0xFFFF1E1E);
        ok.setTextSize(24);
        ok.setPadding(dp(14), 0, dp(6), 0);
        ok.setOnClickListener(v -> confirmSettings());
        head.addView(no);
        head.addView(ok);
        setPanel.addView(head);

        addSeek(setPanel, "Espace horizontal", Math.max(40, w / 4), 2);
        addSeek(setPanel, "Espace vertical", Math.max(40, h / 4), 3);
        addSeek(setPanel, "Épaisseur du Cadre", Math.max(10, w / 60), 0);

        TextView cl = new TextView(a);
        cl.setText("Couleur de la bordure");
        cl.setTextColor(0xFFFFFFFF);
        cl.setPadding(0, dp(10), 0, dp(4));
        setPanel.addView(cl);
        LinearLayout sw = new LinearLayout(a);
        int[] cols = {0xFF000000, 0xFFFF1E1E, 0xFFFFFFFF};
        for (final int col : cols) {
            View v = new View(a);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setColor(col);
            g.setStroke(dp(2), 0xFFFF1E1E);
            g.setCornerRadius(dp(6));
            v.setBackground(g);
            v.setOnClickListener(x -> { frameColor = col; buildFrame(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(56), dp(32));
            lp.rightMargin = dp(10);
            sw.addView(v, lp);
        }
        setPanel.addView(sw);

        content.addView(setPanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));
        buildFrame();
    }

    private void buildFrame() {
        int w = dv.importPageW();
        int h = dv.importPageH();
        int mh = Math.min(vals[2], w / 3);
        int mv = Math.min(vals[3], h / 3);
        ArrayList<PointF> r = new ArrayList<>();
        r.add(new PointF(mh, mv));
        r.add(new PointF(w - mh, mv));
        r.add(new PointF(w - mh, h - mv));
        r.add(new PointF(mh, h - mv));
        cases.clear();
        history.clear();
        cases.add(r);
        render();
    }

    private void removeSetPanel() {
        if (setPanel != null && setPanel.getParent() instanceof ViewGroup) {
            ((ViewGroup) setPanel.getParent()).removeView(setPanel);
        }
        setPanel = null;
    }

    private void cancelSettings() {
        removeSetPanel();
        if (layer != null) {
            int idx = dv.getLayers().indexOf(layer);
            if (idx >= 0) {
                dv.deleteLayer(idx);
            }
            layer = null;
        }
        current = null;
    }

    private void confirmSettings() {
        removeSetPanel();
        arm();
        showBar();
        Toast.makeText(a, "Trace un trait à travers une case pour la couper.",
                Toast.LENGTH_LONG).show();
    }

    private void addSeek(LinearLayout root, final String label, int max, final int slot) {
        final TextView t = new TextView(a);
        t.setTextColor(0xFFFFFFFF);
        t.setText(label + " : " + vals[slot] + " px");
        t.setPadding(0, dp(8), 0, 0);
        root.addView(t);
        SeekBar s = new SeekBar(a);
        s.setMax(max);
        s.setProgress(Math.min(vals[slot], max));
        s.getProgressDrawable().setColorFilter(0xFFFF1E1E, android.graphics.PorterDuff.Mode.SRC_IN);
        s.getThumb().setColorFilter(0xFFFF1E1E, android.graphics.PorterDuff.Mode.SRC_IN);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean user) {
                vals[slot] = (slot == 0) ? Math.max(1, p) : p;
                t.setText(label + " : " + vals[slot] + " px");
                if (user) {
                    buildFrame();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) { }

            @Override
            public void onStopTrackingTouch(SeekBar sb) { }
        });
        root.addView(s);
    }

    // ---------------- Démarrage ----------------

    private void begin() {
        int w = dv.importPageW();
        int h = dv.importPageH();
        int m = Math.min(vals[2], Math.min(w, h) / 3);
        ArrayList<PointF> r = new ArrayList<>();
        r.add(new PointF(m, m));
        r.add(new PointF(w - m, m));
        r.add(new PointF(w - m, h - m));
        r.add(new PointF(m, h - m));
        cases.clear();
        history.clear();
        layer = null;
        cases.add(r);
        render();
        arm();
        showBar();
        Toast.makeText(a, "Trace un trait à travers une case pour la couper.",
                Toast.LENGTH_LONG).show();
    }

    // ---------------- Dessin du calque ----------------

    private void render() {
        int w = dv.importPageW();
        int h = dv.importPageH();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(frameColor);
        p.setStrokeWidth(vals[0]);
        p.setStrokeJoin(Paint.Join.MITER);
        for (ArrayList<PointF> poly : cases) {
            Path path = new Path();
            for (int i = 0; i < poly.size(); i++) {
                PointF q = poly.get(i);
                if (i == 0) {
                    path.moveTo(q.x, q.y);
                } else {
                    path.lineTo(q.x, q.y);
                }
            }
            path.close();
            c.drawPath(path, p);
        }
        if (layer != null && dv.getLayers().contains(layer) && dv.replaceLayerContent(layer, bmp)) {
            bmp.recycle();
            return;
        }
        if (layer != null) {
            List<DrawingLayer> ls = dv.getLayers();
            int idx = ls.indexOf(layer);
            if (idx >= 0) {
                dv.deleteLayer(idx);
            }
        }
        if (dv.addImageLayer("Cases", bmp)) {
            layer = dv.getSelectedLayer();
        } else {
            Toast.makeText(a, "Impossible de créer le calque Cases.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------- Toucher ----------------

    private void resume() {
        arm();
        showBar();
        Toast.makeText(a, "Cadre existant : trace un trait à travers une case pour la couper.", Toast.LENGTH_LONG).show();
    }

    private void arm() {
        attachPreview();
        dv.setOnTouchListener((v, e) -> {
            int act = e.getActionMasked();
            if (e.getPointerCount() > 1 || act == MotionEvent.ACTION_POINTER_DOWN
                    || act == MotionEvent.ACTION_POINTER_UP) {
                multi = true;
                dragging = false;
                invPrev();
            }
            if (multi) {
                dv.onTouchEvent(e);
                if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                    multi = false;
                }
                return true;
            }
            if (act == MotionEvent.ACTION_DOWN) {
                sx = e.getX();
                sy = e.getY();
                pxv = sx;
                pyv = sy;
                dragging = true;
                invPrev();
            } else if (act == MotionEvent.ACTION_CANCEL) {
                dragging = false;
                invPrev();
            } else if (act == MotionEvent.ACTION_MOVE) {
                pxv = e.getX();
                pyv = e.getY();
                invPrev();
            } else if (act == MotionEvent.ACTION_UP) {
                dragging = false;
                invPrev();
                cut(sx, sy, e.getX(), e.getY());
            }
            return true;
        });
    }

    private float[] toPage(float x0, float y0, float x1, float y1) {
        Matrix m = dv.importViewMatrix();
        if (m == null) {
            return null;
        }
        int w = dv.importPageW();
        int h = dv.importPageH();
        float[] p = {x0, y0, x1, y1};
        Matrix inv = new Matrix();
        if (m.invert(inv)) {
            inv.mapPoints(p);
            float mx = (p[0] + p[2]) / 2f;
            float my = (p[1] + p[3]) / 2f;
            if (mx >= 0 && my >= 0 && mx < w && my < h) {
                return p;
            }
        }
        float[] f = {x0, y0, x1, y1};
        m.mapPoints(f);
        float fx = (f[0] + f[2]) / 2f;
        float fy = (f[1] + f[3]) / 2f;
        if (fx >= 0 && fy >= 0 && fx < w && fy < h) {
            return f;
        }
        return p;
    }

    private void cut(float vx0, float vy0, float vx1, float vy1) {
        if (Math.hypot(vx1 - vx0, vy1 - vy0) < dp(24)) {
            pick(vx0, vy0);
            return;
        }
        float[] p = toPage(vx0, vy0, vx1, vy1);
        if (p == null) {
            return;
        }
        float x0 = p[0], y0 = p[1], x1 = p[2], y1 = p[3];
        float mx = (x0 + x1) / 2f;
        float my = (y0 + y1) / 2f;
        float dx = x1 - x0;
        float dy = y1 - y0;
        double ang = Math.abs(Math.toDegrees(Math.atan2(dy, dx)));
        if (ang < 4 || ang > 176) {
            dx = 1;
            dy = 0;
        } else if (Math.abs(ang - 90) < 4) {
            dx = 0;
            dy = 1;
        }
        float len = (float) Math.hypot(dx, dy);
        if (len == 0) {
            return;
        }
        float nx = -dy / len;
        float ny = dx / len;

        int idx = -1;
        for (int i = 0; i < cases.size(); i++) {
            if (contains(cases.get(i), x0, y0)) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            for (int i = 0; i < cases.size(); i++) {
                if (contains(cases.get(i), mx, my)) {
                    idx = i;
                    break;
                }
            }
        }
        if (idx < 0) {
            Toast.makeText(a, "Trace dans une case.", Toast.LENGTH_SHORT).show();
            return;
        }

        ArrayList<PointF> src = cases.get(idx);
        float off = vals[1] / 2f;
        ArrayList<PointF> pa = clip(src, mx, my, nx, ny, off, 1);
        ArrayList<PointF> pb = clip(src, mx, my, nx, ny, off, -1);
        if (area(pa) < 400 || area(pb) < 400) {
            Toast.makeText(a, "Le trait doit traverser la case.", Toast.LENGTH_SHORT).show();
            return;
        }
        history.add(deepCopy(cases));
        cases.set(idx, pa);
        cases.add(idx + 1, pb);
        render();
    }

    // ---------------- Géométrie ----------------

    private static ArrayList<PointF> clip(List<PointF> poly, float ax, float ay,
                                          float nx, float ny, float off, int sign) {
        ArrayList<PointF> out = new ArrayList<>();
        int n = poly.size();
        for (int i = 0; i < n; i++) {
            PointF p = poly.get(i);
            PointF q = poly.get((i + 1) % n);
            float fp = sign * ((p.x - ax) * nx + (p.y - ay) * ny) - off;
            float fq = sign * ((q.x - ax) * nx + (q.y - ay) * ny) - off;
            if (fp >= 0) {
                out.add(new PointF(p.x, p.y));
            }
            if ((fp >= 0) != (fq >= 0)) {
                float t = fp / (fp - fq);
                out.add(new PointF(p.x + (q.x - p.x) * t, p.y + (q.y - p.y) * t));
            }
        }
        return out;
    }

    private static float area(List<PointF> poly) {
        if (poly.size() < 3) {
            return 0;
        }
        float s = 0;
        for (int i = 0; i < poly.size(); i++) {
            PointF p = poly.get(i);
            PointF q = poly.get((i + 1) % poly.size());
            s += p.x * q.y - q.x * p.y;
        }
        return Math.abs(s) / 2f;
    }

    private static boolean contains(List<PointF> poly, float x, float y) {
        boolean in = false;
        int n = poly.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            PointF p = poly.get(i);
            PointF q = poly.get(j);
            if ((p.y > y) != (q.y > y)
                    && x < (q.x - p.x) * (y - p.y) / (q.y - p.y) + p.x) {
                in = !in;
            }
        }
        return in;
    }

    private static ArrayList<ArrayList<PointF>> deepCopy(ArrayList<ArrayList<PointF>> src) {
        ArrayList<ArrayList<PointF>> out = new ArrayList<>();
        for (ArrayList<PointF> poly : src) {
            ArrayList<PointF> c = new ArrayList<>();
            for (PointF q : poly) {
                c.add(new PointF(q.x, q.y));
            }
            out.add(c);
        }
        return out;
    }

    // ---------------- Barre Annuler / Terminer ----------------

    private void showBar() {
        ViewGroup content = (ViewGroup) a.findViewById(android.R.id.content);
        bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        Button undo = new Button(a);
        undo.setText("↩ Annuler coupe");
        undo.setOnClickListener(v -> {
            if (!history.isEmpty()) {
                cases = history.remove(history.size() - 1);
                render();
            }
        });
        Button done = new Button(a);
        done.setText("✓ Terminer");
        done.setOnClickListener(v -> finish());
        bar.addView(undo);
        bar.addView(done);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = dp(80);
        content.addView(bar, lp);
    }

    private int selCase = -1;
    private boolean selAll = true;
    private TextView chipOne, chipAll;

    private void pick(float vx, float vy) {
        float[] p = toPage(vx, vy, vx, vy);
        if (p == null) {
            return;
        }
        for (int i = 0; i < cases.size(); i++) {
            if (contains(cases.get(i), p[0], p[1])) {
                selAll = false;
                selCase = i;
                if (chipOne != null) {
                    chipOne.setBackgroundColor(0xFF444444);
                    chipAll.setBackgroundColor(0);
                }
                Toast.makeText(a, "Case " + (i + 1) + " sélectionnée", Toast.LENGTH_SHORT).show();
                return;
            }
        }
    }

    private void finish() {
        barres(a, true);
        clearAsk();
        detachPreview();
        dv.setOnTouchListener(null);
        if (bar != null && bar.getParent() != null) {
            ((ViewGroup) bar.getParent()).removeView(bar);
        }
        bar = null;
        if (layer != null) {
            last = this;
        }
        if (current == this) {
            current = null;
        }
    }
}
