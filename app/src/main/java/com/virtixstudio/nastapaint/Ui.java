package com.virtixstudio.nastapaint;

import android.content.Context;

public final class Ui {
    public static final int BG = 0xFF121316, SURFACE = 0xFF1C1E23, SURFACE2 = 0xFF25282E;
    public static final int BORDER = 0xFF34383F, TEXT = 0xFFE8EAED, DIM = 0xFF9BA1AA;
    public static final int ACCENT = 0xFF4C8DF6, ACCENT_DARK = 0xFF3A74D6, DANGER = 0xFFE05050;
    public static final int R_CARD = 12, R_SHEET = 24, TOUCH = 48, GRID = 8;

    private Ui() {}

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
