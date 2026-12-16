package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Outil Texte : écrire un texte, choisir la police (import .ttf/.otf), puis le placer comme calque. */
public class TextTool {

    public static final int REQ_FONT = 4107;
    private static final int MAX_DIM = 4096;
    private static final long MAX_FONT_BYTES = 30L * 1024L * 1024L;
    private static final int[] PALETTE = {
            0xFF000000, 0xFFFFFFFF, 0xFFE53935, 0xFFFB8C00,
            0xFFFDD835, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA
    };

    private static class FontItem {
        final String label;
        final Typeface typeface;
        final File file;

        FontItem(String label, Typeface typeface, File file) {
            this.label = label;
            this.typeface = typeface;
            this.file = file;
        }
    }

    private final Activity activity;
    private final DrawingView drawing;
    private final ImageImporter importer;

    private final List<FontItem> fonts = new ArrayList<>();
    private int selectedFont = 0;
    private boolean bold = false;
    private boolean italic = false;
    private boolean outline = false;
    private int textColor = Color.BLACK;
    private int sizePct = 8;
    private String lastText = "";
    private Runnable fontsChanged;
    private volatile String lastImported;

    public TextTool(Activity activity, DrawingView drawing, ImageImporter importer) {
        this.activity = activity;
        this.drawing = drawing;
        this.importer = importer;
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    private void toast(String msg) {
        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------------
    // Polices
    // ------------------------------------------------------------------

    private File fontDir() {
        File d = new File(activity.getFilesDir(), "fonts");
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    private void loadFonts() {
        fonts.clear();
        fonts.add(new FontItem("Sans", Typeface.DEFAULT, null));
        fonts.add(new FontItem("Sans fin",
                Typeface.create("sans-serif-light", Typeface.NORMAL), null));
        fonts.add(new FontItem("Sans condensé",
                Typeface.create("sans-serif-condensed", Typeface.NORMAL), null));
        fonts.add(new FontItem("Serif", Typeface.SERIF, null));
        fonts.add(new FontItem("Monospace", Typeface.MONOSPACE, null));
        fonts.add(new FontItem("Manuscrit",
                Typeface.create("cursive", Typeface.NORMAL), null));
        File[] files = fontDir().listFiles();
        if (files != null) {
            Arrays.sort(files);
            for (File f : files) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (!(n.endsWith(".ttf") || n.endsWith(".otf") || n.endsWith(".ttc"))) {
                    continue;
                }
                try {
                    Typeface t = Typeface.createFromFile(f);
                    if (t != null) {
                        String label = f.getName();
                        int dot = label.lastIndexOf('.');
                        if (dot > 0) {
                            label = label.substring(0, dot);
                        }
                        fonts.add(new FontItem(label, t, f));
                    }
                } catch (RuntimeException ignored) {
                    // police illisible : ignorée
                }
            }
        }
    }

    private void pickFont() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            activity.startActivityForResult(
                    Intent.createChooser(i, "Choisir une police (.ttf, .otf ou .zip)"), REQ_FONT);
        } catch (ActivityNotFoundException e) {
            toast("Aucune application pour choisir un fichier");
        }
    }

    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_FONT || resultCode != Activity.RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        final Uri uri = data.getData();
        final String name = displayName(uri);
        new Thread(() -> {
            final String error = importFont(uri, name);
            activity.runOnUiThread(() -> {
                if (activity.isFinishing()) {
                    return;
                }
                if (error != null) {
                    toast(error);
                    return;
                }
                loadFonts();
                for (int i = 0; i < fonts.size(); i++) {
                    FontItem fi = fonts.get(i);
                    if (fi.file != null && fi.file.getName().equals(lastImported)) {
                        selectedFont = i;
                    }
                }
                toast("Police ajoutée");
                if (fontsChanged != null) {
                    fontsChanged.run();
                }
            });
        }).start();
    }

    private String displayName(Uri uri) {
        String name = null;
        android.database.Cursor c = null;
        try {
            c = activity.getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME},
                    null, null, null);
            if (c != null && c.moveToFirst()) {
                name = c.getString(0);
            }
        } catch (RuntimeException ignored) {
            // nom inconnu
        } finally {
            if (c != null) {
                c.close();
            }
        }
        if (name == null) {
            name = uri.getLastPathSegment();
        }
        return name == null ? "police.ttf" : name;
    }

    /** Extrait toutes les polices d'un .zip. Retourne null si au moins une a été ajoutée. */
    private String importZip(Uri uri) {
        int count = 0;
        long all = 0L;
        try {
            InputStream raw = activity.getContentResolver().openInputStream(uri);
            if (raw == null) {
                return "Impossible de lire ce fichier.";
            }
            java.util.zip.ZipInputStream zin =
                    new java.util.zip.ZipInputStream(new java.io.BufferedInputStream(raw));
            try {
                java.util.zip.ZipEntry e;
                int seen = 0;
                while ((e = zin.getNextEntry()) != null && seen < 500) {
                    seen++;
                    if (e.isDirectory()) {
                        continue;
                    }
                    String full = e.getName();
                    int slash = Math.max(full.lastIndexOf('/'), full.lastIndexOf('\\'));
                    String base = slash >= 0 ? full.substring(slash + 1) : full;
                    String low = base.toLowerCase(Locale.ROOT);
                    if (full.startsWith("__MACOSX") || base.startsWith(".")
                            || !(low.endsWith(".ttf") || low.endsWith(".otf") || low.endsWith(".ttc"))) {
                        continue;
                    }
                    if (count >= 20 || all > 3L * MAX_FONT_BYTES) {
                        break;
                    }
                    String safe = base.replaceAll("[^A-Za-z0-9._ -]", "_");
                    File dest = new File(fontDir(), safe);
                    File tmp = new File(fontDir(), safe + ".tmp");
                    boolean ok = true;
                    FileOutputStream out = new FileOutputStream(tmp);
                    try {
                        byte[] buf = new byte[8192];
                        long total = 0L;
                        int n;
                        while ((n = zin.read(buf)) > 0) {
                            total += n;
                            if (total > MAX_FONT_BYTES) {
                                ok = false;
                                break;
                            }
                            out.write(buf, 0, n);
                        }
                        out.flush();
                        all += total;
                    } finally {
                        out.close();
                    }
                    if (ok) {
                        try {
                            Typeface.createFromFile(tmp);
                        } catch (RuntimeException ex) {
                            ok = false;
                        }
                    }
                    if (ok) {
                        dest.delete();
                        if (tmp.renameTo(dest)) {
                            lastImported = safe;
                            count++;
                        } else {
                            tmp.delete();
                        }
                    } else {
                        tmp.delete();
                    }
                }
            } finally {
                zin.close();
            }
        } catch (IOException | RuntimeException ex) {
            if (count == 0) {
                return "Impossible de lire ce fichier .zip.";
            }
        }
        return count > 0 ? null : "Aucune police (.ttf, .otf ou .zip) dans ce .zip.";
    }

    /** Copie la police dans le dossier de l'appli. Retourne null si tout va bien, sinon un message d'erreur. */
    private String importFont(Uri uri, String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".zip")) {
            return importZip(uri);
        }
        if (!(lower.endsWith(".ttf") || lower.endsWith(".otf") || lower.endsWith(".ttc"))) {
            return "Ce fichier n'est pas une police (.ttf, .otf ou .zip).";
        }
        String safe = name.replaceAll("[^A-Za-z0-9._ -]", "_");
        File dest = new File(fontDir(), safe);
        File tmp = new File(fontDir(), safe + ".tmp");
        try {
            InputStream in = activity.getContentResolver().openInputStream(uri);
            if (in == null) {
                return "Impossible de lire ce fichier.";
            }
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                byte[] buf = new byte[8192];
                long total = 0L;
                int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_FONT_BYTES) {
                        throw new IOException("Fichier trop gros");
                    }
                    out.write(buf, 0, n);
                }
                out.flush();
            } finally {
                out.close();
                in.close();
            }
            try {
                Typeface.createFromFile(tmp);
            } catch (RuntimeException e) {
                tmp.delete();
                return "Cette police est illisible.";
            }
            dest.delete();
            if (!tmp.renameTo(dest)) {
                tmp.delete();
                return "Impossible d'enregistrer la police.";
            }
            lastImported = safe;
            return null;
        } catch (IOException | RuntimeException e) {
            tmp.delete();
            return "Impossible d'ajouter cette police.";
        }
    }

    // ------------------------------------------------------------------
    // Fenêtre Texte
    // ------------------------------------------------------------------

    public void start() {
        if (drawing.importPageW() <= 0 || drawing.importPageH() <= 0) {
            return;
        }
        loadFonts();
        if (selectedFont >= fonts.size()) {
            selectedFont = 0;
        }
        textColor = drawing.getToolColor() | 0xFF000000;
        showDialog();
    }

    /** Galerie de polices : aperçu de chaque police, choix, import et suppression. */
    public void showGallery() {
        loadFonts();
        if (selectedFont >= fonts.size()) {
            selectedFont = 0;
        }
        final android.widget.ScrollView sv = new android.widget.ScrollView(activity);
        final android.widget.GridLayout grid = new android.widget.GridLayout(activity);
        grid.setColumnCount(2);
        grid.setPadding(dp(8), dp(8), dp(8), dp(8));
        sv.addView(grid);
        final int cellW = (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.80f / 2f);
        final Runnable[] build = new Runnable[1];
        build[0] = () -> {
            grid.removeAllViews();
            for (int i = 0; i < fonts.size(); i++) {
                final int idx = i;
                final FontItem fi = fonts.get(i);
                boolean on = idx == selectedFont;
                LinearLayout cell = new LinearLayout(activity);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(dp(6), dp(10), dp(6), dp(8));
                GradientDrawable g = new GradientDrawable();
                g.setCornerRadius(dp(14));
                g.setColor(on ? 0xFFFFFFFF : 0xFF000000);
                g.setStroke(dp(2), 0xFFFF0000);
                cell.setBackground(g);
                TextView sample = new TextView(activity);
                sample.setText("Abc");
                sample.setTypeface(fi.typeface);
                sample.setTextSize(28f);
                sample.setGravity(Gravity.CENTER);
                sample.setSingleLine(true);
                sample.setTextColor(on ? Color.BLACK : Color.WHITE);
                cell.addView(sample, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                TextView nm = new TextView(activity);
                nm.setText(fi.label);
                nm.setTextSize(10f);
                nm.setGravity(Gravity.CENTER);
                nm.setSingleLine(true);
                nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
                nm.setTextColor(on ? Color.BLACK : Color.WHITE);
                cell.addView(nm, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                cell.setOnClickListener(v -> {
                    selectedFont = idx;
                    build[0].run();
                });
                if (fi.file != null) {
                    cell.setOnLongClickListener(v -> {
                        new AlertDialog.Builder(activity)
                                .setTitle("Supprimer la police " + fi.label + " ?")
                                .setPositiveButton("Supprimer", (d, w) -> {
                                    fi.file.delete();
                                    loadFonts();
                                    if (selectedFont >= fonts.size()) {
                                        selectedFont = 0;
                                    }
                                    build[0].run();
                                })
                                .setNegativeButton("Annuler", null)
                                .show();
                        return true;
                    });
                }
                android.widget.GridLayout.LayoutParams lp = new android.widget.GridLayout.LayoutParams();
                lp.width = cellW - dp(8);
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                grid.addView(cell, lp);
            }
            TextView plus = new TextView(activity);
            plus.setText("+");
            plus.setTextSize(30f);
            plus.setGravity(Gravity.CENTER);
            plus.setTextColor(Color.WHITE);
            GradientDrawable pg = new GradientDrawable();
            pg.setCornerRadius(dp(14));
            pg.setColor(0xFF000000);
            pg.setStroke(dp(2), 0xFFFF0000);
            plus.setBackground(pg);
            plus.setOnClickListener(v -> pickFont());
            android.widget.GridLayout.LayoutParams pl = new android.widget.GridLayout.LayoutParams();
            pl.width = cellW - dp(8);
            pl.height = dp(70);
            pl.setMargins(dp(4), dp(4), dp(4), dp(4));
            grid.addView(plus, pl);
        };
        fontsChanged = () -> build[0].run();
        build[0].run();
        new AlertDialog.Builder(activity)
                .setTitle("Polices")
                .setView(sv)
                .setNegativeButton("Fermer", null).setNeutralButton("Télécharger", (dlgX, wX) -> openFontStore())
                .show();
    }

    public java.util.List<String> fontLabels() {
        loadFonts();
        java.util.List<String> r = new ArrayList<>();
        for (FontItem f : fonts) {
            r.add(f.label);
        }
        return r;
    }

    public java.util.List<Typeface> fontFaces() {
        java.util.List<Typeface> r = new ArrayList<>();
        for (FontItem f : fonts) {
            r.add(f.typeface);
        }
        return r;
    }

    public void openFontStore() { new FontBrowser(activity, fontDir(), () -> loadFonts(), () -> showGallery()).show(); }

    public void openFontImport() {
        pickFont();
    }

    public void setFontsChanged(Runnable r) {
        fontsChanged = r;
    }

    private TextView label(String text) {
        TextView t = new TextView(activity);
        t.setText(text);
        t.setTextSize(12f);
        t.setAlpha(0.7f);
        t.setPadding(0, dp(12), 0, dp(2));
        return t;
    }

    private void paintChip(TextView t, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(18));
        g.setColor(on ? 0xFFFFFFFF : 0xFF000000); g.setStroke(dp(2), 0xFFFF0000);
        t.setBackground(g);
        t.setTextColor(on ? Color.BLACK : Color.WHITE);
    }

    private TextView toggleChip(String label, boolean on) {
        TextView t = new TextView(activity);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        paintChip(t, on);
        return t;
    }

    private LinearLayout.LayoutParams chipLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(3), dp(2), dp(3), dp(2));
        return lp;
    }

    private void showDialog() {
        final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
        final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(8));

        final EditText input = new EditText(activity);
        input.setHint("Écris ton texte");
        input.setText(lastText);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMinLines(2);
        input.setMaxLines(4);
        input.setGravity(Gravity.TOP | Gravity.START);
        root.addView(input, new LinearLayout.LayoutParams(MATCH, WRAP));

        final TextView preview = new TextView(activity);
        preview.setGravity(Gravity.CENTER);
        preview.setPadding(dp(8), dp(10), dp(8), dp(10));
        preview.setBackgroundColor(0xFF9E9E9E);
        preview.setMaxLines(3);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(MATCH, WRAP);
        plp.topMargin = dp(8);
        root.addView(preview, plp);

        final Runnable[] updatePreview = new Runnable[1];
        updatePreview[0] = () -> {
            FontItem fi = fonts.get(selectedFont);
            int style = (bold ? Typeface.BOLD : 0) | (italic ? Typeface.ITALIC : 0);
            preview.setTypeface(Typeface.create(fi.typeface, style));
            preview.setTextColor(textColor);
            preview.setTextSize(24f);
            String t = input.getText().toString();
            preview.setText(t.trim().isEmpty() ? "Aperçu Abc 123" : t);
        };
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                updatePreview[0].run();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
            }
        });

        // --- Police ---
        root.addView(label("Police"));
        LinearLayout fontLine = new LinearLayout(activity);
        fontLine.setOrientation(LinearLayout.HORIZONTAL);
        fontLine.setGravity(Gravity.CENTER_VERTICAL);

        ImageButton add = new ImageButton(activity);
        add.setImageResource(R.drawable.ic_t_plus);
        add.setColorFilter(0xFFFF0000);
        add.setBackgroundColor(Color.TRANSPARENT);
        add.setContentDescription("Ajouter une police");
        add.setOnClickListener(v -> pickFont());
        fontLine.addView(add, new LinearLayout.LayoutParams(dp(48), dp(48)));

        final LinearLayout fontRow = new LinearLayout(activity);
        fontRow.setOrientation(LinearLayout.HORIZONTAL);
        fontRow.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView fontScroll = new HorizontalScrollView(activity);
        fontScroll.setHorizontalScrollBarEnabled(false);
        fontScroll.addView(fontRow, new ViewGroup.LayoutParams(WRAP, WRAP));
        fontLine.addView(fontScroll, new LinearLayout.LayoutParams(0, WRAP, 1f));
        root.addView(fontLine, new LinearLayout.LayoutParams(MATCH, WRAP));

        final Runnable[] rebuildFonts = new Runnable[1];
        rebuildFonts[0] = () -> {
            fontRow.removeAllViews();
            for (int i = 0; i < fonts.size(); i++) {
                final int idx = i;
                final FontItem fi = fonts.get(i);
                TextView chip = new TextView(activity);
                chip.setText(fi.label);
                chip.setTypeface(fi.typeface);
                chip.setTextSize(16f);
                chip.setPadding(dp(12), dp(8), dp(12), dp(8));
                paintChip(chip, idx == selectedFont);
                chip.setOnClickListener(v -> {
                    selectedFont = idx;
                    rebuildFonts[0].run();
                    updatePreview[0].run();
                });
                if (fi.file != null) {
                    chip.setOnLongClickListener(v -> {
                        new AlertDialog.Builder(activity)
                                .setTitle("Supprimer la police " + fi.label + " ?")
                                .setPositiveButton("Supprimer", (d, w) -> {
                                    fi.file.delete();
                                    loadFonts();
                                    if (selectedFont >= fonts.size()) {
                                        selectedFont = 0;
                                    }
                                    rebuildFonts[0].run();
                                    updatePreview[0].run();
                                })
                                .setNegativeButton("Annuler", null)
                                .show();
                        return true;
                    });
                }
                fontRow.addView(chip, chipLp());
            }
        };
        fontsChanged = () -> {
            rebuildFonts[0].run();
            updatePreview[0].run();
        };

        // --- Style ---
        root.addView(label("Style"));
        LinearLayout styleRow = new LinearLayout(activity);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView bBold = toggleChip("Gras", bold);
        final TextView bItalic = toggleChip("Italique", italic);
        final TextView bOutline = toggleChip("Contour", outline);
        bBold.setOnClickListener(v -> {
            bold = !bold;
            paintChip(bBold, bold);
            updatePreview[0].run();
        });
        bItalic.setOnClickListener(v -> {
            italic = !italic;
            paintChip(bItalic, italic);
            updatePreview[0].run();
        });
        bOutline.setOnClickListener(v -> {
            outline = !outline;
            paintChip(bOutline, outline);
        });
        styleRow.addView(bBold, chipLp());
        styleRow.addView(bItalic, chipLp());
        styleRow.addView(bOutline, chipLp());
        root.addView(styleRow);

        // --- Taille ---
        root.addView(label("Taille"));
        LinearLayout sizeRow = new LinearLayout(activity);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        SeekBar sizeBar = new SeekBar(activity);
        sizeBar.setMax(40);
        sizeBar.setProgress(sizePct);
        final TextView sizeVal = new TextView(activity);
        sizeVal.setText(sizePct + " %");
        sizeVal.setGravity(Gravity.END);
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int p, boolean fromUser) {
                sizePct = Math.max(1, p);
                sizeVal.setText(sizePct + " %");
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        sizeRow.addView(sizeBar, new LinearLayout.LayoutParams(0, WRAP, 1f));
        sizeRow.addView(sizeVal, new LinearLayout.LayoutParams(dp(52), WRAP));
        root.addView(sizeRow, new LinearLayout.LayoutParams(MATCH, WRAP));

        // --- Couleur ---
        root.addView(label("Couleur"));
        final LinearLayout colorBox = new LinearLayout(activity);
        colorBox.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView colorScroll = new HorizontalScrollView(activity);
        colorScroll.setHorizontalScrollBarEnabled(false);
        colorScroll.addView(colorBox, new ViewGroup.LayoutParams(WRAP, WRAP));
        root.addView(colorScroll, new LinearLayout.LayoutParams(MATCH, WRAP));

        final Runnable[] rebuildColors = new Runnable[1];
        rebuildColors[0] = () -> {
            colorBox.removeAllViews();
            int[] list = new int[PALETTE.length + 1];
            list[0] = drawing.getToolColor() | 0xFF000000;
            System.arraycopy(PALETTE, 0, list, 1, PALETTE.length);
            for (final int col : list) {
                View sw = new View(activity);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(col);
                boolean on = col == textColor;
                g.setStroke(dp(on ? 3 : 1), 0xFFFF0000);
                sw.setBackground(g);
                sw.setOnClickListener(v -> {
                    textColor = col;
                    rebuildColors[0].run();
                    updatePreview[0].run();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                colorBox.addView(sw, lp);
            }
        };

        rebuildFonts[0].run();
        rebuildColors[0].run();
        updatePreview[0].run();

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(root, new ViewGroup.LayoutParams(MATCH, WRAP));

        final AlertDialog dlg = new AlertDialog.Builder(activity)
                .setTitle("Texte")
                .setView(scroll)
                .setPositiveButton("Ajouter", null)
                .setNegativeButton("Annuler", null)
                .create();
        dlg.setOnDismissListener(d -> fontsChanged = null);
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String t = input.getText().toString();
            if (t.trim().isEmpty()) {
                toast("Écris un texte d'abord.");
                return;
            }
            lastText = t;
            Bitmap bmp = render(t);
            if (bmp == null) {
                toast("Texte trop grand ou mémoire insuffisante.");
                return;
            }
            dlg.dismiss();
            importer.startWithBitmap(bmp, "Texte ");
        });
    }

    // ------------------------------------------------------------------
    // Dessin du texte dans une image transparente
    // ------------------------------------------------------------------

    private Bitmap render(String text) {
        FontItem fi = fonts.get(selectedFont);
        int style = (bold ? Typeface.BOLD : 0) | (italic ? Typeface.ITALIC : 0);
        float px = Math.max(12f, drawing.importPageW() * Math.max(1, sizePct) / 100f);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        fill.setTypeface(Typeface.create(fi.typeface, style));
        fill.setTextSize(px);
        fill.setColor(textColor);

        float strokeW = px / 6f;
        Paint edge = new Paint(fill);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(strokeW);
        edge.setStrokeJoin(Paint.Join.ROUND);
        double lum = 0.299 * Color.red(textColor)
                + 0.587 * Color.green(textColor)
                + 0.114 * Color.blue(textColor);
        edge.setColor(lum > 140.0 ? Color.BLACK : Color.WHITE);

        String[] lines = text.split("\n", -1);
        Paint.FontMetrics fm = fill.getFontMetrics();
        float lineH = fm.descent - fm.ascent;
        float pad = px * 0.15f + (outline ? strokeW / 2f : 0f);
        float maxW = 0f;
        for (String l : lines) {
            maxW = Math.max(maxW, fill.measureText(l));
        }
        int w = (int) Math.ceil(maxW + pad * 2f);
        int h = (int) Math.ceil(lineH * lines.length + pad * 2f);
        if (w < 2 || h < 2 || w > MAX_DIM || h > MAX_DIM) {
            return null;
        }
        try {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            float y = pad - fm.ascent;
            for (String l : lines) {
                if (outline) {
                    c.drawText(l, pad, y, edge);
                }
                c.drawText(l, pad, y, fill);
                y += lineH;
            }
            return bmp;
        } catch (OutOfMemoryError e) {
            return null;
        }
    }
}
