package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Espace de travail : dessin, pages, enregistrement automatique. */
public class WorkspaceActivity extends Activity {

    public static final String EXTRA_KEY = "project_key";

    private static final long AUTOSAVE_DELAY_MS = 2000L;

    private static final int[] PALETTE = {
            0xFF000000, 0xFFFFFFFF, 0xFF3B82F6, 0xFFFB8C00, 0xFFFDD835,
            0xFF43A047, 0xFF1E88E5, 0xFF8E24AA, 0xFF6D4C41, 0xFF757575
    };

    private static final int T_PEN = 0;
    private static final int T_BLUR = 1;
    private static final int T_FILL = 2;
    private static final int T_LASSO = 3;
    private static final int T_SMUDGE = 4;
    private static final int T_ERASER = 5;
    private static final int T_AUTO = 6;

    private static final int[] MENU_IDS = {
            R.id.menuBlur, R.id.menuFill, R.id.menuLasso,
            R.id.menuSmudge, R.id.menuEraser, R.id.menuAuto
    };
    private static final int[] MENU_TOOLS = {
            T_BLUR, T_FILL, T_LASSO, T_SMUDGE, T_ERASER, T_AUTO
    };

    private static final int ICON_LIGHT = 0xFFFFFFFF;
    private static final int ICON_DARK = 0xFF000000;

    private ProjectStore store;
    private Project project;
    private int currentPage = 0;
    /** Vrai quand le projet vient d'être relu : ne pas réécrire l'état périmé au onPause. */
    private boolean skipPersistOnce = false;
    /** Vrai quand l'écran animation a été ouvert depuis cet atelier. */
    private boolean returningFromAnimation = false;

    private DrawingView drawingView;
    private TextView textTitle;
    private TextView textPage;
    private TextView textSize;
    private ImageButton btnPen;
    private ImageButton btnUndo;
    private ImageButton btnRedo;
    private ImageButton btnClear;
    private Button btnPrev;
    private Button btnNext;
    private PageStrip pageStrip;
    private LinearLayout colorRow;
    private LinearLayout toolMenu;
    private SyncManager sync; private ImageButton syncBtn;
    private int toolCols = 2;
    private final ImageButton[] menuButtons = new ImageButton[MENU_IDS.length];
    private TextTool textTool;
    private TextEditor textEditor;
    private SeekBar seekSize;
    private SeekBar seekOpacity;
    private TextView textOpacity;

    private int selectedColor = Color.BLACK;
    private int currentTool = T_PEN;
    private ReferenceHelper reference;
    private ImageImporter importer;
    private final List<View> swatches = new ArrayList<>();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Runnable autosave = new Runnable() {
        @Override
        public void run() {
            persist(false);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_workspace);

        store = new ProjectStore(this);
        project = store.load(getIntent().getStringExtra(EXTRA_KEY));
        if (project == null) {
            Toast.makeText(this, R.string.err_load, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        drawingView = findViewById(R.id.drawingView);
        findViewById(R.id.stabBtn).setOnClickListener(v -> showStabPanel(v));
        ConstellationView.attach(this, drawingView);
        {
            TextView sc = new TextView(this);
            sc.setText("Scénario");
            sc.setTextColor(0xFFFFFFFF);
            sc.setTextSize(11f);
            sc.setAlpha(0.8f);
            sc.setGravity(android.view.Gravity.CENTER);
            sc.setPadding(dp(8), 0, dp(8), 0);
            sc.setBackgroundResource(R.drawable.bg_btn_round);
            sc.setOnClickListener(v -> showScript());
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            slp.setMarginStart(dp(6));
            ((LinearLayout) findViewById(R.id.topStrip)).addView(sc, slp);
        }
        {
            android.widget.LinearLayout strip = findViewById(R.id.topStrip);
            int side = Math.round(36 * getResources().getDisplayMetrics().density);
            android.widget.ImageButton auto = new android.widget.ImageButton(this);
            auto.setImageResource(android.R.drawable.ic_menu_gallery);
            auto.setBackgroundResource(R.drawable.bg_btn_round);
            auto.setContentDescription("Couleurs automatiques");
            auto.setAlpha(0.6f);
            auto.setOnClickListener(v -> {
                boolean on = drawingView.toggleAutoColor();
                v.setAlpha(on ? 1f : 0.6f);
                Toast.makeText(this, on ? "Couleurs auto : peins sur le nouveau calque" : "Couleurs auto coup\u00e9es", Toast.LENGTH_SHORT).show();
            });
            strip.addView(auto, new android.widget.LinearLayout.LayoutParams(side, side));
        }
        findViewById(R.id.shapeBtn).setOnClickListener(v -> showShapePanel(v));
        findViewById(R.id.guideBtn).setOnClickListener(v -> {
            boolean on = !drawingView.guides;
            drawingView.setGuides(on);
            v.setAlpha(on ? 1f : 0.6f);
            Toast.makeText(this, on ? "Guides de page activés" : "Guides de page désactivés", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.symBtn).setOnClickListener(v -> { boolean on = !drawingView.symmetry; drawingView.setSymmetry(on); v.setAlpha(on ? 1f : 0.6f); Toast.makeText(this, on ? "Symétrie activée" : "Symétrie désactivée", Toast.LENGTH_SHORT).show(); });
        findViewById(R.id.sketchBtn).setOnClickListener(v -> { boolean on = drawingView.toggleSketch(); v.setAlpha(on ? 1f : 0.6f); Toast.makeText(this, on ? "Calque croquis : bleu, masqué à l’export" : "Calque normal", Toast.LENGTH_SHORT).show(); }); findViewById(R.id.bwBtn).setOnClickListener(v -> { int c = (drawingView.getToolColor() & 0xFFFFFF) == 0xFFFFFF ? Color.BLACK : Color.WHITE; drawingView.setColor(c); selectedColor = c; updateColorBtn(); refreshSwatches(); Toast.makeText(this, c == Color.WHITE ? "Blanc" : "Noir", Toast.LENGTH_SHORT).show(); });
        findViewById(R.id.barToggle).setOnClickListener(v -> { android.view.ViewGroup bbar = (android.view.ViewGroup) findViewById(R.id.bottomBar); boolean hid = ((View) seekSize.getParent()).getVisibility() == View.VISIBLE; int vis = hid ? View.GONE : View.VISIBLE; for (int ci = 0; ci < bbar.getChildCount(); ci++) { View ch = bbar.getChildAt(ci); if (ch != v && ch.getId() != R.id.btnPen && ch.getId() != R.id.btnClear) ch.setVisibility(vis); } ((View) seekSize.getParent()).setVisibility(vis); ((View) seekOpacity.getParent()).setVisibility(vis); if (hid) toolMenu.setVisibility(View.GONE); v.animate().rotation(hid ? 180f : 0f).setDuration(180).start(); });
        findViewById(R.id.barToggle).setOnLongClickListener(v -> { android.widget.Toast.makeText(this, Watermark.toggle(this) ? "Filigrane activé" : "Filigrane désactivé", android.widget.Toast.LENGTH_SHORT).show(); return true; });
        setupPen();
        textTitle = findViewById(R.id.textTitle);
        textPage = findViewById(R.id.textPage);
        textSize = findViewById(R.id.textSize);
        btnPen = findViewById(R.id.btnPen);
        autoUiLoop();
        btnUndo = findViewById(R.id.btnUndo);
        btnRedo = findViewById(R.id.btnRedo);
        btnClear = findViewById(R.id.btnClear);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        colorRow = findViewById(R.id.colorRow);
        toolMenu = findViewById(R.id.toolMenu);
        for (int i = 0; i < MENU_IDS.length; i++) {
            menuButtons[i] = findViewById(MENU_IDS[i]);
        }
        seekSize = findViewById(R.id.seekSize);
        seekOpacity = findViewById(R.id.seekOpacity);
        textOpacity = findViewById(R.id.textOpacity);
        seekOpacity = findViewById(R.id.seekOpacity);
        textOpacity = findViewById(R.id.textOpacity);
        View pageBar = findViewById(R.id.pageBar);

        textTitle.setText(project.title);
        pageBar.setVisibility(project.pageCount > 1 && !Project.TYPE_ANIMATION.equals(project.type) ? View.VISIBLE : View.GONE);

        drawingView.setListener(() -> {
            updateHistoryButtons();
            scheduleAutosave();
        });

        setupButtons();
        buildColors();
        ColorPickerDialog.setup(this, colorRow, drawingView, selectedColor, () -> selectTool(T_PEN));
        setupSizeSlider();
        setupFillBar();
        setupSidePanel();
        setupSync();
        setupColorBtn();
        setupNudge();

        currentPage = Math.max(0, Math.min(project.currentPage, project.pageCount - 1));
        if (project.pageCount > 1) {
            btnPrev.setVisibility(View.GONE);
            btnNext.setVisibility(View.GONE);
            if (!Project.TYPE_ANIMATION.equals(project.type)) pageStrip = PageStrip.attach(this, findViewById(R.id.pageBar), project, store, pgIdx -> goToPage(pgIdx));
            if (pageStrip != null) pageStrip.setCurrent(currentPage);
        }
        if (Project.TYPE_ANIMATION.equals(project.type)) {
            FrameStrip.attach(this, (android.view.ViewGroup) drawingView.getParent(), project, store, (fsAct, fsIdx) -> {
                if (fsAct >= 10) {
                    frameTool(fsAct, fsIdx);
                } else if (fsAct == 0) {
                    goToPage(fsIdx);
                } else {
                    onAnimationAction(fsAct - 1);
                }
            });
        }
        if (Project.TYPE_ANIMATION.equals(project.type)) animBottomBar();
        if (getIntent().getBooleanExtra("autoplay", false) && Project.TYPE_ANIMATION.equals(project.type)) { handler.post(() -> onAnimationAction(1)); }
        if (!loadPage(currentPage)) {
            finish();
            return;
        }
        selectTool(T_PEN);
    }

    /** Animation : barre du bas. */
    private void animBottomBar() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout bar = findViewById(R.id.bottomBar);
        bar.setVisibility(View.VISIBLE);
        ((View) colorRow.getParent()).setVisibility(View.GONE);
    }

    private TextView barArrow(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(26);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xCC333333);
        bg.setCornerRadius(18f * getResources().getDisplayMetrics().density);
        t.setBackground(bg);
        return t;
    }

    /** Boutons flottants propres aux animations : nouvelle image, lecture, options. */
    private void setupAnimationButtons() {
        float fd = getResources().getDisplayMetrics().density;
        android.widget.LinearLayout animFab = new android.widget.LinearLayout(this);
        int[] icons = {R.drawable.ic_add, R.drawable.ic_art_play, R.drawable.ic_art_menu};
        String[] labels = {"Nouvelle image", "Lire l'animation", "Options d'animation"};
        for (int i = 0; i < icons.length; i++) {
            final int action = i;
            android.widget.ImageButton fb = new android.widget.ImageButton(this);
            fb.setImageResource(icons[i]);
            fb.setColorFilter(ICON_LIGHT);
            fb.setBackgroundResource(R.drawable.bg_btn_round);
            fb.setContentDescription(labels[i]);
            fb.setOnClickListener(v -> onAnimationAction(action));
            if (i == 1) {
                animPlayBtn = fb;
            }
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    (int) (48 * fd), (int) (48 * fd));
            lp.setMargins((int) (4 * fd), 0, (int) (4 * fd), 0);
            animFab.addView(fb, lp);
        }
        android.widget.FrameLayout.LayoutParams fp = new android.widget.FrameLayout.LayoutParams(
                -2, -2, android.view.Gravity.BOTTOM | android.view.Gravity.END);
        fp.setMargins(0, 0, (int) (8 * fd), (int) (160 * fd));
        ((android.view.ViewGroup) drawingView.getParent()).addView(animFab, fp);
    }

    private ImageButton animPlayBtn;
    private boolean animPlaying;
    private int animFrame;
    private android.media.MediaPlayer animSound;
    private final Runnable animStep = this::stepAnimPreview;

    private void stepAnimPreview() {
        if (!animPlaying) {
            return;
        }
        if (animFrame >= project.pageCount) {
            animFrame = 0;
        }
        if (animFrame == 0) {
            playAnimSound();
        }
        String path = store.pageFile(project, animFrame).getPath();
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(path, o);
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 1600) {
            o.inSampleSize *= 2;
        }
        o.inJustDecodeBounds = false;
        drawingView.showPreview(android.graphics.BitmapFactory.decodeFile(path, o),
                this::stopAnimPreview);
        long delay = 1000L * project.holdAt(animFrame) / Math.max(1, project.fps);
        animFrame++;
        handler.postDelayed(animStep, delay);
    }

    private void playAnimSound() {
        stopAnimSound();
        if (project.audio == null || project.audio.isEmpty()) {
            return;
        }
        try {
            animSound = new android.media.MediaPlayer();
            animSound.setDataSource(
                    new java.io.File(store.projectDir(project), project.audio).getPath());
            animSound.prepare();
            animSound.start();
        } catch (Exception e) {
            stopAnimSound();
        }
    }

    private void stopAnimSound() {
        if (animSound != null) {
            animSound.release();
            animSound = null;
        }
    }

    private void stopAnimPreview() {
        if (!animPlaying) {
            return;
        }
        animPlaying = false;
        handler.removeCallbacks(animStep);
        stopAnimSound();
        drawingView.hidePreview();
        if (animPlayBtn != null) animPlayBtn.setImageResource(R.drawable.ic_art_play);
    }

    private void onAnimationAction(int action) {
        if (animPlaying) {
            stopAnimPreview();
            if (action == 1) {
                return;
            }
        }
        persist(true);
        if (action == 1) {
            animPlaying = true;
            animFrame = 0;
            if (animPlayBtn != null) animPlayBtn.setImageResource(R.drawable.ic_pause);
            stepAnimPreview();
        } else if (action == 2) {
            showAnimationMenu();
        } else {
            addAnimationFrame();
        }
    }

    private void openAnimationScreen() {
        returningFromAnimation = true;
        Intent i = new Intent(this, AnimationActivity.class);
        i.putExtra(AnimationActivity.EXTRA_KEY, project.key());
        startActivity(i);
    }

    private void showAnimationMenu() {
        new AlertDialog.Builder(this)
                .setItems(new String[]{
                        "Première image", "Dernière image",
                        "8 images/s", "12 images/s", "24 images/s",
                        "Exporter (GIF ou MP4)"
                }, (dlg, which) -> {
                    if (which == 0) {
                        goToPage(0);
                    } else if (which == 1) {
                        goToPage(project.pageCount - 1);
                    } else if (which == 5) {
                        AnimationExporter.choose(this, project, store);
                    } else {
                        setAnimationFps(new int[]{8, 12, 24}[which - 2]);
                    }
                })
                .show();
    }

    private void setAnimationFps(int fps) {
        project.fps = fps;
        try {
            store.save(project);
            Toast.makeText(this, fps + " images/s", Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_SHORT).show();
        }
    }

    /** Ajoute une image vierge et rouvre l'atelier directement dessus. */
    boolean isAnimationProject() {
        return project != null && Project.TYPE_ANIMATION.equals(project.type);
    }

    void addMannequinSequence(int count) {
        persist(true);
        int pw = drawingView.importPageW();
        int ph = drawingView.importPageH();
        int start = project.pageCount;
        try {
            for (int k = 0; k < count; k++) {
                DrawingLayer m = new DrawingLayer("mq" + k, "Mannequin", pw, ph);
                MannequinTool.drawPoseOn(m.bitmap, k);
                DrawingLayer dr = new DrawingLayer("dr" + k, "Calque 1", pw, ph);
                java.util.List<DrawingLayer> ls = new java.util.ArrayList<>();
                ls.add(m);
                ls.add(dr);
                store.writeLayers(project, start + k, ls, 1);
            }
            project.pageCount = start + count;
            project.ensureHolds();
            project.currentPage = start;
            store.save(project);
        } catch (IOException e) {
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_SHORT).show();
            return;
        }
        recreate();
    }

    private boolean onionOn = true;

    private void frameTool(int action, int idx) {
        if (action == 10) {
            Toast.makeText(this, "page " + currentPage, Toast.LENGTH_SHORT).show(); goToPage(currentPage - 1);
        } else if (action == 11) {
            goToPage(currentPage + 1);
        } else if (action == 12) {
            onionOn = !onionOn;
            updateOnion();
            Toast.makeText(this, onionOn ? "Pelure d'oignon activée" : "Pelure d'oignon désactivée",
                    Toast.LENGTH_SHORT).show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("Image " + (idx + 1))
                    .setItems(new String[]{"Dupliquer", "Tenir plus longtemps", "Tenir moins longtemps",
                            "Supprimer"}, (dlg, which) -> editFrame(which, idx))
                    .show();
        }
    }

    private void editFrame(int which, int idx) {
        stopAnimPreview();
        persist(true);
        project.ensureHolds();
        java.util.ArrayList<Integer> holds = new java.util.ArrayList<>();
        for (int h : project.holds) {
            holds.add(h);
        }
        int target = idx;
        try {
            if (which == 0) {
                store.duplicatePage(project, idx);
                holds.add(idx + 1, holds.get(idx));
                target = idx + 1;
            } else if (which == 1 || which == 2) {
                holds.set(idx, Math.max(1, Math.min(12, holds.get(idx) + (which == 1 ? 1 : -1))));
            } else {
                if (holds.size() <= 1) {
                    return;
                }
                store.deletePage(project, idx);
                holds.remove(idx);
                target = Math.min(idx, holds.size() - 1);
            }
            project.pageCount = holds.size();
            project.holds = new int[holds.size()];
            for (int i = 0; i < holds.size(); i++) {
                project.holds[i] = holds.get(i);
            }
            project.currentPage = target;
            store.save(project);
        } catch (IOException e) {
            Toast.makeText(this, "Modification impossible", Toast.LENGTH_SHORT).show();
            return;
        }
        loadPage(target);
    }

    private void updateOnion() {
        if (!Project.TYPE_ANIMATION.equals(project.type)) {
            return;
        }
        drawingView.setOnionFrames(
                onionOn ? onionFrame(currentPage - 1, 0xE05050) : null,
                onionOn ? onionFrame(currentPage + 1, 0x3A74D6) : null);
    }

    private android.graphics.Bitmap onionFrame(int index, int rgb) {
        if (index < 0 || index >= project.pageCount || !store.pageFile(project, index).exists()) {
            return null;
        }
        try {
            android.graphics.Bitmap src = store.readPage(project, index);
            int w = Math.max(1, project.width / 2);
            int h = Math.max(1, project.height / 2);
            android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(w, h,
                    android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(out);
            c.drawColor(0xFFFFFFFF);
            c.drawBitmap(src, null, new android.graphics.Rect(0, 0, w, h),
                    new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
            int[] px = new int[w * h];
            out.getPixels(px, 0, w, 0, 0, w, h);
            for (int i = 0; i < px.length; i++) {
                int p = px[i];
                int lum = (((p >> 16) & 255) * 3 + ((p >> 8) & 255) * 6 + (p & 255)) / 10;
                px[i] = ((255 - lum) * 45 / 100) << 24 | rgb;
            }
            out.setPixels(px, 0, w, 0, 0, w, h);
            return out;
        } catch (IOException | OutOfMemoryError e) {
            return null;
        }
    }

    private void addAnimationFrame() {
        project.pageCount++;
        project.ensureHolds();
        project.currentPage = project.pageCount - 1;
        try {
            store.save(project);
        } catch (IOException e) {
            project.pageCount--;
            project.ensureHolds();
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_SHORT).show();
            return;
        }
        loadPage(project.currentPage);
    }

    // ------------------------------------------------------------------
    // Interface
    // ------------------------------------------------------------------

    private void setupButtons() {
        findViewById(R.id.btnBack).setOnClickListener(v -> onBackPressed());
        setupToggleBars();

        btnPen.setOnClickListener(v -> {
            selectTool(T_PEN);
            boolean open = toolMenu.getVisibility() == View.VISIBLE;
            toolMenu.setVisibility(open ? View.GONE : View.VISIBLE);
        });
        for (int i = 0; i < menuButtons.length; i++) {
            final int tool = MENU_TOOLS[i];
            menuButtons[i].setOnClickListener(v -> {
                if (selectTool(tool)) {
                    toolMenu.setVisibility(View.GONE);
                }
            });
        }

        addPenToStrip();
        labelStrip();
        btnUndo.setColorFilter(ICON_LIGHT);
        ImageButton swapBtn = findViewById(R.id.btnSwap);
        swapBtn.setAlpha(1f);
        swapBtn.setColorFilter(ICON_LIGHT);
        styleToggle(swapBtn, false);
        btnRedo.setColorFilter(ICON_LIGHT);
        btnClear.setColorFilter(ICON_LIGHT);

        btnUndo.setOnClickListener(v -> {
            drawingView.undo();
            updateHistoryButtons();
        });
        btnRedo.setOnClickListener(v -> {
            drawingView.redo();
            updateHistoryButtons();
        });

        btnClear.setOnClickListener(v -> confirmClear());
        findViewById(R.id.btnSwap).setOnClickListener(v -> selectTool(currentTool == T_ERASER ? T_PEN : T_ERASER));
        findViewById(R.id.btnBrush).setOnClickListener(v -> WorkspaceDialogs.showBrushes(this, drawingView));
        findViewById(R.id.btnLayers).setOnClickListener(v -> WorkspaceDialogs.showLayers(this, drawingView));
        final View lyBtn = findViewById(R.id.btnLayers);
        lyBtn.post(new Runnable() {
            @Override public void run() {
                updateLayerBadge();
                lyBtn.postDelayed(this, 400);
            }
        });

        btnPrev.setOnClickListener(v -> goToPage(currentPage - 1));
        btnNext.setOnClickListener(v -> goToPage(currentPage + 1));
        textPage.setOnClickListener(v -> askPage());
        reference = new ReferenceHelper(this);
        findViewById(R.id.btnReference).setOnClickListener(v -> reference.onClick());
        findViewById(R.id.btnReference).setVisibility(View.GONE);
        importer = new ImageImporter(this, drawingView);
        drawingView.setLassoListener((pts, n, id) -> {
            android.graphics.Bitmap cut = drawingView.cutLasso(pts, n, id);
            if (cut != null) {
                importer.startWithBitmap(cut, "Sélection ");
            }
        });
        textTool = new TextTool(this, drawingView, importer);
        textEditor = new TextEditor(this, drawingView, textTool);
        findViewById(R.id.menuText).setOnClickListener(v -> {
            toolMenu.setVisibility(View.GONE);
            ExtraTools.disarmTrame(drawingView);
            ExtraTools.setToolLabel(this, drawingView, "Texte");
            textEditor.start();
        });
    }

    /** Retourne false si l'outil n'est pas encore disponible (l'outil actuel ne change pas). */
    private boolean selectTool(int tool) {
        ExtraTools.disarmTrame(drawingView);
        ExtraTools.setToolLabel(this, drawingView, ExtraTools.toolName(tool));
        if (textEditor != null) { textEditor.stop(); }
        if (handleExtraTool(tool)) { refreshToolSliders(); return true; }
        if (tool == T_PEN) {
            drawingView.setTool(DrawingView.TOOL_PEN);
            updatePenIcon(T_PEN);
            refreshToolSliders();
            refreshToolSliders();
        } else if (tool == T_ERASER) {
            drawingView.setTool(DrawingView.TOOL_ERASER);
            updatePenIcon(T_ERASER);
            refreshToolSliders();
            refreshToolSliders();
        } else {
            Toast.makeText(this, "Cet outil arrive bientôt.", Toast.LENGTH_SHORT).show();
            return false;
        }
        currentTool = tool;
        updatePenIcon(tool);
        styleToggle(btnPen, tool == T_PEN);
        styleToggle((ImageButton) findViewById(R.id.btnSwap), tool == T_ERASER);
        for (int i = 0; i < menuButtons.length; i++) {
            styleStrip(menuButtons[i], MENU_TOOLS[i] == tool);
        }
        return true;
    }

    /** Palette d'outils noir et blanc : fond clair, icônes bleu nuit, outil actif surligné. */
    private void styleStrip(ImageButton b, boolean on) {
        b.setBackground(null);
        int c = on ? 0xFF2D9CFF : 0xFFFFFFFF;
        b.setColorFilter(c);
        Object t = b.getTag();
        if (t instanceof TextView) { ((TextView) t).setTextColor(c); }
    }

    private void wrapLabel(ImageButton b, String label) {
        android.view.ViewGroup parent = (android.view.ViewGroup) b.getParent();
        int idx = parent.indexOfChild(b);
        android.view.ViewGroup.LayoutParams lp = b.getLayoutParams();
        parent.removeView(b);
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        b.setLayoutParams(new LinearLayout.LayoutParams(lp.width, lp.height));
        w.addView(b);
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(10f);
        t.setSingleLine(true);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(android.view.Gravity.CENTER);
        w.addView(t, new LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        b.setTag(t);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        if (lp instanceof android.view.ViewGroup.MarginLayoutParams) {
            android.view.ViewGroup.MarginLayoutParams m = (android.view.ViewGroup.MarginLayoutParams) lp;
            wl.setMargins(m.leftMargin, m.topMargin, m.rightMargin, m.bottomMargin);
        }
        w.setMinimumWidth(dp(48));
        parent.addView(w, idx, wl);
    }

    private void labelStrip() {
        for (ImageButton b : menuButtons) {
            int id = b.getId();
            String t = id == R.id.menuFill ? "Remplir" : id == R.id.menuBlur ? "Flou" : id == R.id.menuSmudge ? "Doigt" : id == R.id.menuAuto ? "Auto" : id == R.id.menuLasso ? "Lasso" : id == R.id.menuEraser ? "Gomme" : id == R.id.menuText ? "Texte" : "";
            wrapLabel(b, t);
        }
        ImageButton txt = findViewById(R.id.menuText);
        if (txt != null) { wrapLabel(txt, "Texte"); styleStrip(txt, false); }
        buildToolGrid();
    }

    /** Scénario de la page affichée, tiré de l'histoire liée à ce projet. */
    private void showScript() {
        final java.io.File f = StoryActivity.linkedStory(this, project.folder);
        final int page = currentPage + 1;
        if (f == null) {
            new AlertDialog.Builder(this).setTitle("Scénario")
                    .setMessage("Aucune histoire n'est liée à ce projet. Ouvre une histoire et touche Projet en bas pour la lier.")
                    .setPositiveButton("Histoires", (d, w) -> startActivity(new Intent(this, StoryActivity.class)))
                    .setNegativeButton("Fermer", null).show();
            return;
        }
        String txt = StoryActivity.pageText(StoryActivity.slurp(f), page);
        new AlertDialog.Builder(this).setTitle("Page " + page)
                .setMessage(txt.isEmpty() ? "Rien d'écrit pour cette page." : txt)
                .setPositiveButton("Modifier", (d, w) -> startActivity(new Intent(this, StoryActivity.class)
                        .putExtra("story", f.getName()).putExtra("page", page)))
                .setNegativeButton("Fermer", null).show();
    }

    private void buildToolGrid() {
        toolCols = getSharedPreferences("nasta_tools", MODE_PRIVATE).getInt("toolCols", 2);
        java.util.ArrayList<View> items = new java.util.ArrayList<>();
        for (int g = 0; g < toolMenu.getChildCount(); g++) {
            View gv = toolMenu.getChildAt(g);
            if (!(gv instanceof android.view.ViewGroup)) { continue; }
            android.view.ViewGroup grp = (android.view.ViewGroup) gv;
            for (int i = 0; i < grp.getChildCount(); i++) { items.add(grp.getChildAt(i)); }
            grp.removeAllViews();
        }
        toolMenu.removeAllViews();
        android.widget.GridLayout grid = new android.widget.GridLayout(this);
        grid.setColumnCount(toolCols);
        for (View v : items) {
            android.widget.GridLayout.LayoutParams gp = new android.widget.GridLayout.LayoutParams();
            gp.width = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
            gp.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
            gp.setMargins(dp(3), dp(3), dp(3), dp(3));
            grid.addView(v, gp);
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(grid);
        if (toolMenu.getLayoutParams() instanceof android.widget.FrameLayout.LayoutParams) {
            android.widget.FrameLayout.LayoutParams plp = (android.widget.FrameLayout.LayoutParams) toolMenu.getLayoutParams();
            plp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.START;
            plp.bottomMargin = dp(4);
            toolMenu.setLayoutParams(plp);
        }
        android.widget.TextView colBtn = new android.widget.TextView(this);
        colBtn.setText(toolCols + " col.");
        colBtn.setTextColor(0xFFFFFFFF);
        colBtn.setGravity(android.view.Gravity.CENTER);
        colBtn.setPadding(dp(6), dp(6), dp(6), dp(6));
        colBtn.setOnClickListener(cv -> {
            toolCols = toolCols % 3 + 1;
            grid.setColumnCount(toolCols);
            colBtn.setText(toolCols + " col.");
            getSharedPreferences("nasta_tools", MODE_PRIVATE).edit().putInt("toolCols", toolCols).apply();
        });
        toolMenu.addView(colBtn);
        toolMenu.addView(sv, new LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** Ajoute le crayon en fin de palette ; il referme la palette comme les autres outils. */
    private void addPenToStrip() {
        ImageButton ref = menuButtons[menuButtons.length - 1];
        ImageButton pen = new ImageButton(this);
        pen.setImageResource(R.drawable.ic_t_pen);
        pen.setContentDescription("Crayon");
        pen.setLayoutParams(ref.getLayoutParams());
        pen.setScaleType(ref.getScaleType());
        pen.setPadding(ref.getPaddingLeft(), ref.getPaddingTop(), ref.getPaddingRight(), ref.getPaddingBottom());
        styleStrip(pen, false);
        pen.setOnClickListener(v -> {
            if (selectTool(T_PEN)) toolMenu.setVisibility(View.GONE);
        });
        ((android.view.ViewGroup) ref.getParent()).addView(pen);
        wrapLabel(pen, "Crayon");
        ImageButton trame = new ImageButton(this);
        trame.setImageResource(R.drawable.ic_p_trame);
        trame.setContentDescription("Trame");
        trame.setLayoutParams(ref.getLayoutParams());
        trame.setScaleType(ref.getScaleType());
        trame.setPadding(ref.getPaddingLeft(), ref.getPaddingTop(), ref.getPaddingRight(), ref.getPaddingBottom());
        styleStrip(trame, false);
        trame.setOnClickListener(v -> {
            toolMenu.setVisibility(View.GONE);
            ExtraTools.disarmTrame(drawingView);
            ExtraTools.showTrame(this, drawingView);
        });
        ((android.view.ViewGroup) ref.getParent()).addView(trame);
        wrapLabel(trame, "Trame");
    }

    private void styleToggle(ImageButton b, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(14));
        if (on) {
            g.setColor(0xFFFFFFFF);
            b.setColorFilter(ICON_DARK);
        } else {
            g.setColor(0xFF000000);
            g.setStroke(dp(2), 0xFFF5F5F5);
            b.setColorFilter(ICON_LIGHT);
        }
        b.setBackground(g);
    }

    private void buildColors() {
        int size = dp(36);
        int margin = dp(6);
        for (int i = 0; i < PALETTE.length; i++) {
            final int c = PALETTE[i];
            View v = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, margin, margin, margin);
            v.setLayoutParams(lp);
            v.setOnClickListener(x -> {
                selectedColor = c;
                drawingView.setColor(c);
                selectTool(T_PEN);
                refreshSwatches();
            });
            colorRow.addView(v);
            swatches.add(v);
        }
        drawingView.setColor(selectedColor);
        refreshSwatches();
    }

    private void refreshSwatches() {
        for (int i = 0; i < swatches.size(); i++) {
            boolean selected = PALETTE[i] == selectedColor;
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(PALETTE[i]);
            g.setStroke(selected ? dp(3) : dp(1), selected ? Color.WHITE : 0xFFF5F5F5);
            swatches.get(i).setBackground(g);
        }
    }


    private int lastLayerBadge = -1;

    private void updateLayerBadge() {
        int n = drawingView.getSelectedLayerIndex() + 1;
        if (n == lastLayerBadge) { return; }
        lastLayerBadge = n;
        ImageButton b = findViewById(R.id.btnLayers);
        int sz = 96;
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(bmp);
        android.graphics.drawable.Drawable ic = getResources().getDrawable(R.drawable.ic_layers, null).mutate();
        ic.setBounds(0, 0, sz, sz);
        ic.setColorFilter(ICON_LIGHT, android.graphics.PorterDuff.Mode.SRC_IN);
        ic.draw(c);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(sz * 0.7f, sz * 0.7f, sz * 0.26f, p);
        p.setColor(0xFF000000);
        p.setTextSize(sz * 0.3f);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        c.drawText(String.valueOf(n), sz * 0.7f, sz * 0.81f, p);
        b.setColorFilter(null);
        b.setImageBitmap(bmp);
    }

    private void updateHistoryButtons() {
        boolean u = drawingView.canUndo();
        boolean r = drawingView.canRedo();
        btnUndo.setEnabled(u);
        btnUndo.setAlpha(u ? 1f : 0.35f);
        btnRedo.setEnabled(r);
        btnRedo.setAlpha(r ? 1f : 0.35f);
    }

    private void updatePageUi() {
        textPage.setText(Project.TYPE_ANIMATION.equals(project.type)
                ? getString(R.string.image_label, currentPage + 1, project.pageCount)
                : getString(R.string.page_label, currentPage + 1, project.pageCount));
        if (pageStrip != null) pageStrip.setCurrent(currentPage);
        btnPrev.setEnabled(currentPage > 0);
        btnPrev.setAlpha(currentPage > 0 ? 1f : 0.35f);
        btnNext.setEnabled(currentPage < project.pageCount - 1);
        btnNext.setAlpha(currentPage < project.pageCount - 1 ? 1f : 0.35f);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------------
    // Pages
    // ------------------------------------------------------------------

    private boolean loadPage(int index) {
        ProjectStore.LayerSet set = null;
        try {
            set = store.readLayers(project, index, project.width, project.height);
        } catch (IOException ignored) {
        }
        if (set != null) {
            drawingView.setPageLayers(set.layers, set.selected, project.width, project.height, index);
        } else {
            Bitmap bmp;
            try {
                bmp = store.readPage(project, index);
            } catch (IOException e) {
                Toast.makeText(this, R.string.err_load, Toast.LENGTH_LONG).show();
                return false;
            }
            drawingView.setPage(bmp, project.width, project.height, index);
        }
        currentPage = index;
        updatePageUi();
        handler.post(() -> FrameStrip.refresh(this, project, store, index));
        handler.post(this::updateOnion);
        updateHistoryButtons();
        return true;
    }

    private void goToPage(int index) {
        stopAnimPreview();
        if (index < 0 || index >= project.pageCount || index == currentPage) {
            return;
        }
        persist(true);
        int previous = currentPage;
        if (!loadPage(index)) {
            // La page demandée est illisible : on reste sur la page précédente.
            loadPage(previous);
        }
    }

    private void askPage() {
        if (project.pageCount <= 1) {
            return;
        }
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint(getString(R.string.goto_hint, project.pageCount));
        new AlertDialog.Builder(this)
                .setTitle(R.string.goto_title)
                .setView(input)
                .setPositiveButton(R.string.goto_go, (d, w) -> {
                    try {
                        int n = Integer.parseInt(input.getText().toString().trim());
                        goToPage(n - 1);
                    } catch (NumberFormatException ignored) {
                        // Saisie vide ou invalide : rien à faire.
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.clear_title)
                .setMessage(R.string.clear_msg)
                .setPositiveButton(R.string.tool_clear, (d, w) -> {
                    drawingView.clearAll();
                    updateHistoryButtons();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ------------------------------------------------------------------
    // Enregistrement (automatique uniquement)
    // ------------------------------------------------------------------

    private void scheduleAutosave() {
        handler.removeCallbacks(autosave);
        handler.postDelayed(autosave, AUTOSAVE_DELAY_MS);
    }

    /**
     * Enregistre la page ouverte et le projet. Les écritures passent toutes par un seul
     * thread, dans l'ordre, pour qu'une ancienne copie n'écrase jamais une plus récente.
     */
    private void persist(boolean wait) {
        if (project == null || drawingView == null) {
            return;
        }
        handler.removeCallbacks(autosave);

        final boolean wasDirty = drawingView.isDirty();
        Bitmap snap0 = null;
        List<DrawingLayer> layerSnap0 = null;
        if (wasDirty) {
            try {
                snap0 = drawingView.snapshot();
                layerSnap0 = drawingView.snapshotLayers();
            } catch (OutOfMemoryError oom) {
                snap0 = null;
                layerSnap0 = null;
            }
            if (snap0 == null || layerSnap0 == null) {
                if (snap0 != null) {
                    snap0.recycle();
                }
                if (layerSnap0 != null) {
                    for (DrawingLayer dl0 : layerSnap0) {
                        dl0.release();
                    }
                }
                snap0 = null;
                layerSnap0 = null;
                Toast.makeText(this, "Mémoire insuffisante : sauvegarde reportée. Supprime ou fusionne des calques.",
                        Toast.LENGTH_LONG).show();
            }
        }
        final Bitmap snap = snap0;
        final List<DrawingLayer> layerSnap = layerSnap0;
        final int selIdx = drawingView.getSelectedLayerIndex();
        final List<String> log = drawingView.drainLog();
        final int page = currentPage;

        if (wasDirty && snap != null && layerSnap != null) {
            drawingView.clearDirty();
            project.updatedAt = System.currentTimeMillis();
        }
        project.currentPage = page;
        final Project copy = project.copy();

        Future<?> task = io.submit(() -> {
            try {
                if (snap != null) {
                    store.writePage(copy, page, snap);
                    if (layerSnap != null) {
                        store.writeLayers(copy, page, layerSnap, selIdx);
                        for (DrawingLayer dl : layerSnap) {
                            dl.release();
                        }
                    }
                    snap.recycle();
                }
                store.save(copy);
                store.appendLog(copy, log);
            } catch (Throwable e) {
                runOnUiThread(() -> {
                    if (drawingView != null) {
                        drawingView.setDirty();
                    }
                    Toast.makeText(WorkspaceActivity.this, R.string.err_save,
                            Toast.LENGTH_LONG).show();
                });
            }
        });

        if (wait) {
            try {
                task.get();
            } catch (Exception ignored) {
                // L'écriture a échoué ou a été interrompue : le message d'erreur est déjà affiché.
            }
        }
    }

    @Override
    protected void onResume() {
        updateLayerCount();
        super.onResume();
        if (!returningFromAnimation) {
            return;
        }
        returningFromAnimation = false;
        if (drawingView == null || drawingView.isDirty()) {
            return;
        }
        Project fresh = store.load(project.key());
        if (fresh == null) {
            return;
        }
        project = fresh;
        currentPage = Math.max(0, Math.min(fresh.currentPage, fresh.pageCount - 1));
        skipPersistOnce = true;
        recreate();
    }

    @Override
    protected void onPause() {
        stopAnimPreview();
        if (drawingView != null) { drawingView.cancelAutoTrace(); }
        if (skipPersistOnce) {
            skipPersistOnce = false;
        } else {
            persist(true);
        }
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        // L'écran animation a pu ajouter, supprimer ou déplacer des images :
        // on repart du projet disque au lieu d'écraser ses changements.
        Project fresh = store.load(intent.getStringExtra(EXTRA_KEY));
        if (fresh == null) {
            finish();
            return;
        }
        project = fresh;
        currentPage = Math.max(0, Math.min(fresh.currentPage, fresh.pageCount - 1));
        returningFromAnimation = false;
        skipPersistOnce = true;
        recreate();
    }

    @Override
    public void onBackPressed() {
        if (animPlaying) {
            stopAnimPreview();
            return;
        }
        if (sidePanel != null && sidePanel.isOpen()) {
            quitWorkspace();
            return;
        }
        if (importer != null && importer.isActive()) {
            importer.cancel();
            return;
        }
        if (sidePanel != null) {
            sidePanel.open();
            return;
        }
        quitWorkspace();
    }

    /** Seule sortie de l'espace de travail : bouton Retour du panneau latéral. */
    private void quitWorkspace() {
        persist(false);
        skipPersistOnce = true;
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (sync != null) { sync.unbind(this); }
        handler.removeCallbacks(autosave);
        io.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (NastaArchive.onResult(this, requestCode, resultCode, data)) { return; }
        if (requestCode == 88) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                colorAuto(data.getData());
            }
            return;
        }
        if (importer != null) {
            importer.onActivityResult(requestCode, resultCode, data);
        }
        if (textTool != null) {
            textTool.onActivityResult(requestCode, resultCode, data);
        }
        if (reference != null) {
            reference.onActivityResult(requestCode, resultCode, data);
        }
    }

    /** Appelé depuis la fenêtre Calques : importer une image comme nouveau calque. */
    public void startImageImport() {
        if (importer != null) {
            importer.start();
        }
    }

    // ------------------------------------------------------------------
    // Outils ajoutés : flou, estompe, remplissage, lasso, tracé automatique
    // ------------------------------------------------------------------

    private ZoneOverlay zoneOverlay;

    private void autoModeAsk() {
        if (drawingView.isAutoTracing()) {
            drawingView.cancelAutoTrace();
            Toast.makeText(this, "Tracé automatique annulé.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (zoneOverlay != null) {
            removeZoneOverlay();
            Toast.makeText(this, "Zone annulée.", Toast.LENGTH_SHORT).show();
            return;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("Tracé automatique")
                .setItems(new CharSequence[]{"Tout", "Dans une zone", "Hors d'une zone"}, (dlg, which) -> {
                    if (which == 0) {
                        drawingView.clearAutoZone();
                        autoStartNow();
                    } else {
                        autoZoneDraw(which == 1);
                    }
                })
                .show();
    }

    private void autoClassicAsk() {
        new AlertDialog.Builder(this).setTitle("Mode").setItems(new String[]{"Contours", "Aplats", "Aplats + contours", "Complexe (hachures)"}, (m, k) -> { drawingView.setAutoMode(TraceAlgorithm.Mode.values()[k]); new AlertDialog.Builder(this).setTitle("Vitesse").setItems(new String[]{"Lent", "Moyen", "Rapide", "Max"}, (d, i) -> { drawingView.setAutoSpeed(i); autoRun(); }).show(); }).show();
    }

    private void autoStartNow() {
        AutoStylePicker.show(this, new AutoStylePicker.Listener() {
            public void onStyle(TraceAlgorithm.Mode mode, int force) {
                drawingView.setAutoMode(mode);
                TraceAlgorithm.strength = force;
                autoSharpAsk();
            }

            public void onClassic() {
                autoClassicAsk();
            }
        });
    }

    private void autoSharpAsk() {
        new AlertDialog.Builder(this).setTitle("Netteté")
                .setItems(new String[]{"Désactivée", "Normale (image floue)", "Forte"}, (d, k) -> {
                    TracePrep.force = k;
                    autoFilterAsk();
                })
                .show();
    }

    private void autoFilterAsk() {
        drawingView.traceFilterPreview(TracePrep.mode);
        android.app.AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Filtre (aperçu en direct)")
                .setSingleChoiceItems(new String[]{"Aucun", "Fond uniforme (ombres, papier jauni)", "Traits fins (accentue les fins)", "Noir et blanc net", "Traits pâles (crayon clair)"}, TracePrep.mode, (d, k) -> {
                    TracePrep.mode = k;
                    drawingView.traceFilterPreview(k);
                })
                .setPositiveButton("Continuer", (d, w) -> {
                    drawingView.traceFilterPreview(-1);
                    autoStrokeAsk();
                })
                .setNegativeButton("Annuler", (d, w) -> drawingView.traceFilterPreview(-1))
                .setOnCancelListener(d -> drawingView.traceFilterPreview(-1))
                .create();
        dlg.setCanceledOnTouchOutside(false);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setGravity(android.view.Gravity.BOTTOM);
            dlg.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dlg.show();
    }

    private void showStabPanel(final View anchor) {
        final float d = getResources().getDisplayMetrics().density;
        final String[] names = {"Désactivé", "1 (léger)", "2", "3", "4 (fort)"};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (6 * d), (int) (6 * d), (int) (6 * d), (int) (6 * d));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFF2B2B2B);
        bg.setCornerRadius(10 * d);
        box.setBackground(bg);
        final android.widget.PopupWindow pw = new android.widget.PopupWindow(box, -2, -2, true);
        pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        pw.setOutsideTouchable(true);
        pw.setElevation(8 * d);
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setTextSize(15f);
            t.setTextColor(0xFFDDDDDD);
            t.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
            t.setOnClickListener(x -> { drawingView.setStabilizer(k); pw.dismiss(); });
            box.addView(t);
        }
        pw.showAsDropDown(anchor, 0, (int) (4 * d));
    }

    private void showShapePanel(final View anchor) {
        final float d = getResources().getDisplayMetrics().density;
        final String[] names = {"Tracé libre", "Ligne", "Rectangle", "Ellipse"};
        final String[] icons = {"✎", "╱", "▭", "◯"};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (6 * d), (int) (6 * d), (int) (6 * d), (int) (6 * d));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFF2B2B2B);
        bg.setCornerRadius(10 * d);
        box.setBackground(bg);
        final android.widget.PopupWindow pw = new android.widget.PopupWindow(box,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, true);
        pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        pw.setOutsideTouchable(true);
        pw.setElevation(8 * d);
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            boolean sel = drawingView.getShape() == i;
            TextView t = new TextView(this);
            t.setText(icons[i] + "  " + names[i]);
            t.setTextSize(15f);
            t.setTextColor(sel ? 0xFFFFFFFF : 0xFFBBBBBB);
            t.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
            if (sel) {
                t.setBackgroundColor(0xFF444444);
            }
            t.setOnClickListener(x -> {
                drawingView.setShape(k);
                anchor.setAlpha(k == DrawingView.SHAPE_FREE ? 0.6f : 1f);
                pw.dismiss();
            });
            box.addView(t);
        }
        pw.showAsDropDown(anchor, 0, (int) (4 * d));
    }

    private void autoStrokeAsk() {
        new AlertDialog.Builder(this).setTitle("Trait")
                .setItems(new String[]{"Un trait", "Deux passes (esquisse + encrage)", "Double trait (contour doublé)"}, (d, k) -> {
                    TraceStyle.style = k;
                    autoDetailAsk();
                })
                .show();
    }

    private void autoDetailAsk() {
        new AlertDialog.Builder(this).setTitle("Précision")
                .setItems(new String[]{"Normale", "Fine", "Ultra (très petits traits)"}, (d, k) -> {
                    AutoTracer.detail = k;
                    autoSpeedAsk();
                })
                .show();
    }

    private void autoSpeedAsk() {
        new AlertDialog.Builder(this).setTitle("Vitesse")
                .setItems(new String[]{"Lent", "Moyen", "Rapide", "Max"}, (d, i) -> {
                    drawingView.setAutoSpeed(i);
                    autoRun();
                }).show();
    }

    private android.widget.LinearLayout autoBox;
    private android.widget.ProgressBar autoBar;
    private android.widget.TextView autoTxt, autoCancel;
    private boolean autoUiOn;

    private int dpx(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void autoUiLoop() {
        btnPen.postDelayed(new Runnable() {
            @Override
            public void run() {
                boolean busy = drawingView.isAutoTracing();
                if (busy && !autoUiOn) {
                    showAutoUi();
                } else if (!busy && autoUiOn) {
                    hideAutoUi();
                }
                if (busy && autoUiOn) {
                    int p = drawingView.autoProgress();
                    autoBar.setProgress(Math.max(p, 0));
                    autoTxt.setText(p < 0 ? "Analyse de l'image…" : "Tracé automatique  " + p + " %");
                }
                btnPen.postDelayed(this, 120);
            }
        }, 300);
    }

    private void showAutoUi() {
        autoUiOn = true;
        android.view.ViewGroup content = (android.view.ViewGroup) findViewById(android.R.id.content);
        autoBox = new android.widget.LinearLayout(this);
        autoBox.setOrientation(android.widget.LinearLayout.VERTICAL);
        autoBox.setPadding(dpx(14), dpx(8), dpx(14), dpx(10));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xEE000000);
        bg.setStroke(dpx(2), 0xFF3B82F6);
        bg.setCornerRadius(dpx(14));
        autoBox.setBackground(bg);
        autoTxt = new android.widget.TextView(this);
        autoTxt.setTextColor(0xFFFFFFFF);
        autoTxt.setTextSize(14);
        autoTxt.setTypeface(null, android.graphics.Typeface.BOLD);
        autoBox.addView(autoTxt);
        autoBar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        autoBar.setMax(100);
        android.graphics.drawable.GradientDrawable trk = new android.graphics.drawable.GradientDrawable();
        trk.setColor(0xFF2A2A2A);
        trk.setCornerRadius(dpx(4));
        android.graphics.drawable.GradientDrawable fil = new android.graphics.drawable.GradientDrawable();
        fil.setColor(0xFF3B82F6);
        fil.setCornerRadius(dpx(4));
        android.graphics.drawable.ClipDrawable clip = new android.graphics.drawable.ClipDrawable(
                fil, android.view.Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL);
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{trk, clip});
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        autoBar.setProgressDrawable(ld);
        autoBox.addView(autoBar, new android.widget.LinearLayout.LayoutParams(-1, dpx(8)));
        android.widget.FrameLayout.LayoutParams fp = new android.widget.FrameLayout.LayoutParams(
                dpx(260), android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL);
        fp.topMargin = dpx(70);
        content.addView(autoBox, fp);

        // Le bouton Annuler prend la place du pinceau
        android.view.ViewGroup par = (android.view.ViewGroup) btnPen.getParent();
        int idx = par.indexOfChild(btnPen);
        autoCancel = new android.widget.TextView(this);
        autoCancel.setText("✕  Annuler");
        autoCancel.setTextColor(0xFF3B82F6);
        autoCancel.setTextSize(14);
        autoCancel.setTypeface(null, android.graphics.Typeface.BOLD);
        autoCancel.setGravity(android.view.Gravity.CENTER);
        autoCancel.setPadding(dpx(14), 0, dpx(14), 0);
        android.graphics.drawable.GradientDrawable cb = new android.graphics.drawable.GradientDrawable();
        cb.setColor(0xFF000000);
        cb.setStroke(dpx(2), 0xFF3B82F6);
        cb.setCornerRadius(dpx(22));
        autoCancel.setBackground(cb);
        android.view.ViewGroup.LayoutParams lp = btnPen.getLayoutParams();
        if (lp instanceof android.widget.LinearLayout.LayoutParams) {
            android.widget.LinearLayout.LayoutParams l2 = new android.widget.LinearLayout.LayoutParams(
                    (android.widget.LinearLayout.LayoutParams) lp);
            if (l2.width > 0) {
                l2.width = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
            }
            lp = l2;
        }
        btnPen.setVisibility(View.GONE);
        par.addView(autoCancel, idx, lp);
        autoCancel.setOnClickListener(v -> {
            drawingView.cancelAutoTrace();
            Toast.makeText(this, "Tracé automatique annulé", Toast.LENGTH_SHORT).show();
        });
    }

    private void hideAutoUi() {
        autoUiOn = false;
        if (autoBox != null && autoBox.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) autoBox.getParent()).removeView(autoBox);
        }
        if (autoCancel != null && autoCancel.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) autoCancel.getParent()).removeView(autoCancel);
        }
        autoBox = null;
        autoCancel = null;
        btnPen.setVisibility(View.VISIBLE);
    }

    private void autoRun() {
        if (drawingView.startAutoTrace()) {
            Toast.makeText(this, "Tracé automatique en cours…", Toast.LENGTH_SHORT).show();
        } else {
            drawingView.clearAutoZone();
            Toast.makeText(this, "Choisis un calque visible et déverrouillé.", Toast.LENGTH_SHORT).show();
        }
    }

    private void removeZoneOverlay() {
        if (zoneOverlay != null) {
            android.view.ViewParent par = zoneOverlay.getParent();
            if (par instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) par).removeView(zoneOverlay);
            }
            zoneOverlay = null;
        }
    }

    private void autoZoneDraw(final boolean inside) {
        android.view.ViewParent par = drawingView.getParent();
        if (!(par instanceof android.widget.FrameLayout)) {
            Toast.makeText(this, "Zone indisponible ici.", Toast.LENGTH_SHORT).show();
            return;
        }
        final ZoneOverlay ov = new ZoneOverlay(this);
        zoneOverlay = ov;
        ov.setListener((xy, n) -> {
            android.graphics.Matrix inv = new android.graphics.Matrix();
            if (n < 6 || !drawingView.importViewMatrix().invert(inv)) {
                ov.post(this::removeZoneOverlay);
                Toast.makeText(this, "Zone trop petite.", Toast.LENGTH_SHORT).show();
                return;
            }
            int[] a = new int[2];
            int[] b = new int[2];
            ov.getLocationOnScreen(a);
            drawingView.getLocationOnScreen(b);
            float[] out = new float[n];
            for (int i = 0; i + 1 < n; i += 2) {
                out[i] = xy[i] + (a[0] - b[0]);
                out[i + 1] = xy[i + 1] + (a[1] - b[1]);
            }
            inv.mapPoints(out);
            ov.post(this::removeZoneOverlay);
            drawingView.setAutoZone(out, n, inside);
            autoStartNow();
        });
        ((android.widget.FrameLayout) par).addView(ov, new android.widget.FrameLayout.LayoutParams(-1, -1));
        Toast.makeText(this, "Entoure la zone avec ton doigt.", Toast.LENGTH_SHORT).show();
    }

    private boolean handleExtraTool(int tool) {
        if (tool == T_AUTO) {
            if (true) { autoModeAsk(); return true; }
            if (drawingView.isAutoTracing()) {
                drawingView.cancelAutoTrace();
                Toast.makeText(this, "Tracé automatique annulé.", Toast.LENGTH_SHORT).show();
            } else if (drawingView.startAutoTrace()) {
                Toast.makeText(this, "Tracé automatique en cours…", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Choisis un calque visible et déverrouillé.",
                        Toast.LENGTH_SHORT).show();
            }
            return true;
        }
        int drawingTool;
        if (tool == T_BLUR) {
            drawingTool = DrawingView.TOOL_BLUR;
        } else if (tool == T_FILL) {
            drawingTool = DrawingView.TOOL_FILL;
        } else if (tool == T_LASSO) {
            drawingTool = DrawingView.TOOL_LASSO;
        } else if (tool == T_SMUDGE) {
            drawingTool = DrawingView.TOOL_SMUDGE;
        } else {
            return false;
        }
        drawingView.setTool(drawingTool);
        currentTool = tool;
        updatePenIcon(tool);
        styleToggle(btnPen, false);
        for (int i = 0; i < menuButtons.length; i++) {
            styleStrip(menuButtons[i], MENU_TOOLS[i] == tool);
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Taille et opacité (séparées pour le stylo et la gomme)
    // ------------------------------------------------------------------


    /** Affiche sur les curseurs les valeurs de l'outil actif. */
    private void refreshToolSliders() {
        if (seekSize == null || seekOpacity == null || drawingView == null) {
            return;
        }
        float px = drawingView.getToolSize();
        int pct = Math.max(1, Math.round(drawingView.getToolOpacity() * 100f / 255f));
        seekSize.setProgress(sizeToProg(px));
        textSize.setText(fmtSize(px));
        updateSizeBtn(px);
        seekOpacity.setProgress(pct);
        textOpacity.setText(pct + " %");
        updateFillBar();
        updateColorBtn();
    }

    private void saveToolSettings(android.content.SharedPreferences prefs) {
        prefs.edit()
                .putFloat("pen_size", drawingView.getPenSize())
                .putInt("pen_op", drawingView.getPenOpacity())
                .putFloat("er_size", drawingView.getEraserSize())
                .putInt("er_op", drawingView.getEraserOpacity())
                .apply();
    }

    // ------------------------------------------------------------------
    // Taille et opacité (séparées pour le stylo et la gomme)
    // ------------------------------------------------------------------

    private void setupSizeSlider() {
        final android.content.SharedPreferences prefs =
                getSharedPreferences("nasta_tools", MODE_PRIVATE);
        drawingView.setToolSettings(
                prefs.getFloat("pen_size", 6f), prefs.getInt("pen_op", 255),
                prefs.getFloat("er_size", 6f), prefs.getInt("er_op", 255));
        refreshToolSliders();

        seekSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                float px = progToSize(progress);
                drawingView.setSize(px);
                textSize.setText(fmtSize(px));
        updateSizeBtn(px);
        showStrokePreview();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                saveToolSettings(prefs);
            }
        });

        seekOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                int pct = Math.max(1, progress);
                drawingView.setToolOpacity(Math.round(pct * 255f / 100f));
                textOpacity.setText(pct + " %");
                showStrokePreview();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                saveToolSettings(prefs);
            }
        });
    }

    // ------------------------------------------------------------------
    // Masquer / afficher les barres d'outils
    // ------------------------------------------------------------------

    private boolean barsHidden = false;

    // ------------------------------------------------------------------
    // Panneau d'outils (glisser depuis le bord gauche)
    // ------------------------------------------------------------------

    private void nudge(boolean size, int d) {
        if (size) {
            int np = Math.max(0, Math.min(seekSize.getMax(), seekSize.getProgress() + d)); float px = progToSize(np);
            seekSize.setProgress(np);
            drawingView.setSize(px);
            textSize.setText(fmtSize(px));
        updateSizeBtn(px);
        } else {
            int pct = Math.max(1, Math.min(100, seekOpacity.getProgress() + d));
            seekOpacity.setProgress(pct);
            drawingView.setToolOpacity(Math.round(pct * 255f / 100f));
            textOpacity.setText(pct + " %");
        }
        saveToolSettings(getSharedPreferences("nasta_tools", MODE_PRIVATE));
    }

    private void setupNudge() {
        findViewById(R.id.btnSizeUp).setOnClickListener(v -> nudge(true, 1));
        findViewById(R.id.btnSizeDown).setOnClickListener(v -> nudge(true, -1));
        findViewById(R.id.btnOpUp).setOnClickListener(v -> nudge(false, 1));
        findViewById(R.id.btnOpDown).setOnClickListener(v -> nudge(false, -1));
    }

    private SidePanel sidePanel;

    private android.graphics.drawable.Drawable swatchDrawable(final int color) {
        final float d = getResources().getDisplayMetrics().density;
        return new android.graphics.drawable.Drawable() {
            final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(android.graphics.Canvas c) {
                android.graphics.Rect r = getBounds();
                float s = 6f * d;
                for (float y = r.top; y < r.bottom; y += s) {
                    for (float x = r.left; x < r.right; x += s) {
                        p.setColor((((int) ((x - r.left) / s) + (int) ((y - r.top) / s)) % 2 == 0) ? 0xFFFFFFFF : 0xFFBDBDBD);
                        c.drawRect(x, y, Math.min(x + s, r.right), Math.min(y + s, r.bottom), p);
                    }
                }
                p.setColor(color);
                android.graphics.Path t = new android.graphics.Path();
                t.moveTo(r.right, r.top);
                t.lineTo(r.right, r.bottom);
                t.lineTo(r.left, r.bottom);
                t.close();
                c.drawPath(t, p);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(2f * d);
                p.setColor(0xFFF5F5F5);
                c.drawRect(r.left + d, r.top + d, r.right - d, r.bottom - d, p);
                p.setStyle(android.graphics.Paint.Style.FILL);
            }
            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    private void updateColorBtn() {
        View b = findViewById(R.id.btnColor);
        if (b == null || drawingView == null) {
            return;
        }
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        g.setColor(drawingView.getToolColor() | 0xFF000000);
        g.setStroke(Math.round(2 * getResources().getDisplayMetrics().density), 0xFFF5F5F5);
        g.setCornerRadius(6f * getResources().getDisplayMetrics().density);
        b.setBackground(swatchDrawable(drawingView.getToolColor() | 0xFF000000));
        if (b.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) b.getLayoutParams();
            if (lp.weight != 0f) {
                float d = getResources().getDisplayMetrics().density;
                lp.weight = 0f;
                lp.width = (int) (38 * d);
                lp.leftMargin = (int) (10 * d);
                lp.rightMargin = (int) (10 * d);
                b.setLayoutParams(lp);
            }
        }
    }

    private void setupColorBtn() {
        findViewById(R.id.btnColor).setOnClickListener(v ->
                ColorPickerDialog.show(this, drawingView.getToolColor(), col -> {
                    drawingView.setColor(col);
                    saveToolSettings(getSharedPreferences("nasta_tools", MODE_PRIVATE));
                    refreshToolSliders();
                }));
        updateColorBtn();
    }

    private void setupSync() {
        sync = SyncManager.get(this);
        sync.bind(this, new SyncManager.Listener() {
            @Override public void onStatus(boolean connected) {
                if (syncBtn != null) syncBtn.setBackgroundColor(connected ? 0xCC2E7D32 : 0xCC2B2B2B);
            }
            @Override public void onReceived(String type, String folder, java.io.File zip) {
                receiveSync(type, folder, zip);
            }
        });
        syncBtn = new ImageButton(this);
        syncBtn.setImageResource(R.drawable.ic_sync_partner);
        syncBtn.setContentDescription("Synchroniser avec le partenaire");
        syncBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
        syncBtn.setBackgroundColor(sync.isConnected() ? 0xCC2E7D32 : 0xCC2B2B2B);
        syncBtn.setOnClickListener(v -> {
            if (!sync.isConnected()) { sync.openDialog(); return; }
            persist(true);
            sync.send(project);
        });
        syncBtn.setOnLongClickListener(v -> { sync.openDialog(); return true; });
        android.view.ViewGroup par = (android.view.ViewGroup) toolMenu.getParent();
        if (par instanceof android.widget.FrameLayout) {
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(dp(40), dp(40));
            lp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
            lp.setMargins(0, dp(8), dp(8), 0);
            par.addView(syncBtn, lp);
        }
    }

    private void receiveSync(String type, String folder, java.io.File zip) {
        runOnUiThread(() -> {
            persist(true);
            new Thread(() -> {
                try {
                    sync.apply(type, folder, zip);
                } catch (Exception e) {
                    runOnUiThread(() -> android.widget.Toast.makeText(this, "Synchro impossible : " + e.getMessage(), android.widget.Toast.LENGTH_LONG).show());
                    return;
                } finally {
                    zip.delete();
                }
                runOnUiThread(() -> {
                    if (type.equals(project.type) && folder.equals(project.folder)) {
                        Project fresh = store.load(project.key());
                        if (fresh != null) {
                            project = fresh;
                            currentPage = Math.max(0, Math.min(fresh.currentPage, fresh.pageCount - 1));
                            skipPersistOnce = true;
                            recreate();
                        }
                    } else {
                        android.widget.Toast.makeText(this, "Projet reçu : " + folder, android.widget.Toast.LENGTH_LONG).show();
                    }
                });
            }).start();
        });
    }

    private void setupSidePanel() {
        sidePanel = new SidePanel(this);
        sidePanel.addHeader("Dessin");
        sidePanel.addItem(R.drawable.ic_pencil_nasta, "Crayon physique", () -> showPenDialog());
        sidePanel.addItem(R.drawable.ic_p_transform, "Transformer", () -> importer.transformLayer());
        sidePanel.addItem(R.drawable.ic_p_auto, "Dessin automatique", () -> findViewById(R.id.menuAuto).performClick());
        sidePanel.addItem(R.drawable.ic_p_color, "ColorAuto", () -> {
            android.content.Intent pick = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            pick.setType("image/*");
            startActivityForResult(pick, 88);
        });
        sidePanel.addItem(R.drawable.ic_p_cases, "Cases", () -> PanelTool.start(this, drawingView));
        sidePanel.addItem(R.drawable.ic_p_trame, "Trames et effets", () -> showEffects());
        sidePanel.addItem(R.drawable.ic_p_trame, "Soleil", () -> SunTool.start(this, drawingView));
        sidePanel.addItem(R.drawable.ic_p_trame, "Onomatopées", () -> OnomaTool.show(this, importer));
        sidePanel.addItem(R.drawable.ic_p_trame, "Bulles", () -> BubbleTool.show(this, importer));
        sidePanel.addItem(R.drawable.ic_p_trame, "Lignes de vitesse", () -> LignesTool.start(this, drawingView));
        sidePanel.addItem(R.drawable.ic_p_filter, "Filtres", () ->
                ExtraTools.showFilters(this, drawingView));
        sidePanel.addHeader("3D et poses");
        sidePanel.addItem(R.drawable.ic_p_mannequin, "Mannequin 3D", () -> new ModelHub(this, this::ajouter3D).show("#mannequin"));
        sidePanel.addItem(R.drawable.ic_p_pose, "Poses 2D", () -> { MannequinTool.importer = importer; MannequinTool.show(this, drawingView); });
        sidePanel.addItem(R.drawable.ic_p_3d, "3D", () -> new ModelHub(this, this::ajouter3D).show());
        sidePanel.addHeader("Texte et page");
        sidePanel.addItem(R.drawable.ic_p_font, "Polices", () -> textTool.showGallery());
        sidePanel.addItem(R.drawable.ic_p_papier, "Papier", () -> drawingView.togglePaper());
        sidePanel.addItem(R.drawable.ic_art_play, "Lire", () -> { persist(true); android.content.Intent ri = new android.content.Intent(this, ReaderActivity.class); ri.putExtra(ReaderActivity.EXTRA_KEY, project.key()); startActivity(ri); });
        sidePanel.addHeader("Projet");
        sidePanel.addItem(R.drawable.ic_art_play, "Tutoriel", () -> { persist(true); android.content.Intent ti = new android.content.Intent(this, TimelapseActivity.class); ti.putExtra(TimelapseActivity.EXTRA_KEY, project.key()); ti.putExtra(TimelapseActivity.EXTRA_PAGE, currentPage); ti.putExtra("tuto", true); startActivity(ti); });
        sidePanel.addItem(R.drawable.ic_p_retour, "Quitter l'atelier", () -> quitWorkspace());
        sidePanel.addItem(R.drawable.ic_p_save, Project.TYPE_ANIMATION.equals(project.type) ? "Exporter l'animation" : "Enregistrer sur le téléphone", () -> { if (Project.TYPE_ANIMATION.equals(project.type)) { persist(true); AnimationExporter.choose(this, project, store); } else { persist(true); if (project.pageCount > 1) SeriesExport.choose(this, project, store); else ExportDialog.show(this, drawingView.exportBitmap(), project); } });

        final View edge = findViewById(R.id.edgeSwipe);
        final float threshold = dp(48);
        edge.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private boolean fired;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                int a = e.getActionMasked();
                if (a == android.view.MotionEvent.ACTION_DOWN) {
                    downX = e.getRawX();
                    fired = false;
                } else if (a == android.view.MotionEvent.ACTION_MOVE
                        && !fired && e.getRawX() - downX > threshold) {
                    fired = true;
                    sidePanel.open();
                }
                return true;
            }
        });
    }
    private int[] barStates;

    private void setupToggleBars() {
        findViewById(R.id.btnToggleBars).setOnClickListener(v -> {
            final View holder = (View) drawingView.getParent();
            final android.view.ViewGroup root = (android.view.ViewGroup) holder.getParent();
            if (!barsHidden) {
                barStates = new int[root.getChildCount()];
                for (int i = 0; i < root.getChildCount(); i++) {
                    View c = root.getChildAt(i);
                    barStates[i] = c.getVisibility();
                    if (c != holder) {
                        c.setVisibility(View.GONE);
                    }
                }
                barsHidden = true;
            } else {
                for (int i = 0; i < root.getChildCount(); i++) {
                    View c = root.getChildAt(i);
                    if (c != holder && barStates != null && i < barStates.length) {
                        c.setVisibility(barStates[i]);
                    }
                }
                barsHidden = false;
            }
        });
    }

    // ------------------------------------------------------------------
    // Réglages du remplissage
    // ------------------------------------------------------------------

    private View fillBar;
    private SeekBar seekFillTol;
    private SeekBar seekFillExp;
    private TextView textFillTol;
    private TextView textFillExp;
    private android.widget.CheckBox chkFillAll;
    private android.widget.CheckBox chkFillGap;

    private void setupFillBar() {
        final android.content.SharedPreferences prefs =
                getSharedPreferences("nasta_tools", MODE_PRIVATE);
        fillBar = findViewById(R.id.fillBar);
        seekFillTol = findViewById(R.id.seekFillTol);
        seekFillExp = findViewById(R.id.seekFillExp);
        textFillTol = findViewById(R.id.textFillTol);
        textFillExp = findViewById(R.id.textFillExp);
        chkFillAll = findViewById(R.id.chkFillAll);
        chkFillGap = findViewById(R.id.chkFillGap);

        seekFillTol.setProgress(prefs.getInt("fill_tol", 12));
        seekFillExp.setProgress(prefs.getInt("fill_exp", 1));
        chkFillAll.setChecked(prefs.getBoolean("fill_all", true));
        chkFillGap.setChecked(prefs.getInt("fill_gap", 0) > 0);
        pushFillOptions(prefs);

        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    pushFillOptions(prefs);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                pushFillOptions(prefs);
            }
        };
        seekFillTol.setOnSeekBarChangeListener(l);
        seekFillExp.setOnSeekBarChangeListener(l);
        chkFillAll.setOnCheckedChangeListener((b, checked) -> pushFillOptions(prefs));
        chkFillGap.setOnCheckedChangeListener((b, checked) -> pushFillOptions(prefs));
    }

    private void pushFillOptions(android.content.SharedPreferences prefs) {
        int tol = seekFillTol.getProgress();
        int exp = seekFillExp.getProgress();
        int gap = chkFillGap.isChecked() ? 3 : 0;
        boolean all = chkFillAll.isChecked();
        textFillTol.setText(tol + " %");
        textFillExp.setText(exp + " px");
        drawingView.setFillOptions(tol, exp, gap, all);
        prefs.edit()
                .putInt("fill_tol", tol)
                .putInt("fill_exp", exp)
                .putInt("fill_gap", gap)
                .putBoolean("fill_all", all)
                .apply();
    }

    private void updateFillBar() {
        if (fillBar == null || drawingView == null) {
            return;
        }
        fillBar.setVisibility(drawingView.isFillToolActive() ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------
    // Le bouton du stylo prend l'icône de l'outil actif
    // ------------------------------------------------------------------

    private void updateLayerCount() {
        if (drawingView == null) { return; }
        ImageButton b = findViewById(R.id.btnLayers);
        if (b == null) { return; }
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(bm);
        android.graphics.drawable.Drawable ic = getResources().getDrawable(R.drawable.ic_layers, null);
        ic.setBounds(0, 0, 96, 96);
        ic.draw(c);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(24f, 14f, 72f, 62f, 6f, 6f, p);
        p.setColor(0xFF000000);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setFakeBoldText(true);
        p.setTextSize(32f);
        c.drawText(String.valueOf(drawingView.getLayers().size()), 48f, 49f, p);
        b.setImageTintList(null);
        b.setImageBitmap(bm);
    }

    private TextView sizeDot;
    private static float progToSize(int p) { return p < 100 ? (p + 1) / 10f : p - 89; }
    private static int sizeToProg(float s) { return s <= 10f ? Math.max(0, Math.round(s * 10f) - 1) : Math.min(169, Math.round(s) + 89); }
    private static String fmtSize(float s) { return (s < 10f ? String.format(java.util.Locale.US, "%.1f", s) : String.valueOf(Math.round(s))) + " px"; }

    private void updateSizeBtn(float px) {
        LinearLayout bar = findViewById(R.id.bottomBar);
        if (bar == null) { return; }
        if (sizeDot == null) {
            sizeDot = new TextView(this);
            sizeDot.setGravity(android.view.Gravity.BOTTOM | android.view.Gravity.END); sizeDot.setPadding(0, 0, (int) (6 * getResources().getDisplayMetrics().density), (int) (5 * getResources().getDisplayMetrics().density));
            sizeDot.setTextColor(0xFFFFFFFF);
            sizeDot.setTextSize(12f);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(0xFF000000);
            g.setStroke(2, 0xFFFFFFFF);
            sizeDot.setBackground(g);
            float d = getResources().getDisplayMetrics().density;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (40 * d), (int) (40 * d));
            lp.gravity = android.view.Gravity.CENTER_VERTICAL;
            bar.addView(sizeDot, bar.indexOfChild(findViewById(R.id.btnColor)), lp);
        }
        sizeDot.setText(fmtSize(px).replace(" px", ""));
    }

    private void ajouter3D(android.graphics.Bitmap bmp) {
        if (drawingView == null || !drawingView.addFittedLayer("3D", bmp)) {
            android.widget.Toast.makeText(this, "Calque 3D non ajouté", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private TextView backArrow;
    private void addBackArrow() {
        LinearLayout bar = findViewById(R.id.bottomBar);
        if (bar == null || backArrow != null || findViewById(FrameStrip.ID) != null) { return; }
        backArrow = barArrow("←");
        backArrow.setOnClickListener(v -> onBackPressed());
        bar.addView(backArrow, new LinearLayout.LayoutParams(0, (int) (44 * getResources().getDisplayMetrics().density), 1f));
    }

    private View strokePreview;
    private final Runnable hideStrokePreview = () -> {
        if (strokePreview != null) { strokePreview.setVisibility(View.GONE); }
    };

    private void showStrokePreview() {
        if (drawingView == null || seekSize == null || seekOpacity == null
                || !(drawingView.getParent() instanceof android.widget.FrameLayout)) { return; }
        final float d = getResources().getDisplayMetrics().density;
        if (strokePreview == null) {
            strokePreview = new View(this) {
                private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                private final android.graphics.Path path = new android.graphics.Path();
                @Override
                protected void onDraw(android.graphics.Canvas c) {
                    int w = getWidth(), h = getHeight();
                    int sq = Math.max(4, (int) (8 * d));
                    p.setStyle(android.graphics.Paint.Style.FILL);
                    for (int yy = 0; yy * sq < h; yy++) {
                        for (int xx = 0; xx * sq < w; xx++) {
                            p.setColor(((xx + yy) & 1) == 0 ? 0xFFE0E0E0 : 0xFFFFFFFF);
                            c.drawRect(xx * sq, yy * sq, Math.min(w, (xx + 1) * sq), Math.min(h, (yy + 1) * sq), p);
                        }
                    }
                    float size = Math.min(progToSize(seekSize.getProgress()), h * 0.7f);
                    int pct = Math.max(1, seekOpacity.getProgress());
                    p.setStyle(android.graphics.Paint.Style.STROKE);
                    p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                    p.setStrokeWidth(size);
                    p.setColor(drawingView.getToolColor() | 0xFF000000);
                    p.setAlpha(pct * 255 / 100);
                    path.reset();
                    path.moveTo(w * 0.12f, h * 0.6f);
                    path.cubicTo(w * 0.35f, h * 0.05f, w * 0.6f, h * 0.95f, w * 0.88f, h * 0.4f);
                    c.drawPath(path, p);
                }
            };
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                    (int) (220 * d), (int) (90 * d), android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL);
            lp.topMargin = (int) (110 * d);
            ((android.view.ViewGroup) drawingView.getParent()).addView(strokePreview, lp);
        }
        strokePreview.setVisibility(View.VISIBLE);
        strokePreview.bringToFront();
        strokePreview.invalidate();
        handler.removeCallbacks(hideStrokePreview);
        handler.postDelayed(hideStrokePreview, 700);
    }

    private void updatePenIcon(int tool) {
        View cb = findViewById(R.id.btnColor);
        if (cb != null) { cb.setVisibility(tool == T_ERASER ? View.GONE : View.VISIBLE); }
        if (btnPen == null) {
            return;
        }
        int res;
        String name;
        if (tool == T_BLUR) {
            res = R.drawable.ic_t_blur;
            name = "Flou";
        } else if (tool == T_FILL) {
            res = R.drawable.ic_t_fill;
            name = "Remplissage";
        } else if (tool == T_LASSO) {
            res = R.drawable.ic_t_lasso;
            name = "Lasso";
        } else if (tool == T_SMUDGE) {
            res = R.drawable.ic_t_smudge;
            name = "Estompe";
        } else if (tool == T_ERASER) {
            res = R.drawable.ic_t_pen;
            name = "Gomme";
        } else {
            res = R.drawable.ic_t_pen;
            name = "Stylo";
        }
        btnPen.setImageResource(res);
        btnPen.setContentDescription(name);
        btnPen.animate().rotation(tool == T_ERASER ? 180f : 0f).setDuration(180).start();
        btnPen.post(() -> styleToggle(btnPen, true));
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        updateLayerCount();
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(
                    android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    private void setupPen() {
        applyPen();
    }

    private void applyPen() {
        android.content.SharedPreferences p = getSharedPreferences("pen", MODE_PRIVATE);
        DrawingView dv = findViewById(R.id.drawingView);
        boolean on = p.getBoolean("on", false);
        float dp = getResources().getDisplayMetrics().density;
        dv.setPen(on ? p.getInt("dist", 90) * dp : 0f);
        dv.setPenStyle(p.getInt("angle", 28), p.getInt("size", 100) / 100f, p.getInt("tip", 26));
        dv.pipetteOn = p.getBoolean("pipette", true);
    }

    private void showPenDialog() {
        android.content.SharedPreferences p = getSharedPreferences("pen", MODE_PRIVATE);
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, pad / 2);
        penSwitch(box, p, "on", "Crayon physique", false);
        penSlider(box, p, "dist", "Distance de la pointe", 30, 220, 90);
        penSlider(box, p, "angle", "Inclinaison", 0, 60, 28);
        penSlider(box, p, "size", "Taille du crayon (%)", 60, 150, 100);
        penSlider(box, p, "tip", "Longueur de la pointe", 14, 48, 26);
        penSwitch(box, p, "pipette", "Pipette par appui long", true);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this).setTitle("Crayon").setView(scroll)
                .setPositiveButton("OK", null).show();
    }

    private void penSwitch(android.widget.LinearLayout box, android.content.SharedPreferences p,
            String key, String label, boolean def) {
        android.widget.Switch s = new android.widget.Switch(this);
        s.setText(label);
        s.setChecked(p.getBoolean(key, def));
        s.setOnCheckedChangeListener((view, on) -> {
            p.edit().putBoolean(key, on).apply();
            applyPen();
        });
        box.addView(s);
    }

    private void penSlider(android.widget.LinearLayout box, android.content.SharedPreferences p,
            String key, String label, int min, int max, int def) {
        TextView t = new TextView(this);
        android.widget.SeekBar bar = new android.widget.SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(p.getInt(key, def) - min);
        t.setText(label + " : " + p.getInt(key, def));
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int value, boolean user) {
                p.edit().putInt(key, min + value).apply();
                t.setText(label + " : " + (min + value));
                applyPen();
            }
            public void onStartTrackingTouch(android.widget.SeekBar s) { }
            public void onStopTrackingTouch(android.widget.SeekBar s) { }
        });
        box.addView(t);
        box.addView(bar);
    }

    private void colorAuto(android.net.Uri uri) {
        final android.graphics.Bitmap art = drawingView.exportBitmap();
        android.widget.Toast.makeText(this, "ColorAuto en cours…", android.widget.Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            android.graphics.Bitmap colors = null;
            try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                android.graphics.Bitmap ref = android.graphics.BitmapFactory.decodeStream(in);
                if (ref != null) {
                    colors = ColorAuto.color(art, ref);
                }
            } catch (Exception | OutOfMemoryError ignored) {
                colors = null;
            }
            final android.graphics.Bitmap res = colors;
            runOnUiThread(() -> {
                boolean ok = res != null && drawingView.addLayer("ColorAuto")
                        && drawingView.replaceLayerContent(drawingView.getSelectedLayer(), res);
                if (ok) {
                    updateLayerCount();
                }
                android.widget.Toast.makeText(this, ok ? "Couleurs ajoutées" : "ColorAuto impossible",
                        android.widget.Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private void showEffects() {
        EffectHub h = new EffectHub(this);
        h.add(1, "Remplissage de trame", () -> ExtraTools.showTrame(this, drawingView));
        h.add(1, "Lignes de vitesse", () -> LignesTool.start(this, drawingView));
        h.add(1, "Soleil", () -> SunTool.start(this, drawingView));
        h.add(1, "Speed lines rapides", () -> FxTool.draw(drawingView, 1, ""));
        h.add(2, "Onomatopées", () -> OnomaTool.show(this, importer));
        for (String s : new String[]{"ドン", "バキッ", "ゴゴゴ", "ドカーン", "シュッ", "バン", "ズバッ", "ドキドキ", "ギリッ", "ハァハァ", "シーン"}) {
            h.add(2, s, () -> FxTool.draw(drawingView, 4, s));
        }
        h.add(3, "Bulles", () -> BubbleTool.show(this, importer));
        String[] b = {"Colère", "Cri", "Pensée", "Chuchotement", "Parole calme"};
        for (int i = 0; i < b.length; i++) {
            final int n = i;
            h.add(3, b[i], () -> FxPanel.bubble(drawingView, n));
        }
        h.add(4, "Impact", () -> FxTool.draw(drawingView, 0, ""));
        h.add(4, "Onde de choc", () -> FxTool.draw(drawingView, 2, ""));
        h.add(4, "Poussière", () -> FxTool.draw(drawingView, 3, ""));
        h.show();
    }
}
