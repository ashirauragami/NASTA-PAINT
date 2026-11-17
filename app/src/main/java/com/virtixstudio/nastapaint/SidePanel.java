package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Panneau d'outils qui glisse depuis le bord gauche. */
public class SidePanel {

    public interface Action {
        void run();
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private final Activity activity;
    private final float density;
    private final int panelWidth;
    private final FrameLayout overlay;
    private final View scrim;
    private final LinearLayout panel;
    private boolean open = false;

    public SidePanel(Activity activity) {
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
        int screenW = activity.getResources().getDisplayMetrics().widthPixels;
        this.panelWidth = (int) (screenW * 0.78f);

        overlay = new FrameLayout(activity);
        overlay.setVisibility(View.GONE);
        overlay.setClickable(true);

        scrim = new View(activity);
        scrim.setBackgroundColor(0x99000000);
        scrim.setAlpha(0f);
        overlay.addView(scrim, new FrameLayout.LayoutParams(MATCH, MATCH));

        panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xFF1F1C17);
        panel.setPadding(dp(16), dp(48), dp(16), dp(16));
        panel.setTranslationX(-panelWidth);
        overlay.addView(panel, new FrameLayout.LayoutParams(panelWidth, MATCH, Gravity.START));

        TextView title = new TextView(activity);
        title.setText("OUTILS");
        title.setTextColor(0xFF9C927F);
        title.setTextSize(12f);
        title.setTypeface(android.graphics.Typeface.MONOSPACE);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMargins(0, 0, 0, dp(14));
        panel.addView(title, tp);

        scrim.setOnClickListener(v -> close());
        panel.setOnTouchListener(new View.OnTouchListener() {
            private float downX;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    downX = e.getRawX();
                } else if (a == MotionEvent.ACTION_MOVE && downX - e.getRawX() > dp(60)) {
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

    public void addItem(String label, final Action action) {
        TextView t = new TextView(activity);
        t.setText(label);
        t.setTextColor(0xFFECE4D2);
        t.setTextSize(16f);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(16), 0, dp(16), 0);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(0xFF2A2620);
        g.setStroke(dp(2), 0xFF6B6254);
        g.setCornerRadius(dp(2));
        t.setBackground(g);
        t.setOnClickListener(v -> {
            close();
            action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, dp(56));
        lp.setMargins(0, 0, 0, dp(10));
        panel.addView(t, lp);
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

    public boolean closeIfOpen() {
        if (open) {
            close();
            return true;
        }
        return false;
    }
}
