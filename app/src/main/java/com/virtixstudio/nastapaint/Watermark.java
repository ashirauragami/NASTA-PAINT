package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Filigrane NASTA PAINT : activé par défaut, réglage caché. */
public class Watermark {
    private static final String P = "nasta_wm";

    public static boolean isOn(Context c) {
        return c.getSharedPreferences(P, 0).getBoolean("on", true);
    }

    public static boolean toggle(Context c) {
        boolean v = !isOn(c);
        c.getSharedPreferences(P, 0).edit().putBoolean("on", v).apply();
        return v;
    }

    public static Bitmap apply(Context c, Bitmap src) {
        if (src == null || !isOn(c)) return src;
        Bitmap out = src.isMutable() ? src : src.copy(Bitmap.Config.ARGB_8888, true);
        if (out == null) return src;
        Canvas cv = new Canvas(out);
        float w = out.getWidth(), h = out.getHeight();
        float u = Math.min(w, h) / 40f;
        final String name = "NASTA PAINT";

        // 1) Trame diagonale très discrète : lisible sur clair comme sur foncé, dure à rogner
        Paint tile = new Paint(Paint.ANTI_ALIAS_FLAG);
        tile.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        tile.setTextSize(u * 1.6f);
        tile.setLetterSpacing(0.15f);
        tile.setColor(0x1E000000);
        tile.setShadowLayer(u * 0.12f, u * 0.06f, u * 0.06f, 0x30FFFFFF);
        float stepX = tile.measureText(name) + u * 6f;
        float stepY = u * 7f;
        float diag = (float) Math.hypot(w, h);
        cv.save();
        cv.rotate(-30f, w / 2f, h / 2f);
        int row = 0;
        for (float y = (h - diag) / 2f; y < (h + diag) / 2f; y += stepY, row++) {
            float off = (row % 2) * stepX / 2f;
            for (float x = (w - diag) / 2f - off; x < (w + diag) / 2f; x += stepX) {
                cv.drawText(name, x, y, tile);
            }
        }
        cv.restore();

        // 2) Pastille en bas à droite : logo rond + nom, lisible sur n'importe quel fond
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        t.setTextSize(u * 1.5f);
        t.setLetterSpacing(0.12f);
        t.setColor(0xFFFFFFFF);
        float tw = t.measureText(name);
        float ic = u * 2.4f, pad = u * 0.6f, gap = u * 0.7f, padR = u * 1.1f;
        float bw = pad + ic + gap + tw + padR;
        float bh = ic + pad * 2f;
        float right = w - u, bottom = h - u;
        RectF r = new RectF(right - bw, bottom - bh, right, bottom);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xBB121316);
        cv.drawRoundRect(r, bh / 2f, bh / 2f, bg);
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(u * 0.08f);
        ring.setColor(0x55FFFFFF);
        cv.drawRoundRect(r, bh / 2f, bh / 2f, ring);

        Bitmap logo = BitmapFactory.decodeResource(c.getResources(), R.mipmap.nasta_icon);
        if (logo != null) {
            float ix = r.left + pad, iy = r.top + pad;
            Path circle = new Path();
            circle.addCircle(ix + ic / 2f, iy + ic / 2f, ic / 2f, Path.Direction.CW);
            cv.save();
            cv.clipPath(circle);
            Rect d = new Rect((int) ix, (int) iy, (int) (ix + ic), (int) (iy + ic));
            cv.drawBitmap(logo, null, d, new Paint(Paint.FILTER_BITMAP_FLAG));
            cv.restore();
        }
        float ty = r.centerY() - (t.ascent() + t.descent()) / 2f;
        cv.drawText(name, r.left + pad + ic + gap, ty, t);
        return out;
    }
}
