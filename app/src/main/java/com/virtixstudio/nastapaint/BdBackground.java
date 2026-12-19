package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/** Fond d'accueil noir et blanc type BD : papier, trame de points aux coins, cadre de page. */
final class BdBackground extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    BdBackground(Context c) {
        super(c);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float d = getResources().getDisplayMetrics().density;
        int w = getWidth();
        int h = getHeight();
        cv.drawColor(Color.WHITE);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.BLACK);
        p.setAlpha(80);
        float step = 9 * d;
        float reach = Math.min(w, h) * 0.38f;
        for (float y = 0; y < h; y += step) {
            int row = (int) (y / step);
            for (float x = (row % 2 == 0 ? 0 : step / 2); x < w; x += step) {
                float dist = Math.min((float) Math.hypot(w - x, y), (float) Math.hypot(x, h - y));
                if (dist >= reach) {
                    continue;
                }
                float r = (1f - dist / reach) * 0.32f * step;
                if (r > 0.4f) {
                    cv.drawCircle(x, y, r, p);
                }
            }
        }
        p.setAlpha(255);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * d);
        cv.drawRect(6 * d, 6 * d, w - 6 * d, h - 6 * d, p);
    }
}
