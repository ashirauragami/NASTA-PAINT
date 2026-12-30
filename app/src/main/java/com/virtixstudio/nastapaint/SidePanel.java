package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Panneau d'outils (icônes) qui glisse depuis le bord gauche. */
public class SidePanel {

    public interface Action {
        void run();
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Activity activity;
    private final float density;
    private final int panelWidth;
    private final FrameLayout overlay;
    private final View scrim;
    private final LinearLayout panel;
    private final android.widget.GridLayout grid;
    private boolean open = false;

    public SidePanel(Activity activity) {
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
        int screenW = activity.getResources().getDisplayMetrics().widthPixels;
        int screenH = activity.getResources().getDisplayMetrics().heightPixels;
        this.panelWidth = Math.min((int) (screenW * 0.6f), (int) (196 * density + 0.5f));

        overlay = new FrameLayout(activity);
        overlay.setVisibility(View.GONE);
        overlay.setClickable(true);

        scrim = new View(activity);
        scrim.setBackgroundColor(0x99000000);
        scrim.setAlpha(0f);
        overlay.addView(scrim, new FrameLayout.LayoutParams(MATCH, MATCH));

        panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setShape(GradientDrawable.RECTANGLE);
        panelBg.setColor(0xFF000000);
        panelBg.setStroke(dp(2), 0xFFF5F5F5);
        panel.setBackground(panelBg);
        panel.setPadding(dp(8), dp(16), dp(8), dp(6));
        panel.setTranslationX(-panelWidth);
        grid = new android.widget.GridLayout(activity);
        grid.setColumnCount(3);
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        scroll.addView(grid);
        panel.addView(scroll, new LinearLayout.LayoutParams(WRAP, 0, 1f)); scroll.setVerticalScrollBarEnabled(true); scroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS); scroll.setOnTouchListener((sv, ev) -> { sv.getParent().requestDisallowInterceptTouchEvent(true); return false; });
        overlay.addView(panel, new FrameLayout.LayoutParams(
                panelWidth, (int) (screenH * 0.62f), Gravity.START | Gravity.CENTER_VERTICAL));

        scrim.setOnClickListener(v -> close());
        panel.setOnTouchListener(new View.OnTouchListener() {
            private float downX;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    downX = e.getRawX();
                } else if (a == MotionEvent.ACTION_MOVE && downX - e.getRawX() > dp(40)) {
                    close();
                }
                return true;
            }
        });

        ViewGroup content = (ViewGroup) activity.findViewById(android.R.id.content);
        content.addView(overlay, new ViewGroup.LayoutParams(MATCH, MATCH));
    }

    private int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    private static String court(String d) {
        switch (d) {
            case "Crayon physique": return "Crayon";
            case "Dessin automatique": return "Auto";
            case "Trames et effets": return "Trames";
            case "Enregistrer sur le téléphone": return "Enregistrer";
            case "Exporter l'animation": return "Exporter";
            case "Quitter l'atelier": return "Quitter";
            default: return d;
        }
    }

    public void addHeader(String title) {
        android.widget.TextView h = new android.widget.TextView(activity);
        h.setText(title.toUpperCase());
        h.setTextColor(0xFFFFFFFF);
        h.setTextSize(10f);
        h.setPadding(dp(6), dp(10), 0, dp(2));
        grid.addView(h, new android.widget.GridLayout.LayoutParams(android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1), android.widget.GridLayout.spec(0, 3)));
    }

    public void addItem(int iconRes, String description, final Action action) {
        LinearLayout cell = new LinearLayout(activity);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(0, dp(6), 0, dp(4));
        ImageView b = new ImageView(activity);
        b.setImageResource(iconRes);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setContentDescription(description);
        cell.addView(b, new LinearLayout.LayoutParams(dp(26), dp(26)));
        android.widget.TextView t = new android.widget.TextView(activity);
        t.setText(court(description));
        t.setTextColor(0xFFB8BCC2);
        t.setTextSize(9f);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(58), android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(3);
        cell.addView(t, tp);
        cell.setOnClickListener(v -> {
            close();
            action.run();
        });
        android.widget.GridLayout.LayoutParams lp = new android.widget.GridLayout.LayoutParams();
        lp.width = dp(58);
        lp.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.setMargins(dp(1), dp(1), dp(1), dp(1));
        grid.addView(cell, lp);
    }

    public void open() {
        if (open) {
            return;
        }
        open = true;
        overlay.setVisibility(View.VISIBLE);
        overlay.bringToFront();
        scrim.animate().alpha(1f).setDuration(180).start();
        panel.animate().translationX(0f).setDuration(220).start();
    }

    public void close() {
        if (!open) {
            return;
        }
        open = false;
        scrim.animate().alpha(0f).setDuration(160).start();
        panel.animate().translationX(-panelWidth).setDuration(200)
                .withEndAction(() -> {
                    if (!open) {
                        overlay.setVisibility(View.GONE);
                    }
                }).start();
    }

    public boolean isOpen() {
        return open;
    }

    public boolean closeIfOpen() {
        if (open) {
            close();
            return true;
        }
        return false;
    }
}
