package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Stockage des projets dans le dossier privé de l'application.
 *
 * files/projects/manga/NomDeLOeuvre/project.json
 * files/projects/manga/NomDeLOeuvre/page_0001.png ...
 * files/projects/manga/NomDeLOeuvre/timelapse.log
 */
public class ProjectStore {

    private static final Object LOCK = new Object();
    private static final String PROJECT_FILE = "project.json";
    private static final String LOG_FILE = "timelapse.log";

    private final File root;

    public ProjectStore(Context context) {
        root = new File(context.getApplicationContext().getFilesDir(), "projects");
    }

    /** Transforme un titre en nom de dossier sûr. */
    public static String sanitize(String name) {
        if (name == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        String trimmed = name.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == ' ' || ch == '-' || ch == '_') {
                sb.append(ch);
            } else {
                sb.append('_');
            }
        }
        String s = sb.toString().trim();
        if (s.length() > 60) {
            s = s.substring(0, 60).trim();
        }
        return s;
    }

    private File typeRoot(String type) {
        return new File(root, Project.dirOf(type));
    }

    public File projectDir(Project p) {
        return new File(typeRoot(p.type), p.folder);
    }

    public File pageFile(Project p, int index) {
        return new File(projectDir(p), String.format(Locale.US, "page_%04d.png", index + 1));
    }

    public boolean nameExists(String type, String title) {
        String folder = sanitize(title);
        if (folder.isEmpty()) {
            return false;
        }
        synchronized (LOCK) {
            return new File(typeRoot(type), folder).exists();
        }
    }

    public Project create(String type, String title, int pages, int width, int height,
                          String formatLabel) throws IOException {
        String folder = sanitize(title);
        if (folder.isEmpty()) {
            throw new IOException("Nom invalide");
        }
        synchronized (LOCK) {
            File dir = new File(typeRoot(type), folder);
            if (dir.exists()) {
                throw new IOException("Ce projet existe déjà");
            }
            if (!dir.mkdirs()) {
                throw new IOException("Impossible de créer le dossier");
            }
            long now = System.currentTimeMillis();
            Project p = new Project();
            p.folder = folder;
            p.type = type;
            p.title = title.trim();
            p.pageCount = pages;
            p.width = width;
            p.height = height;
            p.formatLabel = formatLabel;
            p.createdAt = now;
            p.updatedAt = now;
            p.currentPage = 0;
            save(p);
            return p;
        }
    }

    public List<Project> list() {
        List<Project> out = new ArrayList<>();
        synchronized (LOCK) {
            String[] types = {"manga", "illustration", "animation"};
            for (String t : types) {
                File[] dirs = new File(root, t).listFiles();
                if (dirs == null) {
                    continue;
                }
                for (File d : dirs) {
                    if (!d.isDirectory()) {
                        continue;
                    }
                    Project p = readProject(t, d);
                    if (p != null) {
                        out.add(p);
                    }
                }
            }
        }
        Collections.sort(out, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        return out;
    }

    /** Charge un projet à partir de sa clé "type/dossier". */
    public Project load(String key) {
        if (key == null) {
            return null;
        }
        int slash = key.indexOf('/');
        if (slash <= 0 || slash >= key.length() - 1) {
            return null;
        }
        String typeDir = key.substring(0, slash);
        String folder = key.substring(slash + 1);
        synchronized (LOCK) {
            return readProject(typeDir, new File(new File(root, typeDir), folder));
        }
    }

    private Project readProject(String typeDir, File dir) {
        File f = new File(dir, PROJECT_FILE);
        if (!f.exists()) {
            return null;
        }
        try {
            JSONObject o = new JSONObject(readText(f));
            Project p = new Project();
            p.folder = dir.getName();
            p.type = o.optString("type", "manga".equals(typeDir)
                    ? Project.TYPE_MANGA_ONESHOT : Project.TYPE_ILLUSTRATION);
            p.title = o.optString("title", dir.getName());
            p.pageCount = Math.max(1, o.optInt("pages", 1));
            p.width = o.optInt("width", 0);
            p.height = o.optInt("height", 0);
            p.formatLabel = o.optString("format", "");
            p.createdAt = o.optLong("createdAt", 0L);
            p.updatedAt = o.optLong("updatedAt", 0L);
            p.currentPage = Math.max(0, Math.min(o.optInt("currentPage", 0), p.pageCount - 1));
            p.fps = o.optInt("fps", 12);
            if (p.width <= 0 || p.height <= 0) {
                return null;
            }
            return p;
        } catch (Exception e) {
            return null;
        }
    }

    public void save(Project p) throws IOException {
        synchronized (LOCK) {
            saveLocked(p);
        }
    }

    private void saveLocked(Project p) throws IOException {
        try {
            JSONObject o = new JSONObject();
            o.put("version", 1);
            o.put("type", p.type);
            o.put("title", p.title);
            o.put("pages", p.pageCount);
            o.put("width", p.width);
            o.put("height", p.height);
            o.put("format", p.formatLabel);
            o.put("createdAt", p.createdAt);
            o.put("updatedAt", p.updatedAt);
            o.put("currentPage", p.currentPage);
            o.put("fps", p.fps);
            File dir = projectDir(p);
            File tmp = new File(dir, PROJECT_FILE + ".tmp");
            writeText(tmp, o.toString());
            File dest = new File(dir, PROJECT_FILE);
            if (!tmp.renameTo(dest)) {
                throw new IOException("Écriture du projet impossible");
            }
        } catch (org.json.JSONException e) {
            throw new IOException(e.getMessage());
        }
    }

    public void delete(Project p) {
        synchronized (LOCK) {
            deleteRecursive(projectDir(p));
        }
    }

    private static void deleteRecursive(File f) {
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteRecursive(c);
            }
        }
        f.delete();
    }

    /** Lit une page. Retourne null si la page n'a encore jamais été enregistrée (page vierge). */
    public Bitmap readPage(Project p, int index) throws IOException {
        File f = pageFile(p, index);
        if (!f.exists()) {
            return null;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        o.inMutable = true;
        Bitmap bmp;
        try {
            bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (OutOfMemoryError e) {
            throw new IOException("Mémoire insuffisante");
        }
        if (bmp == null) {
            throw new IOException("Page illisible");
        }
        return bmp;
    }

    /** Écrit une page de façon sûre : fichier temporaire puis renommage. */
    public void writePage(Project p, int index, Bitmap bmp) throws IOException {
        synchronized (LOCK) {
            File dest = pageFile(p, index);
            File tmp = new File(dest.getParentFile(), dest.getName() + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw new IOException("Compression PNG impossible");
                }
                out.flush();
            } finally {
                out.close();
            }
            if (!tmp.renameTo(dest)) {
                throw new IOException("Écriture de la page impossible");
            }
        }
    }

    /** Ajoute des événements de dessin réels au journal du timelapse. */
    public void appendLog(Project p, List<String> lines) throws IOException {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        synchronized (LOCK) {
            File f = new File(projectDir(p), LOG_FILE);
            Writer w = new OutputStreamWriter(new FileOutputStream(f, true), StandardCharsets.UTF_8);
            try {
                for (String line : lines) {
                    w.write(line);
                    w.write('\n');
                }
                w.flush();
            } finally {
                w.close();
            }
        }
    }

    private static String readText(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }

    private static void writeText(File f, String text) throws IOException {
        FileOutputStream out = new FileOutputStream(f);
        try {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.flush();
        } finally {
            out.close();
        }
    }

    // =========================================================
    // CALQUES (un PNG par calque + un fichier JSON par page)
    // =========================================================

    public static class LayerSet {
        public final List<DrawingLayer> layers = new ArrayList<>();
        public int selected = 0;
    }

    private File layersJson(Project p, int index) {
        return new File(projectDir(p),
                String.format(Locale.US, "page_%04d_layers.json", index + 1));
    }

    private String layerPrefix(int index) {
        return String.format(Locale.US, "page_%04d_layer_", index + 1);
    }

    /** Enregistre tous les calques d'une page (ordre : bas vers haut). */
    public void writeLayers(Project p, int index, List<DrawingLayer> layers,
                            int selected) throws IOException {
        synchronized (LOCK) {
            File dir = projectDir(p);
            List<String> keep = new ArrayList<>();
            try {
                JSONArray arr = new JSONArray();
                for (DrawingLayer l : layers) {
                    if (l == null || !l.isValid()) {
                        continue;
                    }
                    String fn = layerPrefix(index) + sanitize(l.id) + ".png";
                    File dest = new File(dir, fn);
                    File tmp = new File(dir, fn + ".tmp");
                    FileOutputStream out = new FileOutputStream(tmp);
                    try {
                        if (!l.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            throw new IOException("Compression du calque impossible");
                        }
                        out.flush();
                    } finally {
                        out.close();
                    }
                    if (!tmp.renameTo(dest)) {
                        throw new IOException("Écriture du calque impossible");
                    }
                    keep.add(fn);

                    JSONObject lo = new JSONObject();
                    lo.put("id", l.id);
                    lo.put("name", l.name);
                    lo.put("file", fn);
                    lo.put("visible", l.visible);
                    lo.put("locked", l.locked);
                    lo.put("alphaLocked", l.alphaLocked);
                    lo.put("opacity", l.opacity);
                    lo.put("blendMode", l.blendMode);
                    arr.put(lo);
                }
                JSONObject root = new JSONObject();
                root.put("version", 1);
                root.put("selected", selected);
                root.put("layers", arr);

                File jf = layersJson(p, index);
                File jtmp = new File(dir, jf.getName() + ".tmp");
                writeText(jtmp, root.toString());
                if (!jtmp.renameTo(jf)) {
                    throw new IOException("Écriture de la liste des calques impossible");
                }
            } catch (org.json.JSONException e) {
                throw new IOException(e.getMessage());
            }

            // Supprime les anciens fichiers de calques qui n'existent plus
            File[] files = dir.listFiles();
            if (files != null) {
                String prefix = layerPrefix(index);
                for (File f : files) {
                    String n = f.getName();
                    if (n.startsWith(prefix) && n.endsWith(".png") && !keep.contains(n)) {
                        f.delete();
                    }
                }
            }
        }
    }

    /** Lit les calques d'une page. Retourne null si aucun n'est enregistré (ancien projet). */
    public LayerSet readLayers(Project p, int index, int width, int height) throws IOException {
        File jf = layersJson(p, index);
        if (!jf.exists()) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(readText(jf));
            JSONArray arr = root.getJSONArray("layers");
            LayerSet set = new LayerSet();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject lo = arr.getJSONObject(i);
                File f = new File(projectDir(p), lo.getString("file"));
                if (!f.exists()) {
                    continue;
                }
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.ARGB_8888;
                o.inMutable = true;
                Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
                if (bmp == null) {
                    continue;
                }
                if (bmp.getWidth() != width || bmp.getHeight() != height) {
                    Bitmap fixed = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                    new Canvas(fixed).drawBitmap(bmp, 0f, 0f, null);
                    bmp.recycle();
                    bmp = fixed;
                }
                DrawingLayer l = new DrawingLayer(
                        lo.optString("id", "layer_" + (i + 1)),
                        lo.optString("name", "Calque " + (i + 1)),
                        bmp);
                l.visible = lo.optBoolean("visible", true);
                l.locked = lo.optBoolean("locked", false);
                l.alphaLocked = lo.optBoolean("alphaLocked", false);
                l.setOpacity(lo.optInt("opacity", 255));
                l.blendMode = lo.optInt("blendMode", 0);
                set.layers.add(l);
            }
            if (set.layers.isEmpty()) {
                return null;
            }
            set.selected = Math.max(0, Math.min(root.optInt("selected", 0),
                    set.layers.size() - 1));
            return set;
        } catch (org.json.JSONException e) {
            return null;
        } catch (OutOfMemoryError e) {
            throw new IOException("Mémoire insuffisante");
        }
    }
}
