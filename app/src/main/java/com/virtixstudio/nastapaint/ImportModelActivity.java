package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class ImportModelActivity extends Activity {
    private static final long MAX_BYTES = 400L * 1024 * 1024;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b == null) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (res == RESULT_OK && data != null) copy(data.getData());
        finish();
    }

    private static String propre(String s) { return s.replaceAll("[#?%\\\\]", "_"); }

    private void copy(Uri u) {
        String msg = "Import impossible";
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            c.moveToFirst();
            String name = propre(c.getString(0).replace("/", "_"));
            String low = name.toLowerCase();
            File dir = new File(getFilesDir(), "models");
            dir.mkdirs();
            if (low.endsWith(".zip")) {
                msg = unzip(u, new File(dir, name.substring(0, name.length() - 4)));
            } else if (low.matches(".*\\.(glb|fbx|obj|dae|stl|ply)")) {
                try (InputStream in = getContentResolver().openInputStream(u);
                     OutputStream out = new FileOutputStream(new File(dir, name))) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                msg = name + " ajouté aux Modèles 3D";
            } else {
                msg = "Choisis un ZIP ou un fichier GLB, FBX, OBJ, DAE, STL ou PLY";
            }
        } catch (Exception e) {
            msg = "Import impossible : " + e.getMessage();
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private String unzip(Uri u, File root) throws Exception {
        root.mkdirs();
        String base = root.getCanonicalPath() + File.separator;
        long total = 0;
        int files = 0, models = 0;
        byte[] buf = new byte[16384];
        try (ZipInputStream z = new ZipInputStream(getContentResolver().openInputStream(u))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String full = e.getName().replace('\\', '/');
                if (full.startsWith("__MACOSX") || full.contains("/._")) continue;
                StringBuilder rel = new StringBuilder();
                for (String p : full.split("/")) {
                    if (p.isEmpty() || p.equals(".") || p.equals("..")) continue;
                    if (rel.length() > 0) rel.append('/');
                    rel.append(propre(p));
                }
                if (rel.length() == 0) continue;
                File out = new File(root, rel.toString());
                if (!out.getCanonicalPath().startsWith(base)) continue;
                out.getParentFile().mkdirs();
                try (OutputStream o = new FileOutputStream(out)) {
                    int n;
                    while ((n = z.read(buf)) > 0) {
                        total += n;
                        if (total > MAX_BYTES) throw new Exception("ZIP trop gros");
                        o.write(buf, 0, n);
                    }
                }
                files++;
                if (rel.toString().toLowerCase().matches(".*\\.(glb|fbx|obj|dae|stl|ply)")) models++;
            }
        }
        if (models == 0) return "Aucun modèle trouvé dans le ZIP";
        return models + " modèle(s) importé(s) (" + files + " fichiers)";
    }
}
