package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** Enregistre et relit les images d'une animation (PNG dans le dossier du projet). */
public class FrameStore {

    /** Aplatit les calques visibles en une seule image sur fond blanc. */
    public static Bitmap flatten(List<DrawingLayer> layers, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(0xFFFFFFFF);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (DrawingLayer l : layers) {
            if (l == null || !l.visible || l.sketch || !l.isValid()) {
                continue;
            }
            p.setAlpha(l.opacity);
            p.setXfermode(l.blendMode == 0 ? null : l.xfermode());
            c.drawBitmap(l.bitmap, 0, 0, p);
        }
        return out;
    }

    public static boolean save(Bitmap bmp, File file) {
        try (FileOutputStream os = new FileOutputStream(file)) {
            return bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        } catch (IOException e) {
            return false;
        }
    }

    public static Bitmap load(File file) {
        return file.exists() ? BitmapFactory.decodeFile(file.getPath()) : null;
    }

    /** Nom du fichier d'une image : frame_0001.png pour l'index 0. */
    public static String nameOf(int index) {
        return String.format(Locale.US, "frame_%04d.png", index + 1);
    }
}
