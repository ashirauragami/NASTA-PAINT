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

    private static final int ON = 0xFF3B82F6;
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
            row.setBackgroundColor(0x33FFFFFF);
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

    private static TextView lyTool(Activity a, String txt, View.OnClickListener l) {
        TextView t = new TextView(a);
        t.setText(txt);
        t.setTextSize(20f);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(android.view.Gravity.CENTER);
        t.setOnClickListener(l);
        return t;
    }

    public static void showLayers(final Activity a, final DrawingView view) {
        final float d = a.getResources().getDisplayMetrics().density;
        final int MP = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
        final int WC = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
        final android.app.AlertDialog[] dlg = new android.app.AlertDialog[1];
        final Runnable[] refresh = new Runnable[1];

        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        int pd = Math.round(10 * d);
        root.setPadding(pd, pd, pd, pd);
        android.graphics.drawable.GradientDrawable rb = new android.graphics.drawable.GradientDrawable();
        rb.setColor(0xFF55555A);
        rb.setCornerRadius(16 * d);
        root.setBackground(rb);

        TextView head = new TextView(a);
        head.setText("Calque");
        head.setTextColor(0xFFFFFFFF);
        head.setTextSize(16f);
        head.setTypeface(null, android.graphics.Typeface.BOLD);
        head.setPadding(0, 0, 0, Math.round(6 * d));
        root.addView(head);

        final LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.setBackgroundColor(0xFFDADADA);
        sv.addView(list);

        final TextView blendBtn = new TextView(a);
        final TextView lockBtn = new TextView(a);
        final TextView pct = new TextView(a);
        final android.widget.SeekBar seek = new android.widget.SeekBar(a);
        seek.setMax(100);

        int tw = Math.round(46 * d);
        LinearLayout tools = new LinearLayout(a);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setBackgroundColor(0xFF000000);
        tools.addView(lyTool(a, "＋", x -> {
            view.addLayer("Calque " + (view.getLayers().size() + 1));
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "⧉", x -> {
            view.duplicateLayer(view.getSelectedLayerIndex());
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "⤓", x -> {
            view.mergeLayerDown(view.getSelectedLayerIndex());
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "▲", x -> {
            int i = view.getSelectedLayerIndex();
            if (i >= 0 && i < view.getLayers().size() - 1) { view.moveLayer(i, i + 1); }
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "▼", x -> {
            int i = view.getSelectedLayerIndex();
            if (i > 0) { view.moveLayer(i, i - 1); }
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        if (a instanceof WorkspaceActivity) {
            tools.addView(lyTool(a, "Img", x -> {
                if (dlg[0] != null) { dlg[0].dismiss(); }
                ((WorkspaceActivity) a).startImageImport();
            }), new LinearLayout.LayoutParams(tw, tw));
        }
        tools.addView(lyTool(a, "⌫", x -> confirm(a, "Effacer le contenu du calque ?", "Effacer", () -> {
            view.clearLayer(view.getSelectedLayerIndex());
            refresh[0].run();
        })), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "⇆", x -> {
            view.flipLayer(view.getSelectedLayerIndex(), true);
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "⇅", x -> {
            view.flipLayer(view.getSelectedLayerIndex(), false);
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "Verr.", x -> {
            DrawingLayer sl = view.getSelectedLayer();
            if (sl == null) { return; }
            view.setLayerLocked(view.getSelectedLayerIndex(), !sl.locked);
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "Esq.", x -> {
            view.toggleSketch();
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "Nom", x -> {
            final int idx = view.getSelectedLayerIndex();
            DrawingLayer sl = view.getSelectedLayer();
            if (sl == null) { return; }
            final android.widget.EditText et = new android.widget.EditText(a);
            et.setText(sl.name);
            new android.app.AlertDialog.Builder(a).setTitle("Renommer").setView(et)
                    .setPositiveButton("OK", (p, q) -> {
                        view.renameLayer(idx, et.getText().toString());
                        refresh[0].run();
                    }).setNegativeButton("Annuler", null).show();
        }), new LinearLayout.LayoutParams(tw, tw));
        tools.addView(lyTool(a, "Suppr.", x -> confirm(a, "Supprimer ce calque ?", "Supprimer", () -> {
            view.deleteLayer(view.getSelectedLayerIndex());
            refresh[0].run();
        })), new LinearLayout.LayoutParams(tw, tw));

        LinearLayout mid = new LinearLayout(a);
        mid.setOrientation(LinearLayout.HORIZONTAL);
        mid.addView(sv, new LinearLayout.LayoutParams(0, MP, 1f));
        android.widget.ScrollView tsv = new android.widget.ScrollView(a);
        tsv.setBackgroundColor(0xFF000000);
        tsv.addView(tools);
        mid.addView(tsv, new LinearLayout.LayoutParams(tw, MP));
        root.addView(mid, new LinearLayout.LayoutParams(MP, 0, 1f));

        LinearLayout opts = new LinearLayout(a);
        opts.setOrientation(LinearLayout.HORIZONTAL);
        opts.setGravity(android.view.Gravity.CENTER_VERTICAL);
        opts.setBackgroundColor(0xFF000000);
        opts.setPadding(Math.round(8 * d), Math.round(4 * d), Math.round(8 * d), Math.round(4 * d));
        lockBtn.setText("α");
        lockBtn.setTextSize(18f);
        lockBtn.setTextColor(0xFFFFFFFF);
        lockBtn.setPadding(Math.round(14 * d), Math.round(8 * d), Math.round(14 * d), Math.round(8 * d));
        lockBtn.setOnClickListener(x -> {
            DrawingLayer sl = view.getSelectedLayer();
            if (sl == null) { return; }
            view.setLayerAlphaLocked(view.getSelectedLayerIndex(), !sl.alphaLocked);
            refresh[0].run();
        });
        opts.addView(lockBtn);
        blendBtn.setTextSize(15f);
        blendBtn.setTextColor(0xFF000000);
        blendBtn.setBackgroundColor(0xFFFFFFFF);
        blendBtn.setPadding(Math.round(12 * d), Math.round(8 * d), Math.round(12 * d), Math.round(8 * d));
        blendBtn.setOnClickListener(x -> new android.app.AlertDialog.Builder(a).setTitle("Mode de fusion")
                .setItems(DrawingLayer.BLEND_NAMES, (p, which) -> {
                    view.setLayerBlendMode(view.getSelectedLayerIndex(), which);
                    refresh[0].run();
                }).show());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, WC, 1f);
        blp.setMargins(Math.round(8 * d), 0, 0, 0);
        opts.addView(blendBtn, blp);
        LinearLayout fond = new LinearLayout(a);
        fond.setOrientation(LinearLayout.HORIZONTAL);
        fond.setGravity(android.view.Gravity.CENTER_VERTICAL);
        fond.setBackgroundColor(0xFFDADADA);
        fond.setPadding(Math.round(8 * d), Math.round(4 * d), Math.round(8 * d), Math.round(4 * d));
        TextView ft = new TextView(a);
        ft.setText("Fond");
        ft.setTextColor(0xFF111111);
        fond.addView(ft, new LinearLayout.LayoutParams(0, WC, 1f));
        final int[] cols = {0xFFFFFFFF, 0xFFBBBBBB, 0xFF404040};
        final View[] sw = new View[3];
        final Runnable[] paintSw = new Runnable[1];
        for (int mm = 0; mm < 3; mm++) {
            final int m2 = mm;
            View sv2 = new View(a);
            sw[mm] = sv2;
            sv2.setOnClickListener(x -> {
                view.setPaperMode(m2);
                paintSw[0].run();
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Math.round(34 * d), Math.round(34 * d));
            slp.setMargins(Math.round(4 * d), 0, 0, 0);
            fond.addView(sv2, slp);
        }
        paintSw[0] = () -> {
            for (int k2 = 0; k2 < 3; k2++) {
                boolean on = view.getPaperMode() == k2;
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                g.setColor(cols[k2]);
                g.setStroke(Math.round((on ? 3 : 1) * d), on ? 0xFF3A7BD5 : 0xFF777777);
                sw[k2].setBackground(g);
            }
        };
        paintSw[0].run();
        root.addView(fond, new LinearLayout.LayoutParams(MP, WC));
        root.addView(opts, new LinearLayout.LayoutParams(MP, WC));

        LinearLayout op = new LinearLayout(a);
        op.setOrientation(LinearLayout.HORIZONTAL);
        op.setGravity(android.view.Gravity.CENTER_VERTICAL);
        op.setPadding(0, Math.round(6 * d), 0, 0);
        pct.setTextColor(0xFFFFFFFF);
        pct.setTextSize(13f);
        pct.setMinWidth(Math.round(48 * d));
        op.addView(pct);
        op.addView(lyTool(a, "−", x -> {
            seek.setProgress(Math.max(0, seek.getProgress() - 5));
            view.setLayerOpacity(view.getSelectedLayerIndex(), seek.getProgress() * 255 / 100);
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        op.addView(seek, new LinearLayout.LayoutParams(0, WC, 1f));
        op.addView(lyTool(a, "+", x -> {
            seek.setProgress(Math.min(100, seek.getProgress() + 5));
            view.setLayerOpacity(view.getSelectedLayerIndex(), seek.getProgress() * 255 / 100);
            refresh[0].run();
        }), new LinearLayout.LayoutParams(tw, tw));
        root.addView(op, new LinearLayout.LayoutParams(MP, WC));
        seek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar b, int p, boolean user) {
                if (!user) { return; }
                view.setLayerOpacity(view.getSelectedLayerIndex(), p * 255 / 100);
                pct.setText(p + "%");
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar b) { }
            @Override public void onStopTrackingTouch(android.widget.SeekBar b) { refresh[0].run(); }
        });

        refresh[0] = () -> {
            list.removeAllViews();
            final java.util.List<DrawingLayer> ls = view.getLayers();
            final int selIdx = view.getSelectedLayerIndex();
            for (int k = ls.size() - 1; k >= 0; k--) {
                final int idx = k;
                final DrawingLayer l = ls.get(k);
                LinearLayout row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(Math.round(6 * d), Math.round(6 * d), Math.round(6 * d), Math.round(6 * d));
                row.setBackgroundColor(k == selIdx ? 0xFFC9D8F0 : 0xFFEDEDED);
                android.widget.ImageView th = new android.widget.ImageView(a);
                th.setBackgroundColor(0xFFFFFFFF);
                th.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                th.setImageBitmap(l.bitmap);
                row.addView(th, new LinearLayout.LayoutParams(Math.round(48 * d), Math.round(48 * d)));
                TextView t = new TextView(a);
                t.setText(l.name + (l.locked ? " [verr.]" : "") + (l.sketch ? " [esq.]" : "") + "\n" + (l.opacity * 100 / 255) + "%  " + l.blendName());
                t.setTextColor(0xFF111111);
                t.setTextSize(13f);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, WC, 1f);
                tlp.setMargins(Math.round(8 * d), 0, 0, 0);
                row.addView(t, tlp);
                TextView eye = new TextView(a);
                eye.setText(l.visible ? "●" : "○");
                eye.setTextSize(20f);
                eye.setTextColor(0xFF333333);
                eye.setPadding(Math.round(10 * d), Math.round(6 * d), Math.round(10 * d), Math.round(6 * d));
                eye.setOnClickListener(x -> {
                    view.setLayerVisibility(idx, !l.visible);
                    refresh[0].run();
                });
                row.addView(eye);
                row.setOnClickListener(x -> {
                    view.selectLayer(idx);
                    refresh[0].run();
                });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MP, WC);
                rlp.setMargins(0, 0, 0, Math.round(1 * d));
                list.addView(row, rlp);
            }
            DrawingLayer sl = view.getSelectedLayer();
            if (sl != null) {
                blendBtn.setText(sl.blendName() + "  ⌃");
                lockBtn.setTextColor(sl.alphaLocked ? 0xFF4DA3FF : 0xFFFFFFFF);
                seek.setProgress(sl.opacity * 100 / 255);
                pct.setText((sl.opacity * 100 / 255) + "%");
            }
        };
        refresh[0].run();

        dlg[0] = new android.app.AlertDialog.Builder(a).setView(root).create();
        dlg[0].show();
        android.view.Window w = dlg[0].getWindow();
        if (w != null) {
            w.setGravity(android.view.Gravity.BOTTOM);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.96f),
                    (int) (a.getResources().getDisplayMetrics().heightPixels * 0.6f));
            android.view.WindowManager.LayoutParams lp = w.getAttributes();
            lp.y = Math.round(56 * d);
            w.setAttributes(lp);
        }
    }

    public static void showLayersOld(final Activity a, final DrawingView view) {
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
