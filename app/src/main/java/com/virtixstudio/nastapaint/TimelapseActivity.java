package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Rejoue les traits réellement dessinés, sans l'image de référence. */
public class TimelapseActivity extends Activity {

    public static final String EXTRA_KEY = "project_key";
    public static final String EXTRA_PAGE = "page";

    static final int KIND_STROKE = 0;
    static final int KIND_UNDO = 1;
    static final int KIND_REDO = 2;
    static final int KIND_CLEAR = 3;
    static final int KIND_SNAP = 4;

    private static final int TARGET_FRAMES = 1200;
    private static final int MAX_SIDE = 1200;

    static class Ev {
        int kind;
        String layer = "";
        boolean eraser;
        int color = Color.BLACK;
        float width = 6f;
        float[] pts = new float[0];
        String file = "";
        boolean img;
    }

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ReplayView view;

    private Project exportProject;
    private int exportPage;
    private android.widget.TextView exportText;
    private android.widget.ProgressBar exportBar;

    private void beginExport(Project p, int page) {
        exportProject = p;
        exportPage = page;
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setGravity(android.view.Gravity.CENTER);
        box.setBackgroundColor(0xFF000000);
        box.setPadding(48, 48, 48, 48);

        exportText = new android.widget.TextView(this);
        exportText.setTextColor(0xFFFFFFFF);
        exportText.setTextSize(16);
        exportText.setGravity(android.view.Gravity.CENTER);
        exportText.setText("Préparation de la vidéo…");
        box.addView(exportText, new android.widget.LinearLayout.LayoutParams(-1, -2));

        exportBar = new android.widget.ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        exportBar.setMax(100);
        android.widget.LinearLayout.LayoutParams bp =
                new android.widget.LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = 32;
        box.addView(exportBar, bp);
        setContentView(box);

        if (android.os.Build.VERSION.SDK_INT >= 23 && android.os.Build.VERSION.SDK_INT < 29
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 931);
            return;
        }
        runExport();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 931) {
            if (res.length > 0 && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                runExport();
            } else {
                Toast.makeText(this, "Autorisation de stockage refusée.",
                        Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    private void runExport() {
        final Project p = exportProject;
        final int page = exportPage;
        final ProjectStore st = new ProjectStore(this);
        io.execute(() -> {
            String err = null;
            File tmp = new File(getCacheDir(), "timelapse_export.mp4");
            try {
                List<Ev> events = parse(new File(st.projectDir(p), "timelapse.log"), page);
                if (events.isEmpty()) {
                    err = "Aucun trait enregistré pour cette page.";
                } else {
                    TimelapseExporter.export(events, p.width, p.height, tmp, pct ->
                            runOnUiThread(() -> {
                                exportBar.setProgress(pct);
                                exportText.setText("Création de la vidéo… " + pct + " %");
                            }));
                    String name = ProjectStore.sanitize(p.title) + "_timelapse"
                            + (p.pageCount > 1 ? "_p" + (page + 1) : "");
                    if (!SaveHelper.saveVideo(TimelapseActivity.this, tmp, name)) {
                        err = "Impossible d'enregistrer la vidéo.";
                    }
                }
            } catch (Throwable t) {
                err = "Échec de l'export : " + t.getMessage();
            }
            tmp.delete();
            final String fe = err;
            runOnUiThread(() -> {
                if (isFinishing()) {
                    return;
                }
                Toast.makeText(TimelapseActivity.this,
                        fe == null ? "Vidéo enregistrée dans Movies/NASTA-PAINT" : fe,
                        Toast.LENGTH_LONG).show();
                finish();
            });
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ProjectStore store = new ProjectStore(this);
        final Project p = store.load(getIntent().getStringExtra(EXTRA_KEY));
        final int page = getIntent().getIntExtra(EXTRA_PAGE, 0);
        if (p == null) {
            finish();
            return;
        }

        if (getIntent().getBooleanExtra("export", false)) { beginExport(p, page); return; }
        view = new ReplayView(this, p.width, p.height);
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.addView(view, new android.widget.FrameLayout.LayoutParams(-1, -1));
        android.widget.TextView saveBtn = new android.widget.TextView(this);
        saveBtn.setText("Enregistrer en vidéo");
        saveBtn.setTextColor(0xFFFFFFFF);
        saveBtn.setTextSize(14);
        saveBtn.setPadding(32, 18, 32, 18);
        android.graphics.drawable.GradientDrawable sg =
                new android.graphics.drawable.GradientDrawable();
        sg.setColor(0xCC000000);
        sg.setCornerRadius(60f);
        saveBtn.setBackground(sg);
        android.widget.FrameLayout.LayoutParams sp =
                new android.widget.FrameLayout.LayoutParams(-2, -2);
        sp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL;
        sp.bottomMargin = 64;
        root.addView(saveBtn, sp);
        saveBtn.setOnClickListener(v -> {
            if (view != null) {
                view.release();
            }
            beginExport(p, page);
        });
        setContentView(root);

        final File log = new File(store.projectDir(p), "timelapse.log");
        io.execute(() -> {
            final List<Ev> events = parse(log, page);
            if (getIntent().getBooleanExtra("tuto", false)) {
                java.util.Iterator<Ev> it = events.iterator();
                while (it.hasNext()) { Ev x = it.next(); if (x.kind == KIND_SNAP && x.img) { it.remove(); } }
            }
            runOnUiThread(() -> {
                if (isFinishing()) {
                    return;
                }
                if (events.isEmpty()) {
                    Toast.makeText(TimelapseActivity.this,
                            "Aucun trait enregistré pour cette page.",
                            Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                view.start(events);
            });
        });
    }

    @Override
    protected void onDestroy() {
        if (view != null) {
            view.release();
        }
        io.shutdownNow();
        super.onDestroy();
    }

    static List<Ev> parse(File f, int page) {
        List<Ev> out = new ArrayList<>();
        if (!f.exists()) {
            return out;
        }
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(
                    new FileInputStream(f), StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                try {
                    JSONObject o = new JSONObject(line);
                    if (o.optInt("p", 0) != page) {
                        continue;
                    }
                    String a = o.optString("a", "");
                    Ev e = new Ev();
                    if ("stroke".equals(a)) {
                        JSONArray arr = o.optJSONArray("pts");
                        if (arr == null || arr.length() < 2) {
                            continue;
                        }
                        int n = (arr.length() / 2) * 2;
                        e.pts = new float[n];
                        for (int i = 0; i < n; i++) {
                            e.pts[i] = (float) arr.optDouble(i, 0);
                        }
                        e.kind = KIND_STROKE;
                        e.layer = o.optString("layer", "");
                        e.eraser = "eraser".equals(o.optString("tool", "pen"));
                        e.color = o.optInt("c", Color.BLACK);
                        e.width = (float) o.optDouble("w", 6);
                    } else if ("undo".equals(a)) {
                        e.kind = KIND_UNDO;
                    } else if ("redo".equals(a)) {
                        e.kind = KIND_REDO;
                    } else if ("snap".equals(a)) {
                        e.kind = KIND_SNAP;
                        e.layer = o.optString("layer", "");
                        e.file = o.optString("f", "");
                        e.img = o.optInt("img", 0) == 1;
                    } else if ("clear".equals(a)) {
                        e.kind = KIND_CLEAR;
                    } else {
                        continue;
                    }
                    out.add(e);
                } catch (Exception ignored) {
                    // Ligne abîmée : on la saute.
                }
            }
        } catch (Exception ignored) {
            // Fichier illisible : on rend ce qu'on a lu.
        } finally {
            if (r != null) {
                try {
                    r.close();
                } catch (Exception ignored) {
                    // Rien à faire.
                }
            }
        }
        return out;
    }

    private class ReplayView extends View {

        private final int pw;
        private final int ph;
        private final float scale;
        private final int bw;
        private final int bh;

        private List<Ev> evs = new ArrayList<>();
        private final LinkedHashMap<String, Bitmap> layers = new LinkedHashMap<>();
        private final ArrayList<Ev> active = new ArrayList<>();
        private final ArrayList<Ev> redo = new ArrayList<>();

        private int evIndex = 0;
        private int ptIndex = 0;
        private int budget = 4;
        private boolean finished = false;

        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint paper = new Paint();
        private final PorterDuffXfermode clearMode =
                new PorterDuffXfermode(PorterDuff.Mode.CLEAR);
        private final Handler h = new Handler(Looper.getMainLooper());

        private final Runnable tick = new Runnable() {
            @Override
            public void run() {
                step();
            }
        };

        ReplayView(Context c, int w, int hh) {
            super(c);
            pw = Math.max(1, w);
            ph = Math.max(1, hh);
            float s = Math.min(1f, (float) MAX_SIDE / Math.max(pw, ph));
            scale = s;
            bw = Math.max(1, Math.round(pw * s));
            bh = Math.max(1, Math.round(ph * s));
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
            paper.setColor(Color.WHITE);
        }

        void start(List<Ev> list) {
            evs = list;
            long total = 0;
            for (Ev e : list) {
                if (e.kind == KIND_STROKE) {
                    total += e.pts.length / 2;
                }
            }
            budget = (int) Math.max(2, total / TARGET_FRAMES);
            restart();
        }

        void restart() {
            h.removeCallbacks(tick);
            for (Bitmap b : layers.values()) {
                b.eraseColor(Color.TRANSPARENT);
            }
            active.clear();
            redo.clear();
            evIndex = 0;
            ptIndex = 0;
            finished = false;
            invalidate();
            h.postDelayed(tick, 400);
        }

        void release() {
            h.removeCallbacks(tick);
            for (Bitmap b : layers.values()) {
                if (b != null && !b.isRecycled()) {
                    b.recycle();
                }
            }
            layers.clear();
        }

        private void step() {
            int left = budget;
            while (left > 0 && evIndex < evs.size()) {
                Ev e = evs.get(evIndex);
                if (e.kind == KIND_STROKE) {
                    int n = e.pts.length / 2;
                    int to = Math.min(n, ptIndex + left);
                    drawPart(e, ptIndex, to);
                    left -= Math.max(1, to - ptIndex);
                    ptIndex = to;
                    if (ptIndex >= n) {
                        active.add(e);
                        redo.clear();
                        evIndex++;
                        ptIndex = 0;
                    }
                } else {
                    applyOp(e);
                    evIndex++;
                    left -= Math.max(1, budget / 2);
                }
            }
            invalidate();
            if (evIndex < evs.size()) {
                h.postDelayed(tick, 16);
            } else {
                finished = true;
                Toast.makeText(getContext(),
                        "Terminé. Touche l'écran pour rejouer.",
                        Toast.LENGTH_SHORT).show();
            }
        }

        private void applyOp(Ev e) {
            if (e.kind == KIND_SNAP) { active.add(e); redo.clear(); applySnap(e); return; }
            switch (e.kind) {
                case KIND_UNDO:
                    if (!active.isEmpty()) {
                        redo.add(active.remove(active.size() - 1));
                        rebuild();
                    }
                    break;
                case KIND_REDO:
                    if (!redo.isEmpty()) {
                        active.add(redo.remove(redo.size() - 1));
                        rebuild();
                    }
                    break;
                case KIND_CLEAR:
                    active.add(e);
                    redo.clear();
                    eraseAll();
                    break;
                default:
                    break;
            }
        }

        private void applySnap(Ev e) {
            Bitmap b = layerBitmap(e.layer);
            if (b == null) {
                return;
            }
            b.eraseColor(Color.TRANSPARENT);
            if (e.file == null || e.file.isEmpty()) {
                return;
            }
            Bitmap s = android.graphics.BitmapFactory.decodeFile(e.file);
            if (s == null) {
                return;
            }
            new Canvas(b).drawBitmap(s, null,
                    new android.graphics.Rect(0, 0, b.getWidth(), b.getHeight()), null);
            s.recycle();
        }

        private void eraseAll() {
            for (Bitmap b : layers.values()) {
                b.eraseColor(Color.TRANSPARENT);
            }
        }

        private void rebuild() {
            eraseAll();
            for (Ev e : active) {
                if (e.kind == KIND_CLEAR) {
                    eraseAll();
                } else {
                    if (e.kind == KIND_SNAP) { applySnap(e); } else { drawPart(e, 0, e.pts.length / 2); }
                }
            }
        }

        private Bitmap layerBitmap(String id) {
            Bitmap b = layers.get(id);
            if (b == null) {
                try {
                    b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                } catch (OutOfMemoryError err) {
                    return null;
                }
                layers.put(id, b);
            }
            return b;
        }

        private void drawPart(Ev e, int from, int to) {
            Bitmap b = layerBitmap(e.layer);
            if (b == null) {
                return;
            }
            Canvas c = new Canvas(b);
            c.scale(scale, scale);

            line.setStrokeWidth(Math.max(1f, e.width));
            if (e.eraser) {
                line.setXfermode(clearMode);
                line.setColor(Color.TRANSPARENT);
            } else {
                line.setXfermode(null);
                line.setColor(e.color);
            }

            if (from == 0) {
                c.drawPoint(e.pts[0], e.pts[1], line);
            }
            for (int i = Math.max(from, 1); i < to; i++) {
                c.drawLine(e.pts[2 * (i - 1)], e.pts[2 * (i - 1) + 1],
                        e.pts[2 * i], e.pts[2 * i + 1], line);
            }
            line.setXfermode(null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawColor(0xFF000000);
            float s = Math.min(getWidth() / (float) pw, getHeight() / (float) ph);
            float ox = (getWidth() - pw * s) / 2f;
            float oy = (getHeight() - ph * s) / 2f;
            RectF dst = new RectF(ox, oy, ox + pw * s, oy + ph * s);
            canvas.drawRect(dst, paper);
            for (Bitmap b : layers.values()) {
                if (!b.isRecycled()) {
                    canvas.drawBitmap(b, null, dst, bmpPaint);
                }
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP && !evs.isEmpty()) {
                restart();
                performClick();
            }
            return true;
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }
    }
}
