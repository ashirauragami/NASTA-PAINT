package com.virtixstudio.nastapaint;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Copie une page PNG dans la galerie : Pictures/NASTA-PAINT. */
final class SaveHelper {

    private SaveHelper() {
    }

    static boolean savePng(Context ctx, File src, String name) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver r = ctx.getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, name + ".png");
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/NASTA-PAINT");
                v.put(MediaStore.Images.Media.IS_PENDING, 1);
                Uri uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (uri == null) {
                    return false;
                }
                try {
                    OutputStream out = r.openOutputStream(uri);
                    if (out == null) {
                        r.delete(uri, null, null);
                        return false;
                    }
                    copy(src, out);
                } catch (Exception e) {
                    r.delete(uri, null, null);
                    return false;
                }
                v.clear();
                v.put(MediaStore.Images.Media.IS_PENDING, 0);
                r.update(uri, v, null, null);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_PICTURES), "NASTA-PAINT");
                if (!dir.exists() && !dir.mkdirs()) {
                    return false;
                }
                File dest = new File(dir, name + ".png");
                copy(src, new FileOutputStream(dest));
                MediaScannerConnection.scanFile(ctx,
                        new String[]{dest.getAbsolutePath()},
                        new String[]{"image/png"}, null);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void copy(File src, OutputStream out) throws Exception {
        InputStream in = new FileInputStream(src);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
        } finally {
            in.close();
            out.close();
        }
    }

    static boolean saveVideo(Context ctx, File src, String name) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver r = ctx.getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.Video.Media.DISPLAY_NAME, name + ".mp4");
                v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
                v.put(MediaStore.Video.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_MOVIES + "/NASTA-PAINT");
                v.put(MediaStore.Video.Media.IS_PENDING, 1);
                Uri uri = r.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
                if (uri == null) {
                    return false;
                }
                try {
                    OutputStream out = r.openOutputStream(uri);
                    if (out == null) {
                        r.delete(uri, null, null);
                        return false;
                    }
                    copy(src, out);
                } catch (Exception e) {
                    r.delete(uri, null, null);
                    return false;
                }
                v.clear();
                v.put(MediaStore.Video.Media.IS_PENDING, 0);
                r.update(uri, v, null, null);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_MOVIES), "NASTA-PAINT");
                if (!dir.exists() && !dir.mkdirs()) {
                    return false;
                }
                File dest = new File(dir, name + ".mp4");
                copy(src, new FileOutputStream(dest));
                MediaScannerConnection.scanFile(ctx,
                        new String[]{dest.getAbsolutePath()},
                        new String[]{"video/mp4"}, null);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
