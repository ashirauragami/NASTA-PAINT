package com.virtixstudio.nastapaint;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** Enregistre l'illustration en PNG dans Images/NASTA-PAINT du téléphone. */
public class PhoneSaver {

    public static void save(final Activity a, final Bitmap b, String base) {
        save(a, b, base, "png");
    }

    private static Bitmap flat(Bitmap s, String f) {
        if (!f.equals("jpg")) {
            return s;
        }
        Bitmap o = Bitmap.createBitmap(s.getWidth(), s.getHeight(), Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(o);
        c.drawColor(0xFFFFFFFF);
        c.drawBitmap(s, 0, 0, null);
        return o;
    }

    public static void save(final Activity a, final Bitmap bmp0, String base, final String ext) {
        final String mime = ext.equals("jpg") ? "image/jpeg" : ext.equals("webp") ? "image/webp" : "image/png";
        final Bitmap.CompressFormat cf = ext.equals("jpg") ? Bitmap.CompressFormat.JPEG : ext.equals("webp") ? Bitmap.CompressFormat.WEBP : Bitmap.CompressFormat.PNG;
        final int q = ext.equals("png") ? 100 : 95;
        if (bmp0 == null) {
            Toast.makeText(a, "Rien à enregistrer", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT < 29 && a.checkSelfPermission(
                Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 77);
            Toast.makeText(a, "Autorise le stockage, puis réessaie", Toast.LENGTH_LONG).show();
            return;
        }
        final String name = base + "_" + System.currentTimeMillis() + "." + ext;
        new Thread(() -> {
            boolean ok = false;
            final Bitmap bmp = flat(Watermark.apply(a, bmp0), ext);
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                    v.put(MediaStore.Images.Media.MIME_TYPE, mime);
                    v.put(MediaStore.Images.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_PICTURES + "/NASTA-PAINT");
                    Uri u = a.getContentResolver().insert(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                    if (u != null) {
                        try (OutputStream o = a.getContentResolver().openOutputStream(u)) {
                            ok = bmp.compress(cf, q, o);
                        }
                    }
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_PICTURES), "NASTA-PAINT");
                    dir.mkdirs();
                    File f = new File(dir, name);
                    try (FileOutputStream o = new FileOutputStream(f)) {
                        ok = bmp.compress(cf, q, o);
                    }
                    MediaScannerConnection.scanFile(a, new String[]{f.getAbsolutePath()}, null, null);
                }
            } catch (Exception e) {
                ok = false;
            }
            final boolean r = ok;
            a.runOnUiThread(() -> Toast.makeText(a,
                    r ? "Enregistré dans Images/NASTA-PAINT" : "Échec de l'enregistrement",
                    Toast.LENGTH_LONG).show());
        }).start();
    }
}
