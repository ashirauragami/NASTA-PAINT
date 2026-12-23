package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Choix du style du dessin auto : cartes avec aperçu vectoriel et force réglable. */
final class AutoStylePicker {

    interface Listener {
        void onStyle(TraceAlgorithm.Mode mode, int force);

        void onClassic();
    }

    private AutoStylePicker() {
    }

    private static void paint(LinearLayout[] cards, int sel, float d) {
        for (int i = 0; i < cards.length; i++) {
            boolean on = i == sel;
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(14 * d);
            g.setColor(on ? 0xFF25282E : 0xFF1C1E23);
            g.setStroke(Math.round((on ? 2 : 1) * d), on ? 0xFF4C8DF6 : 0xFF34383F);
            cards[i].setBackground(g);
        }
    }

    static void show(final Activity a, final Listener l) {
        final float d = a.getResources().getDisplayMetrics().density;
        final TraceAlgorithm.Mode[] modes = {
            TraceAlgorithm.Mode.MANGA, TraceAlgorithm.Mode.SKETCH, TraceAlgorithm.Mode.FINISHED, TraceAlgorithm.Mode.ILLUSTRATION};
        final String[] names = {"Manga", "Croquis", "Dessin fini", "Illustration"};
        final String[] infos = {
            "Noir et blanc, ombres hachurées",
            "Traits légers, hachures fines",
            "Couleurs, ombres et contours",
            "Photo en style manga ou fan art, couleurs réinterprétées"};
        final int[] icons = {
            R.drawable.ic_style_manga, R.drawable.ic_style_sketch, R.drawable.ic_style_finished, R.drawable.ic_style_finished};
        final int[] sel = {0};
        final LinearLayout[] cards = new LinearLayout[4];

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Math.round(16 * d), Math.round(8 * d), Math.round(16 * d), 0);

        final TextView info = new TextView(a);
        info.setTextColor(0xFF9BA1AA);
        info.setTextSize(13);
        info.setText(infos[0]);

        LinearLayout row = new LinearLayout(a);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            LinearLayout card = new LinearLayout(a);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setPadding(Math.round(6 * d), Math.round(8 * d), Math.round(6 * d), Math.round(8 * d));
            ImageView iv = new ImageView(a);
            iv.setImageResource(icons[i]);
            card.addView(iv, new LinearLayout.LayoutParams(Math.round(80 * d), Math.round(80 * d)));
            TextView t = new TextView(a);
            t.setText(names[i]);
            t.setTextColor(0xFFFFFFFF);
            t.setTextSize(13);
            t.setGravity(Gravity.CENTER);
            card.addView(t);
            card.setOnClickListener(v -> {
                sel[0] = k;
                paint(cards, k, d);
                info.setText(infos[k]);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(Math.round(3 * d), 0, Math.round(3 * d), 0);
            row.addView(card, lp);
            cards[i] = card;
        }
        paint(cards, 0, d);
        root.addView(row, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-2, -2);
        ip.topMargin = Math.round(10 * d);
        root.addView(info, ip);

        final TextView forceLabel = new TextView(a);
        forceLabel.setTextColor(0xFFFFFFFF);
        forceLabel.setTextSize(14);
        forceLabel.setText("Force : 5");
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-2, -2);
        fp.topMargin = Math.round(14 * d);
        root.addView(forceLabel, fp);
        final SeekBar seek = new SeekBar(a);
        seek.setMax(9);
        seek.setProgress(4);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean u) {
                forceLabel.setText("Force : " + (p + 1));
            }

            public void onStartTrackingTouch(SeekBar b) {
            }

            public void onStopTrackingTouch(SeekBar b) {
            }
        });
        root.addView(seek, new LinearLayout.LayoutParams(-1, -2));

        new AlertDialog.Builder(a)
                .setTitle("Style du dessin auto")
                .setView(root)
                .setPositiveButton("Lancer", (dlg, w) -> { final TraceAlgorithm.Mode mm = modes[sel[0]]; final int ff = seek.getProgress() + 1; if (mm == TraceAlgorithm.Mode.FINISHED) { StyleFx.pick(a, () -> l.onStyle(mm, ff)); } else { l.onStyle(mm, ff); } })
                .setNeutralButton("Modes classiques", (dlg, w) -> l.onClassic())
                .setNegativeButton("Annuler", null)
                .show();
    }
}
