package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Navigateur intégré : recherche Google de polices gratuites, les téléchargements (.ttf .otf .zip) vont directement dans le dossier des polices. */
public class FontBrowser {
    private final Activity act;
    private final File dir;
    private final Runnable changed;
    private final Runnable closed;

    public FontBrowser(Activity act, File dir, Runnable changed, Runnable closed) {
        this.act = act;
        this.dir = dir;
        this.changed = changed;
        this.closed = closed;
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
        wv.setDownloadListener((url, ua, cd, mime, len) -> grab(wv, url, ua, URLUtil.guessFileName(url, cd, mime)));
        box.addView(wv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        dlg.setContentView(box);
        x.setOnClickListener(v -> dlg.dismiss());
        dlg.setOnKeyListener((d, code, e) -> {
            if (code == KeyEvent.KEYCODE_BACK && e.getAction() == KeyEvent.ACTION_UP) {
                if (wv.canGoBack()) {
                    wv.goBack();
                } else {
                    dlg.dismiss();
                }
                return true;
            }
            return false;
        });
        dlg.setOnDismissListener(d -> {
            wv.destroy();
            closed.run();
        });
        wv.loadUrl("https://www.google.com/search?q=free+fonts+download+ttf");
        dlg.show();
    }

    private void toast(String s) {
        act.runOnUiThread(() -> Toast.makeText(act, s, Toast.LENGTH_SHORT).show());
    }

    private void grab(WebView wv, String url, String ua, String name) {
        String low = (name + " " + url).toLowerCase();
        final boolean zip = low.contains(".zip");
        if (!zip && !low.contains(".ttf") && !low.contains(".otf")) {
            toast("Ce n'est pas une police (.ttf, .otf ou .zip)");
            return;
        }
        final String fname = name.toLowerCase().endsWith(".ttf") || name.toLowerCase().endsWith(".otf") || zip
                ? name : name.replaceAll("\\.[^.]*$", "") + (low.contains(".otf") ? ".otf" : ".ttf");
        final String ref = wv.getUrl();
        toast("Téléchargement...");
        new Thread(() -> {
            int n = 0;
            File tmp = new File(act.getCacheDir(), "dl.tmp");
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(60000);
                c.setRequestProperty("User-Agent", ua);
                String ck = CookieManager.getInstance().getCookie(url);
                if (ck != null) {
                    c.setRequestProperty("Cookie", ck);
                }
                if (ref != null) {
                    c.setRequestProperty("Referer", ref);
                }
                try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] b = new byte[16384];
                    int r;
                    while ((r = in.read(b)) > 0) {
                        out.write(b, 0, r);
                    }
                }
                if (zip) {
                    try (ZipInputStream z = new ZipInputStream(new FileInputStream(tmp))) {
                        ZipEntry e;
                        while ((e = z.getNextEntry()) != null) {
                            String en = new File(e.getName()).getName();
                            String el = en.toLowerCase();
                            if (!e.isDirectory() && (el.endsWith(".ttf") || el.endsWith(".otf")) && save(z, en)) {
                                n++;
                            }
                        }
                    }
                } else {
                    try (FileInputStream in = new FileInputStream(tmp)) {
                        if (save(in, fname)) {
                            n++;
                        }
                    }
                }
            } catch (Exception e) {
                // réseau ou fichier illisible : n reste à sa valeur
            }
            tmp.delete();
            final int res = n;
            act.runOnUiThread(() -> {
                if (res > 0) {
                    Toast.makeText(act, "Police ajoutée (" + res + ")", Toast.LENGTH_SHORT).show();
                    changed.run();
                } else {
                    Toast.makeText(act, "Aucune police valide dans ce fichier", Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }

    private boolean save(InputStream in, String name) throws Exception {
        File dst = new File(dir, name.replaceAll("[^A-Za-z0-9._-]", "_"));
        File t = new File(dir, dst.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(t)) {
            byte[] b = new byte[16384];
            int r;
            while ((r = in.read(b)) > 0) {
                out.write(b, 0, r);
            }
        }
        try {
            Typeface.createFromFile(t);
            dst.delete();
            if (t.renameTo(dst)) {
                PublicStore.mirror(act, dst, "Polices", "font/ttf");
                return true;
            }
        } catch (RuntimeException e) {
            // police illisible
        }
        t.delete();
        return false;
    }
}
