package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Color;

/**
 * Calque indépendant de NASTA PAINT.
 *
 * Chaque calque possède son propre bitmap transparent.
 * L'ordre de la liste des calques déterminera l'ordre de composition.
 */
public class DrawingLayer {

    public String id;
    public String name;

    public Bitmap bitmap;

    public boolean visible = true;
    public boolean locked = false;
    public boolean alphaLocked = false;

    /** Opacité comprise entre 0 et 255. */
    public int opacity = 255;

    /** Mode de fusion Android : valeur par défaut = normal. */
    public int blendMode = 0;
    /** Calque croquis : bleu à l’écran, masqué à l’export. */
    public boolean sketch = false;
    public static final android.graphics.ColorFilter SKETCH_FILTER = new android.graphics.PorterDuffColorFilter(0xFF5B8DEF, android.graphics.PorterDuff.Mode.SRC_IN);

    public DrawingLayer(String id, String name, int width, int height) {
        this.id = id;
        this.name = name;
        this.bitmap = Bitmap.createBitmap(
                width,
                height,
                Bitmap.Config.ARGB_8888
        );
        this.bitmap.eraseColor(Color.TRANSPARENT);
    }

    public DrawingLayer(
            String id,
            String name,
            Bitmap bitmap
    ) {
        this.id = id;
        this.name = name;
        this.bitmap = bitmap;
    }

    public boolean isValid() {
        return bitmap != null
                && !bitmap.isRecycled()
                && bitmap.getWidth() > 0
                && bitmap.getHeight() > 0;
    }

    public void setOpacity(int value) {
        opacity = Math.max(0, Math.min(255, value));
    }

    public DrawingLayer duplicate(String newId, String newName) {
        if (!isValid()) {
            return null;
        }

        Bitmap copy = bitmap.copy(
                Bitmap.Config.ARGB_8888,
                true
        );

        DrawingLayer result = new DrawingLayer(
                newId,
                newName,
                copy
        );

        result.visible = visible;
        result.locked = false;
        result.alphaLocked = alphaLocked; result.sketch = sketch;
        result.opacity = opacity;
        result.blendMode = blendMode;

        return result;
    }

    public void release() {
        if (bitmap != null && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
        bitmap = null;
    }

    public static final String[] BLEND_NAMES = {
            "Normal", "Multiplier", "Écran", "Superposition",
            "Obscurcir", "Éclaircir", "Addition"
    };

    private static final android.graphics.PorterDuff.Mode[] BLEND_MODES = {
            android.graphics.PorterDuff.Mode.SRC_OVER,
            android.graphics.PorterDuff.Mode.MULTIPLY,
            android.graphics.PorterDuff.Mode.SCREEN,
            android.graphics.PorterDuff.Mode.OVERLAY,
            android.graphics.PorterDuff.Mode.DARKEN,
            android.graphics.PorterDuff.Mode.LIGHTEN,
            android.graphics.PorterDuff.Mode.ADD
    };

    private android.graphics.PorterDuffXfermode cachedXfer;
    private int cachedFor = -1;

    /** Mode de fusion prêt pour un Paint (null = normal). */
    public android.graphics.PorterDuffXfermode xfermode() {
        if (blendMode <= 0 || blendMode >= BLEND_MODES.length) {
            return null;
        }
        if (cachedXfer == null || cachedFor != blendMode) {
            cachedXfer = new android.graphics.PorterDuffXfermode(BLEND_MODES[blendMode]);
            cachedFor = blendMode;
        }
        return cachedXfer;
    }

    public String blendName() {
        return (blendMode >= 0 && blendMode < BLEND_NAMES.length)
                ? BLEND_NAMES[blendMode] : BLEND_NAMES[0];
    }
}
