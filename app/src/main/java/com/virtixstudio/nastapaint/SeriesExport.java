package com.virtixstudio.nastapaint;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.widget.Toast;
import java.io.*;
import java.util.zip.*;

final class SeriesExport {
    static void choose(Activity a, Project p, ProjectStore s) {
        String[] f = {"ZIP (PNG)", "ZIP (JPG)", "ZIP (WebP)", "PDF"};
        new AlertDialog.Builder(a).setTitle("Exporter " + p.pageCount + " pages")
            .setItems(f, (d, i) -> new Thread(() -> run(a, p, s, i)).start()).show();
    }

    private static Bitmap page(Project p, ProjectStore s, int i) throws IOException {
        Bitmap out = Bitmap.createBitmap(p.width, p.height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(Color.WHITE);
        Bitmap src = s.readPage(p, i);
        if (src != null) { c.drawBitmap(src, 0, 0, null); src.recycle(); }
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTextSize(p.width / 60f);
        t.setTextAlign(Paint.Align.CENTER);
        t.setColor(Color.BLACK);
        t.setShadowLayer(4, 0, 0, Color.WHITE);
        c.drawText(String.valueOf(i + 1), p.width / 2f, p.height - p.width / 80f, t);
        return out;
    }

    private static void run(Activity a, Project p, ProjectStore s, int kind) {
        String name = p.folder + "-" + System.currentTimeMillis() + (kind == 3 ? ".pdf" : ".zip");
        String msg;
        try (OutputStream os = open(a, name, kind == 3)) {
            if (kind == 3) {
                PdfDocument pdf = new PdfDocument();
                for (int i = 0; i < p.pageCount; i++) {
                    Bitmap b = page(p, s, i);
                    PdfDocument.Page pg = pdf.startPage(new PdfDocument.PageInfo.Builder(p.width, p.height, i + 1).create());
                    pg.getCanvas().drawBitmap(b, 0, 0, null);
                    pdf.finishPage(pg);
                }
                pdf.writeTo(os);
                pdf.close();
            } else {
                Bitmap.CompressFormat cf = kind == 0 ? Bitmap.CompressFormat.PNG
                        : kind == 1 ? Bitmap.CompressFormat.JPEG : Bitmap.CompressFormat.WEBP;
                String ext = kind == 0 ? ".png" : kind == 1 ? ".jpg" : ".webp";
                ZipOutputStream z = new ZipOutputStream(os);
                for (int i = 0; i < p.pageCount; i++) {
                    Bitmap b = page(p, s, i);
                    z.putNextEntry(new ZipEntry(String.format(java.util.Locale.US, "%03d", i + 1) + ext));
                    b.compress(cf, 95, z);
                    z.closeEntry();
                    b.recycle();
                }
                z.finish();
            }
            msg = "Enregistré : " + name;
        } catch (Exception | OutOfMemoryError e) {
            msg = "Export impossible : " + e.getMessage();
        }
        String m = msg;
        a.runOnUiThread(() -> Toast.makeText(a, m, Toast.LENGTH_LONG).show());
    }

    private static OutputStream open(Context c, String name, boolean pdf) throws IOException {
        if (Build.VERSION.SDK_INT < 29) return new FileOutputStream(new File(c.getExternalFilesDir(null), name));
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, pdf ? "application/pdf" : "application/zip");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/NASTA-PAINT");
        Uri u = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (u == null) throw new IOException("Téléchargements inaccessibles");
        return c.getContentResolver().openOutputStream(u);
    }
}
