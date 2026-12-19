package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Formats fermés Virtix Studio : NPF (précis, tout le projet) et NVP (léger, pages WebP). */
public class NastaArchive {
    static final int REQ_EXP = 7301, REQ_IMP = 7302;
    private static final byte[] MAGIC_NPF = {'N', 'P', 'F', 1};
    private static final byte[] MAGIC_NVP = {'N', 'V', 'P', 1};
    private static Project pending;
    private static boolean pendingLight;

    static void addRows(Activity a, LinearLayout list, int color) {
        row(a, list, color, "Importer un projet (.npf / .nvp)  ›", () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            a.startActivityForResult(i, REQ_IMP);
        });
        row(a, list, color, "Exporter en NPF (précis)  ›", () -> chooseProject(a, false));
        row(a, list, color, "Exporter en NVP (léger)  ›", () -> chooseProject(a, true));
    }

    private static void row(Activity a, LinearLayout list, int color, String s, Runnable r) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(16);
        t.setTextColor(color);
        int p = (int) (14 * a.getResources().getDisplayMetrics().density);
        t.setPadding(0, p, 0, p);
        t.setOnClickListener(v -> r.run());
        list.addView(t);
    }

    static void exportProject(Activity a, Project p, boolean light) {
        pending = p;
        pendingLight = light;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/octet-stream");
        i.putExtra(Intent.EXTRA_TITLE, ProjectStore.sanitize(p.title) + (light ? ".nvp" : ".npf"));
        a.startActivityForResult(i, REQ_EXP);
    }

    private static void chooseProject(Activity a, boolean light) {
        List<Project> list = new ProjectStore(a).list();
        if (list.isEmpty()) {
            Toast.makeText(a, "Aucun projet", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = list.get(i).title;
        }
        new AlertDialog.Builder(a).setTitle("Exporter quel projet ?")
                .setItems(names, (dlg, w) -> {
                    pending = list.get(w);
                    pendingLight = light;
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/octet-stream");
                    i.putExtra(Intent.EXTRA_TITLE,
                            ProjectStore.sanitize(pending.title) + (light ? ".nvp" : ".npf"));
                    a.startActivityForResult(i, REQ_EXP);
                }).show();
    }

    /** Retourne true si le résultat était pour nous. */
    static boolean onResult(Activity a, int req, int res, Intent data) {
        if (req != REQ_EXP && req != REQ_IMP) {
            return false;
        }
        if (res != Activity.RESULT_OK || data == null || data.getData() == null) {
            return true;
        }
        Uri u = data.getData();
        Project p = pending;
        boolean light = pendingLight;
        Toast.makeText(a, req == REQ_EXP ? "Export en cours…" : "Import en cours…",
                Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String msg;
            try {
                if (req == REQ_EXP) {
                    exportTo(a, p, light, a.getContentResolver().openOutputStream(u));
                    msg = "Export terminé";
                } else {
                    Project q = importFrom(a, a.getContentResolver().openInputStream(u));
                    msg = "Importé : " + q.title;
                }
            } catch (Exception e) {
                msg = "Échec : " + e.getMessage();
            }
            final String m = msg;
            a.runOnUiThread(() -> Toast.makeText(a, m, Toast.LENGTH_LONG).show());
        }).start();
        return true;
    }

    private static SecretKeySpec key() throws Exception {
        byte[] k = MessageDigest.getInstance("SHA-256")
                .digest("VirtixStudio|NASTA|npf-nvp-v1".getBytes("UTF-8"));
        return new SecretKeySpec(k, 0, 16, "AES");
    }

    static void exportTo(Activity a, Project p, boolean light, OutputStream out) throws Exception {
        if (p == null || out == null) {
            throw new IOException("projet introuvable");
        }
        File dir = new ProjectStore(a).projectDir(p);
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/CTR/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key(), new IvParameterSpec(iv));
        BufferedOutputStream bo = new BufferedOutputStream(out);
        bo.write(light ? MAGIC_NVP : MAGIC_NPF);
        bo.write(iv);
        try (ZipOutputStream z = new ZipOutputStream(new CipherOutputStream(bo, c))) {
            addDir(z, dir, "", light);
        }
    }

    private static void addDir(ZipOutputStream z, File dir, String prefix, boolean light)
            throws IOException {
        File[] fs = dir.listFiles();
        if (fs == null) {
            return;
        }
        byte[] buf = new byte[65536];
        for (File f : fs) {
            String n = f.getName();
            if (f.isDirectory()) {
                if (!light) {
                    addDir(z, f, prefix + n + "/", false);
                }
                continue;
            }
            if (light) {
                boolean page = n.matches("page_\\d{4}\\.png");
                if (!page && !n.equals("project.json")) {
                    continue;
                }
                if (page) {
                    Bitmap b = BitmapFactory.decodeFile(f.getPath());
                    if (b == null) {
                        continue;
                    }
                    ByteArrayOutputStream bs = new ByteArrayOutputStream();
                    b.compress(Build.VERSION.SDK_INT >= 30
                            ? Bitmap.CompressFormat.WEBP_LOSSY
                            : Bitmap.CompressFormat.WEBP, 80, bs);
                    b.recycle();
                    z.putNextEntry(new ZipEntry(prefix + n + ".w"));
                    z.write(bs.toByteArray());
                    z.closeEntry();
                    continue;
                }
            }
            z.putNextEntry(new ZipEntry(prefix + n));
            try (FileInputStream in = new FileInputStream(f)) {
                int k;
                while ((k = in.read(buf)) > 0) {
                    z.write(buf, 0, k);
                }
            }
            z.closeEntry();
        }
    }

    static Project importFrom(Activity a, InputStream raw) throws Exception {
        if (raw == null) {
            throw new IOException("fichier illisible");
        }
        DataInputStream din = new DataInputStream(new BufferedInputStream(raw));
        byte[] head = new byte[4];
        din.readFully(head);
        if (!Arrays.equals(head, MAGIC_NPF) && !Arrays.equals(head, MAGIC_NVP)) {
            throw new IOException("fichier non reconnu");
        }
        byte[] iv = new byte[16];
        din.readFully(iv);
        Cipher c = Cipher.getInstance("AES/CTR/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key(), new IvParameterSpec(iv));
        File tmp = new File(a.getFilesDir(), "import_tmp");
        deleteRec(tmp);
        tmp.mkdirs();
        String base = tmp.getCanonicalPath() + File.separator;
        byte[] buf = new byte[65536];
        try (ZipInputStream z = new ZipInputStream(new CipherInputStream(din, c))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                String name = e.getName().replace('\\', '/');
                boolean webp = name.endsWith(".w");
                if (webp) {
                    name = name.substring(0, name.length() - 2);
                }
                File f = new File(tmp, name);
                if (!f.getCanonicalPath().startsWith(base)) {
                    deleteRec(tmp);
                    throw new IOException("archive invalide");
                }
                if (e.isDirectory()) {
                    f.mkdirs();
                    continue;
                }
                f.getParentFile().mkdirs();
                if (webp) {
                    ByteArrayOutputStream bs = new ByteArrayOutputStream();
                    int k;
                    while ((k = z.read(buf)) > 0) {
                        bs.write(buf, 0, k);
                    }
                    byte[] w = bs.toByteArray();
                    Bitmap bm = BitmapFactory.decodeByteArray(w, 0, w.length);
                    if (bm == null) {
                        continue;
                    }
                    try (FileOutputStream fo = new FileOutputStream(f)) {
                        bm.compress(Bitmap.CompressFormat.PNG, 100, fo);
                    }
                    bm.recycle();
                } else {
                    try (FileOutputStream fo = new FileOutputStream(f)) {
                        int k;
                        while ((k = z.read(buf)) > 0) {
                            fo.write(buf, 0, k);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            deleteRec(tmp);
            throw ex;
        }
        File pj = new File(tmp, "project.json");
        if (!pj.exists()) {
            deleteRec(tmp);
            throw new IOException("project.json absent");
        }
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (FileInputStream fi = new FileInputStream(pj)) {
            int k;
            while ((k = fi.read(buf)) > 0) {
                bo.write(buf, 0, k);
            }
        }
        JSONObject o = new JSONObject(bo.toString("UTF-8"));
        String type = o.optString("type", Project.TYPE_ILLUSTRATION);
        String title = o.optString("title", "Import");
        File typeRoot = new File(new File(a.getFilesDir(), "projects"), Project.dirOf(type));
        typeRoot.mkdirs();
        String b = ProjectStore.sanitize(title);
        String folder = b;
        int n = 2;
        while (new File(typeRoot, folder).exists()) {
            folder = b + " " + n++;
        }
        if (!tmp.renameTo(new File(typeRoot, folder))) {
            deleteRec(tmp);
            throw new IOException("déplacement impossible");
        }
        ProjectStore st = new ProjectStore(a);
        Project p = st.load(Project.dirOf(type) + "/" + folder);
        if (p == null) {
            deleteRec(new File(typeRoot, folder));
            throw new IOException("projet illisible");
        }
        if (!folder.equals(b)) {
            p.title = title + " (import)";
            st.save(p);
        }
        return p;
    }

    private static void deleteRec(File f) {
        File[] fs = f.listFiles();
        if (fs != null) {
            for (File c : fs) {
                deleteRec(c);
            }
        }
        f.delete();
    }
}
