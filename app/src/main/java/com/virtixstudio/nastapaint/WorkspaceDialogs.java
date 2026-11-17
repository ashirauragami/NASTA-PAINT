package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class WorkspaceDialogs {

    private static final int ON = 0xFF2196F3;
    private static final int OFF = 0xFF9E9E9E;

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density);
    }

    private static ImageButton icon(Activity a, int res, View.OnClickListener l) {
        ImageButton b = new ImageButton(a);
        b.setImageResource(res);
        b.setColorFilter(OFF);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        return b;
    }

    private static Button textBtn(Activity a, String t, View.OnClickListener l) {
        Button b = new Button(a);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 44), 1f));
        return b;
    }

    public static void showBrushes(Activity a, final DrawingView view) {
        BrushPicker.show(a, view);
    }

    private static void confirm(Activity a, String title, String ok, Runnable action) {
        new AlertDialog.Builder(a)
                .setTitle(title)
                .setPositiveButton(ok, (d, w) -> action.run())
                .setNegativeButton("Annuler", null)
                .show();
    }

    private static View buildRow(final Activity a, final DrawingView view,
                                 final DrawingLayer l, final int index,
                                 boolean selected, final Runnable refresh) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(a, 6), dp(a, 4), dp(a, 6), dp(a, 4));
        if (selected) {
            row.setBackgroundColor(0x332196F3);
        }

        ImageView thumb = new ImageView(a);
        thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        GradientDrawable border = new GradientDrawable();
        border.setColor(0xFFE0E0E0);
        border.setStroke(dp(a, 1), selected ? ON : OFF);
        thumb.setBackground(border);
        thumb.setPadding(dp(a, 1), dp(a, 1), dp(a, 1), dp(a, 1));
        if (l.isValid()) {
            int bw = l.bitmap.getWidth();
            int bh = l.bitmap.getHeight();
            float s = 96f / Math.max(bw, bh);
            int tw = Math.max(1, Math.round(bw * s));
            int th = Math.max(1, Math.round(bh * s));
            try {
                thumb.setImageBitmap(Bitmap.createScaledBitmap(l.bitmap, tw, th, true));
            } catch (OutOfMemoryError ignored) {
            }
        }
        row.addView(thumb, new LinearLayout.LayoutParams(dp(a, 52), dp(a, 52)));

        LinearLayout texts = new LinearLayout(a);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(a, 10), 0, dp(a, 6), 0);
        TextView name = new TextView(a);
        name.setText(String.valueOf(l.name));
        name.setTextSize(15);
        name.setSingleLine(true);
        TextView sub = new TextView(a);
        StringBuilder sb = new StringBuilder(l.blendName());
        sb.append(" · ").append(Math.round(l.opacity * 100f / 255f)).append(" %");
        if (l.alphaLocked) {
            sb.append(" · Alpha verrouillé");
        }
        sub.setText(sb.toString());
        sub.setTextSize(11);
        sub.setAlpha(0.6f);
        texts.addView(name);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton eye = new ImageButton(a);
        eye.setImageResource(R.drawable.ic_eye);
        eye.setColorFilter(l.visible ? ON : OFF);
        eye.setAlpha(l.visible ? 1f : 0.5f);
        eye.setBackgroundColor(Color.TRANSPARENT);
        eye.setOnClickListener(v -> {
            view.setLayerVisibility(index, !l.visible);
            refresh.run();
        });
        row.addView(eye, new LinearLayout.LayoutParams(dp(a, 40), dp(a, 40)));

        ImageButton lock = new ImageButton(a);
        lock.setImageResource(R.drawable.ic_lock);
        lock.setColorFilter(l.locked ? ON : OFF);
        lock.setAlpha(l.locked ? 1f : 0.5f);
        lock.setBackgroundColor(Color.TRANSPARENT);
        lock.setOnClickListener(v -> {
            view.setLayerLocked(index, !l.locked);
            refresh.run();
        });
        row.addView(lock, new LinearLayout.LayoutParams(dp(a, 40), dp(a, 40)));

        row.setOnClickListener(v -> {
            view.selectLayer(index);
            refresh.run();
        });
        row.setOnLongClickListener(v -> {
            final EditText input = new EditText(a);
            input.setText(String.valueOf(l.name));
            new AlertDialog.Builder(a)
                    .setTitle("Renommer le calque")
                    .setView(input)
                    .setPositiveButton("OK", (d, w) -> {
                        view.renameLayer(index, input.getText().toString());
                        refresh.run();
                    })
                    .setNegativeButton("Annuler", null)
                    .show();
            return true;
        });
        return row;
    }

    public static void showLayers(final Activity a, final DrawingView view) {
        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 12), dp(a, 8), dp(a, 12), 0);

        final TextView count = new TextView(a);
        count.setTextSize(12);
        count.setAlpha(0.6f);
        root.addView(count);

        final ScrollView scroll = new ScrollView(a);
        final LinearLayout listBox = new LinearLayout(a);
        listBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listBox, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 190)));

        final TextView opLabel = new TextView(a);
        opLabel.setPadding(0, dp(a, 8), 0, 0);
        root.addView(opLabel);
        final SeekBar opacity = new SeekBar(a);
        opacity.setMax(100);
        root.addView(opacity);

        final Button blendBtn = new Button(a);
        blendBtn.setAllCaps(false);
        root.addView(blendBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 44)));

        final boolean[] busy = {false};
        final AlertDialog[] dialogRef = {null};
        final Runnable[] refreshRef = new Runnable[1];
        final Runnable refresh = () -> refreshRef[0].run();

        refreshRef[0] = new Runnable() {
            @Override public void run() {
                busy[0] = true;
                List<DrawingLayer> layers = view.getLayers();
                int sel = view.getSelectedLayerIndex();
                listBox.removeAllViews();
                count.setText(layers.size() + " calque(s)");
                for (int i = layers.size() - 1; i >= 0; i--) {
                    listBox.addView(buildRow(a, view, layers.get(i), i, i == sel, refresh));
                }
                DrawingLayer cur = view.getSelectedLayer();
                if (cur != null) {
                    int pct = Math.round(cur.opacity * 100f / 255f);
                    opacity.setProgress(pct);
                    opLabel.setText("Opacité : " + pct + " %");
                    blendBtn.setText("Mode de fusion : " + cur.blendName());
                }
                busy[0] = false;
            }
        };

        opacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (busy[0] || !fromUser) return;
                opLabel.setText("Opacité : " + p + " %");
                view.setLayerOpacity(view.getSelectedLayerIndex(), Math.round(p * 255f / 100f));
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { refresh.run(); }
        });

        blendBtn.setOnClickListener(v -> new AlertDialog.Builder(a)
                .setTitle("Mode de fusion")
                .setItems(DrawingLayer.BLEND_NAMES, (d, which) -> {
                    view.setLayerBlendMode(view.getSelectedLayerIndex(), which);
                    refresh.run();
                })
                .show());

        LinearLayout row1 = new LinearLayout(a);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(icon(a, R.drawable.ic_add, v -> {
            view.addLayer("Calque " + (view.getLayers().size() + 1));
            refresh.run();
        }));
        row1.addView(icon(a, R.drawable.ic_copy, v -> {
            view.duplicateLayer(view.getSelectedLayerIndex());
            refresh.run();
        }));
        row1.addView(icon(a, R.drawable.ic_up, v -> {
            int i = view.getSelectedLayerIndex();
            view.moveLayer(i, i + 1);
            refresh.run();
        }));
        row1.addView(icon(a, R.drawable.ic_down, v -> {
            int i = view.getSelectedLayerIndex();
            view.moveLayer(i, i - 1);
            refresh.run();
        }));
        if (a instanceof WorkspaceActivity) {
            row1.addView(icon(a, R.drawable.ic_image, v -> {
                if (dialogRef[0] != null) {
                    dialogRef[0].dismiss();
                }
                ((WorkspaceActivity) a).startImageImport();
            }));
        }
        row1.addView(icon(a, R.drawable.ic_delete, v -> confirm(a,
                "Supprimer ce calque ?", "Supprimer", () -> {
                    if (!view.deleteLayer(view.getSelectedLayerIndex())) {
                        Toast.makeText(a, "Il faut garder au moins un calque.",
                                Toast.LENGTH_SHORT).show();
                    }
                    refresh.run();
                })));
        root.addView(row1);

        LinearLayout row2 = new LinearLayout(a);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(textBtn(a, "Fusionner ↓", v -> confirm(a,
                "Fusionner avec le calque du dessous ?", "Fusionner", () -> {
                    if (!view.mergeLayerDown(view.getSelectedLayerIndex())) {
                        Toast.makeText(a, "Fusion impossible (pas de calque dessous ou calque verrouillé).",
                                Toast.LENGTH_LONG).show();
                    }
                    refresh.run();
                })));
        row2.addView(textBtn(a, "Effacer", v -> confirm(a,
                "Effacer le contenu du calque ?", "Effacer", () -> {
                    if (!view.clearLayer(view.getSelectedLayerIndex())) {
                        Toast.makeText(a, "Calque verrouillé.", Toast.LENGTH_SHORT).show();
                    }
                    refresh.run();
                })));
        row2.addView(textBtn(a, "Alpha", v -> {
            DrawingLayer l = view.getSelectedLayer();
            if (l != null) {
                view.setLayerAlphaLocked(view.getSelectedLayerIndex(), !l.alphaLocked);
            }
            refresh.run();
        }));
        root.addView(row2);

        refresh.run();
        dialogRef[0] = new AlertDialog.Builder(a)
                .setTitle("Calques")
                .setView(root)
                .setPositiveButton("OK", null)
                .show();
    }
}
