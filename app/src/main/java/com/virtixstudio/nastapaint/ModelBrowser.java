package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.Dialog;
import android.webkit.URLUtil;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Navigateur de modèles 3D (Poly Haven, CC0) : tout va dans models/<nom>/ et une copie dans Download/NASTA-PAINT/Modeles. */
public class ModelBrowser {
    private final Activity act;
    private final File dir;
    private final Runnable changed;

    public ModelBrowser(Activity act, File dir, Runnable changed) {
        this.act = act;
        this.dir = dir;
        this.changed = changed;
    }

    public void show() {
        final Dialog dlg = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        Button x = new Button(act);
        x.setText("✕  Fermer");
        x.setAllCaps(false);
        box.addView(x);
        final WebView wv = new WebView(act);
        wv.getSettings().setJavaScriptEnabled(true);
        wv.getSettings().setDomStorageEnabled(true);
        wv.setWebViewClient(new WebViewClient());
        wv.setDownloadListener((url, ua, cd, mime, len) -> grab(url, ua, URLUtil.guessFileName(url, cd, mime)));
        box.addView(wv, new LinearLayout.LayoutParams(-1, 0, 1f));
        dlg.setContentView(box);
        x.setOnClickListener(v -> {
            wv.destroy();
            dlg.dismiss();
        });
        dlg.show();
        wv.loadUrl("https://polyhaven.com/models");
    }

    private void toast(final String s) {
        act.runOnUiThread(() -> Toast.makeText(act, s, Toast.LENGTH_SHORT).show());
    }

    private void grab(final String url, final String ua, final String name) {
        final String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
        final String low = safe.toLowerCase();
        if (!low.endsWith(".zip") && !low.endsWith(".glb") && !low.endsWith(".gltf")) {
            toast("Choisis un téléchargement glTF ou GLB");
            return;
        }
        toast("Téléchargement…");
        new Thread(() -> {
            try {
                File orig = new File(act.getCacheDir(), safe);
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestProperty("User-Agent", ua);
                try (InputStream in = c.getInputStream(); FileOutputStream o = new FileOutputStream(orig)) {
                    copy(in, o);
                }
                File out = new File(dir, safe.replaceAll("\\.[^.]*$", ""));
                out.mkdirs();
                String mime = low.endsWith(".zip") ? "application/zip"
                        : low.endsWith(".glb") ? "model/gltf-binary" : "model/gltf+json";
                PublicStore.mirror(act, orig, "Modeles", mime);
                if (low.endsWith(".zip")) {
                    unzip(orig, out);
                } else {
                    try (java.io.FileInputStream in = new java.io.FileInputStream(orig);
                         FileOutputStream o = new FileOutputStream(new File(out, safe))) {
                        copy(in, o);
                    }
                }
                orig.delete();
                toast("Modèle ajouté");
                act.runOnUiThread(changed);
            } catch (Exception e) {
                toast("Échec du téléchargement");
            }
        }).start();
    }

    private static void copy(InputStream in, java.io.OutputStream o) throws Exception {
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
    }

    private static void unzip(File zip, File out) throws Exception {
        String root = out.getCanonicalPath() + File.separator;
        try (ZipInputStream z = new ZipInputStream(new java.io.FileInputStream(zip))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                File f = new File(out, e.getName());
                if (!f.getCanonicalPath().startsWith(root)) continue;
                if (e.isDirectory()) {
                    f.mkdirs();
                } else {
                    f.getParentFile().mkdirs();
                    try (FileOutputStream o = new FileOutputStream(f)) {
                        copy(z, o);
                    }
                }
            }
        }
    }
}
