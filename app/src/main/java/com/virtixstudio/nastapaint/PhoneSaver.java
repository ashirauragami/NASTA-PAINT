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

    public static void save(final Activity a, final Bitmap bmp0, String base) {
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
        final String name = base + "_" + System.currentTimeMillis() + ".png";
        new Thread(() -> {
            boolean ok = false;
            final Bitmap bmp = Watermark.apply(a, bmp0);
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                    v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    v.put(MediaStore.Images.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_PICTURES + "/NASTA-PAINT");
                    Uri u = a.getContentResolver().insert(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                    if (u != null) {
                        try (OutputStream o = a.getContentResolver().openOutputStream(u)) {
                            ok = bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
                        }
                    }
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_PICTURES), "NASTA-PAINT");
                    dir.mkdirs();
                    File f = new File(dir, name);
                    try (FileOutputStream o = new FileOutputStream(f)) {
                        ok = bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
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
