package com.virtixstudio.nastapaint;

import android.content.Context;

public final class Ui {
    public static final int BG = 0xFF0B0B0C, TEXT = 0xFFF5F5F5, DIM = 0x99FFFFFF;
    public static final int SURFACE = 0x0FFFFFFF, SURFACE_ON = 0x1FFFFFFF;
    public static final int BORDER = 0x1FFFFFFF, BORDER_BTN = 0x3DFFFFFF;
    public static final int DANGER = 0xFFE05050;
    public static final int R_FIELD = 12, R_CARD = 16, R_SHEET = 24, TOUCH = 48, GRID = 8;

    private Ui() {}

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
