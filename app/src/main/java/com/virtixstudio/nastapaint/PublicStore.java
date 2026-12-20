package com.virtixstudio.nastapaint;

import android.content.ContentValues;
import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Copie un fichier dans Download/NASTA-PAINT/<sub>/, visible dans le gestionnaire de fichiers. */
final class PublicStore {
    static void mirror(Context c, File src, String sub, String mime) {
        try {
            OutputStream os;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, src.getName());
                v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/NASTA-PAINT/" + sub);
                android.net.Uri u = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (u == null) return;
                os = c.getContentResolver().openOutputStream(u);
            } else {
                File d = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS), "NASTA-PAINT/" + sub);
                d.mkdirs();
                os = new FileOutputStream(new File(d, src.getName()));
            }
            try (InputStream in = new FileInputStream(src); OutputStream o = os) {
                byte[] b = new byte[16384];
                int n;
                while ((n = in.read(b)) > 0) o.write(b, 0, n);
            }
        } catch (Exception ignored) {
        }
    }
}
