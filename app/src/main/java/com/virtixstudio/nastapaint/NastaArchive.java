package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Import / export des projets modifiables : fichier .nasta = zip du dossier projet. */
public class NastaArchive {
    static final int REQ_EXP = 73, REQ_IMP = 74;
    static final String MARK = "nasta.json";
    static Project pending;

    static void addButtons(Activity a, LinearLayout root, float d) {
        root.addView(btn(a, "Exporter un projet (.nasta)", d, () -> chooseProject(a)));
        root.addView(btn(a, "Importer un projet (.nasta)", d, () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            a.startActivityForResult(i, REQ_IMP);
        }));
    }

    private static Button btn(Activity a, String s, float d, Runnable r) {
        Button bt = new Button(a);
        bt.setText(s);
        bt.setTextColor(Color.WHITE);
        bt.setBackgroundColor(0xFF1C1C1C);
        bt.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (56 * d));
        lp.topMargin = (int) (16 * d);
        bt.setLayoutParams(lp);
        return bt;
    }

    private static void chooseProject(Activity a) {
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
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/octet-stream");
                    i.putExtra(Intent.EXTRA_TITLE, ProjectStore.sanitize(pending.title) + ".nasta");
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
        new Thread(() -> {
            String msg;
            try {
                if (req == REQ_EXP) {
                    exportTo(a, p, a.getContentResolver().openOutputStream(u));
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

    static void exportTo(Activity a, Project p, OutputStream out) throws IOException {
        if (p == null || out == null) {
            throw new IOException("projet introuvable");
        }
        File dir = new ProjectStore(a).projectDir(p);
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(out))) {
            z.putNextEntry(new ZipEntry(MARK));
            z.write("{\"format\":\"NF\",\"version\":1}".getBytes("UTF-8"));
            z.closeEntry();
            addDir(z, dir, "");
        }
    }

    private static void addDir(ZipOutputStream z, File dir, String prefix) throws IOException {
        File[] fs = dir.listFiles();
        if (fs == null) {
            return;
        }
        byte[] buf = new byte[65536];
        for (File f : fs) {
            if (f.isDirectory()) {
                addDir(z, f, prefix + f.getName() + "/");
                continue;
            }
            z.putNextEntry(new ZipEntry(prefix + f.getName()));
            try (FileInputStream in = new FileInputStream(f)) {
                int n;
                while ((n = in.read(buf)) > 0) {
                    z.write(buf, 0, n);
                }
            }
            z.closeEntry();
        }
    }

    static Project importFrom(Activity a, InputStream in) throws Exception {
        if (in == null) {
            throw new IOException("fichier illisible");
        }
        File tmp = new File(a.getFilesDir(), "import_tmp");
        deleteRec(tmp);
        tmp.mkdirs();
        String base = tmp.getCanonicalPath() + File.separator;
        byte[] buf = new byte[65536];
        try (ZipInputStream z = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                String name = e.getName().replace('\\', '/');
                if (MARK.equals(name)) {
                    continue;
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
                try (FileOutputStream o = new FileOutputStream(f)) {
                    int n;
                    while ((n = z.read(buf)) > 0) {
                        o.write(buf, 0, n);
                    }
                }
            }
        }
        File pj = new File(tmp, "project.json");
        if (!pj.exists()) {
            deleteRec(tmp);
            throw new IOException("project.json absent");
        }
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (FileInputStream fi = new FileInputStream(pj)) {
            int n;
            while ((n = fi.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
        }
        JSONObject o = new JSONObject(bo.toString("UTF-8"));
        String type = o.optString("type", Project.TYPE_ILLUSTRATION);
        String title = o.optString("title", "Import");
        File typeRoot = new File(new File(a.getFilesDir(), "projects"), Project.dirOf(type));
        typeRoot.mkdirs();
        String b = ProjectStore.sanitize(title);
        String folder = b;
        int k = 2;
        while (new File(typeRoot, folder).exists()) {
            folder = b + " " + k++;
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
