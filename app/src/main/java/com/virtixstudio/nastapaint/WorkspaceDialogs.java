package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class WorkspaceDialogs {

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density);
    }

    private static ImageButton icon(Activity a, int res, View.OnClickListener l) {
        ImageButton b = new ImageButton(a);
        b.setImageResource(res);
        b.setColorFilter(0xFF9E9E9E);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(a, 48), 1f));
        return b;
    }

    public static void showBrushes(Activity a, final DrawingView view) {
        BrushPicker.show(a, view);
    }

    public static void showLayers(final Activity a, final DrawingView view) {
        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 16), dp(a, 8), dp(a, 16), 0);

        final ListView list = new ListView(a);
        final ArrayAdapter<String> adapter = new ArrayAdapter<String>(a,
                android.R.layout.simple_list_item_single_choice, new ArrayList<String>());
        list.setAdapter(adapter);
        list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 220)));

        TextView label = new TextView(a);
        label.setText("Opacité du calque");
        root.addView(label);
        final SeekBar opacity = new SeekBar(a);
        opacity.setMax(100);
        root.addView(opacity);

        final boolean[] busy = {false};
        final AlertDialog[] dialogRef = {null};
        final Runnable refresh = new Runnable() {
            @Override public void run() {
                busy[0] = true;
                List<DrawingLayer> layers = view.getLayers();
                adapter.clear();
                for (int i = layers.size() - 1; i >= 0; i--) {
                    DrawingLayer l = layers.get(i);
                    StringBuilder sb = new StringBuilder(String.valueOf(l.name));
                    if (!l.visible) sb.append("  (masqué)");
                    if (l.locked) sb.append("  (verrouillé)");
                    sb.append("  ").append(Math.round(l.opacity * 100f / 255f)).append("%");
                    adapter.add(sb.toString());
                }
                list.setItemChecked(layers.size() - 1 - view.getSelectedLayerIndex(), true);
                DrawingLayer cur = view.getSelectedLayer();
                if (cur != null) {
                    opacity.setProgress(Math.round(cur.opacity * 100f / 255f));
                }
                busy[0] = false;
            }
        };

        list.setOnItemClickListener((p, v, pos, id) -> {
            view.selectLayer(view.getLayers().size() - 1 - pos);
            refresh.run();
        });

        list.setOnItemLongClickListener((p, v, pos, id) -> {
            final int index = view.getLayers().size() - 1 - pos;
            final EditText input = new EditText(a);
            input.setText(String.valueOf(view.getLayers().get(index).name));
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

        opacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (busy[0] || !fromUser) return;
                view.setLayerOpacity(view.getSelectedLayerIndex(), Math.round(p * 255f / 100f));
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { refresh.run(); }
        });

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);

        row.addView(icon(a, R.drawable.ic_add, v -> {
            view.addLayer("Calque " + (view.getLayers().size() + 1));
            refresh.run();
        }));
        row.addView(icon(a, R.drawable.ic_copy, v -> {
            view.duplicateLayer(view.getSelectedLayerIndex());
            refresh.run();
        }));
        row.addView(icon(a, R.drawable.ic_up, v -> {
            int i = view.getSelectedLayerIndex();
            if (view.moveLayer(i, i + 1)) view.selectLayer(i + 1);
            refresh.run();
        }));
        row.addView(icon(a, R.drawable.ic_down, v -> {
            int i = view.getSelectedLayerIndex();
            if (view.moveLayer(i, i - 1)) view.selectLayer(i - 1);
            refresh.run();
        }));
        row.addView(icon(a, R.drawable.ic_eye, v -> {
            DrawingLayer l = view.getSelectedLayer();
            if (l != null) view.setLayerVisibility(view.getSelectedLayerIndex(), !l.visible);
            refresh.run();
        }));
        row.addView(icon(a, R.drawable.ic_lock, v -> {
            DrawingLayer l = view.getSelectedLayer();
            if (l != null) view.setLayerLocked(view.getSelectedLayerIndex(), !l.locked);
            refresh.run();
        }));
        row.addView(icon(a, R.drawable.ic_delete, v -> new AlertDialog.Builder(a)
                .setTitle("Supprimer ce calque ?")
                .setPositiveButton("Supprimer", (d, w) -> {
                    view.deleteLayer(view.getSelectedLayerIndex());
                    refresh.run();
                })
                .setNegativeButton("Annuler", null)
                .show()));
        root.addView(row);
        if (a instanceof WorkspaceActivity) {
            android.widget.Button importBtn = new android.widget.Button(a);
            importBtn.setText("Importer une image");
            importBtn.setAllCaps(false);
            importBtn.setOnClickListener(v -> {
                if (dialogRef[0] != null) {
                    dialogRef[0].dismiss();
                }
                ((WorkspaceActivity) a).startImageImport();
            });
            root.addView(importBtn, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48)));
        }

        refresh.run();
        dialogRef[0] = new AlertDialog.Builder(a)
                .setTitle("Calques")
                .setView(root)
                .setPositiveButton("OK", null)
                .show();
    }
}
