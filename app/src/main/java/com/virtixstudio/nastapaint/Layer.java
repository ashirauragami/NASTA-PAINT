package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Canvas;

public class Layer {
    public String name;
    public Bitmap bitmap;
    public Canvas canvas;
    public boolean visible = true;
    public float opacity = 1f;
    public boolean isReference = false;

    public Layer(String name, int w, int h) {
        this.name = name;
        bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        canvas = new Canvas(bitmap);
    }

    public Layer copy() {
        Layer l = new Layer(name, bitmap.getWidth(), bitmap.getHeight());
        l.canvas.drawBitmap(bitmap, 0, 0, null);
        l.visible = visible;
        l.opacity = opacity;
        l.isReference = isReference;
        return l;
    }
}
