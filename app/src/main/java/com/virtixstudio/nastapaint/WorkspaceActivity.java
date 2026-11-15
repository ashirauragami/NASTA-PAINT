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
            0xFF000000, 0xFFFFFFFF, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835,
            0xFF43A047, 0xFF1E88E5, 0xFF8E24AA, 0xFF6D4C41, 0xFF757575
    };

    private ProjectStore store;
    private Project project;
    private int currentPage = 0;

    private DrawingView drawingView;
    private TextView textTitle;
    private TextView textPage;
    private TextView textSize;
    private Button btnPen;
    private Button btnEraser;
    private Button btnUndo;
    private Button btnRedo;
    private Button btnPrev;
    private Button btnNext;
    private LinearLayout colorRow;
    private SeekBar seekSize;

    private int selectedColor = Color.BLACK;
    private ReferenceHelper reference;
    private ImageImporter importer;
    private boolean eraserActive = false;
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
        textTitle = findViewById(R.id.textTitle);
        textPage = findViewById(R.id.textPage);
        textSize = findViewById(R.id.textSize);
        btnPen = findViewById(R.id.btnPen);
        btnEraser = findViewById(R.id.btnEraser);
        btnUndo = findViewById(R.id.btnUndo);
        btnRedo = findViewById(R.id.btnRedo);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        colorRow = findViewById(R.id.colorRow);
        seekSize = findViewById(R.id.seekSize);
        View pageBar = findViewById(R.id.pageBar);

        textTitle.setText(project.title);
        pageBar.setVisibility(project.pageCount > 1 ? View.VISIBLE : View.GONE);

        drawingView.setListener(() -> {
            updateHistoryButtons();
            scheduleAutosave();
        });

        setupButtons();
        buildColors();
        ColorPickerDialog.setup(this, colorRow, drawingView, selectedColor, () -> selectTool(false));
        setupSizeSlider();

        currentPage = Math.max(0, Math.min(project.currentPage, project.pageCount - 1));
        if (!loadPage(currentPage)) {
            finish();
            return;
        }
        selectTool(false);
    }

    // ------------------------------------------------------------------
    // Interface
    // ------------------------------------------------------------------

    private void setupButtons() {
        findViewById(R.id.btnBack).setOnClickListener(v -> onBackPressed());

        findViewById(R.id.btnSave).setOnClickListener(v -> {
            persist(true);
            Toast.makeText(WorkspaceActivity.this, R.string.saved, Toast.LENGTH_SHORT).show();
        });

        btnPen.setOnClickListener(v -> selectTool(false));
        btnEraser.setOnClickListener(v -> selectTool(true));

        btnUndo.setOnClickListener(v -> {
            drawingView.undo();
            updateHistoryButtons();
        });
        btnRedo.setOnClickListener(v -> {
            drawingView.redo();
            updateHistoryButtons();
        });

        findViewById(R.id.btnClear).setOnClickListener(v -> confirmClear());
        findViewById(R.id.btnBrush).setOnClickListener(v -> WorkspaceDialogs.showBrushes(this, drawingView));
        findViewById(R.id.btnLayers).setOnClickListener(v -> WorkspaceDialogs.showLayers(this, drawingView));

        btnPrev.setOnClickListener(v -> goToPage(currentPage - 1));
        btnNext.setOnClickListener(v -> goToPage(currentPage + 1));
        textPage.setOnClickListener(v -> askPage());
        reference = new ReferenceHelper(this);
        findViewById(R.id.btnReference).setOnClickListener(v -> reference.onClick());
        findViewById(R.id.btnReference).setVisibility(View.GONE);
        importer = new ImageImporter(this, drawingView);
    }

    private void selectTool(boolean eraser) {
        eraserActive = eraser;
        drawingView.setTool(eraser ? DrawingView.TOOL_ERASER : DrawingView.TOOL_PEN);
        styleToggle(btnPen, !eraser);
        styleToggle(btnEraser, eraser);
    }

    private void styleToggle(Button b, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(14));
        if (on) {
            g.setColor(Color.WHITE);
            b.setTextColor(Color.BLACK);
        } else {
            g.setColor(0xFF232326);
            g.setStroke(dp(1), 0xFF38383D);
            b.setTextColor(Color.WHITE);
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
                selectTool(false);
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
            g.setStroke(selected ? dp(3) : dp(1), selected ? Color.WHITE : 0xFF555555);
            swatches.get(i).setBackground(g);
        }
    }

    private void setupSizeSlider() {
        seekSize.setProgress(5);
        drawingView.setSize(6f);
        textSize.setText(getString(R.string.size_value, 6));
        seekSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int px = progress + 1;
                drawingView.setSize(px);
                textSize.setText(getString(R.string.size_value, px));
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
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
        textPage.setText(getString(R.string.page_label, currentPage + 1, project.pageCount));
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
        Bitmap bmp;
        try {
            bmp = store.readPage(project, index);
        } catch (IOException e) {
            Toast.makeText(this, R.string.err_load, Toast.LENGTH_LONG).show();
            return false;
        }
        drawingView.setPage(bmp, project.width, project.height, index);
        currentPage = index;
        updatePageUi();
        updateHistoryButtons();
        return true;
    }

    private void goToPage(int index) {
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
    // Enregistrement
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
        final Bitmap snap = wasDirty ? drawingView.snapshot() : null;
        final List<String> log = drawingView.drainLog();
        final int page = currentPage;

        if (wasDirty) {
            drawingView.clearDirty();
            project.updatedAt = System.currentTimeMillis();
        }
        project.currentPage = page;
        final Project copy = project.copy();

        Future<?> task = io.submit(() -> {
            try {
                if (snap != null) {
                    store.writePage(copy, page, snap);
                    snap.recycle();
                }
                store.save(copy);
                store.appendLog(copy, log);
            } catch (IOException e) {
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
    protected void onPause() {
        persist(true);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (importer != null && importer.isActive()) {
            importer.cancel();
            return;
        }
        persist(true);
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(autosave);
        io.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (importer != null) {
            importer.onActivityResult(requestCode, resultCode, data);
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
}
