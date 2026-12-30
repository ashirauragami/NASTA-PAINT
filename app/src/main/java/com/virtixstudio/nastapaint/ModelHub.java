package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.Dialog;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.HashMap;

/** Visionneur 3D réaliste (WebView + Three.js) : lit glTF, GLB, FBX, OBJ, DAE, STL, PLY depuis files/models. */
public class ModelHub {
    private static final String[] EXT = {"glb", "gltf", "fbx", "obj", "dae", "stl", "ply"};
    private final Activity act;
    private final File dir;

    private final java.util.function.Consumer<android.graphics.Bitmap> cb;
    private Runnable onClose;
    public ModelHub onClose(Runnable r) { this.onClose = r; return this; }

    public ModelHub(Activity act) {
        this(act, null);
    }

    public ModelHub(Activity act, java.util.function.Consumer<android.graphics.Bitmap> cb) {
        this.cb = cb;
        this.act = act;
        dir = new File(act.getFilesDir(), "models");
        dir.mkdirs();
        try { for (String n : act.getAssets().list("persos")) { File o = new File(dir, n); if (o.exists()) continue; try (InputStream i = act.getAssets().open("persos/" + n); java.io.OutputStream s = new java.io.FileOutputStream(o)) { byte[] b = new byte[8192]; int r; while ((r = i.read(b)) > 0) s.write(b, 0, r); } } } catch (java.io.IOException ignored) { }
    }

    public void show() {
        show("");
    }

    public void show(final String hash) {
        final Dialog dlg = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        final WebView wv = new WebView(act);
        WebSettings st = wv.getSettings();
        st.setJavaScriptEnabled(true);
        st.setDomStorageEnabled(true);
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return serve(r.getUrl());
            }
        });
        wv.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public String list() {
                return ModelHub.this.list();
            }

            @JavascriptInterface
            public void download() {
                act.runOnUiThread(() -> new ModelBrowser(act, dir,
                        () -> wv.evaluateJavascript("refresh()", null)).show());
            }

            @JavascriptInterface
            public void importer() {
                act.runOnUiThread(() -> act.startActivity(new android.content.Intent(act, ImportModelActivity.class)));
            }

            @JavascriptInterface
            public void envoyer(String data) {
                try {
                    byte[] b = android.util.Base64.decode(data.substring(data.indexOf(',') + 1), android.util.Base64.DEFAULT);
                    final android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length);
                    act.runOnUiThread(() -> {
                        if (cb != null && bmp != null) { cb.accept(bmp); } else { android.widget.Toast.makeText(act, "3D : image vide", android.widget.Toast.LENGTH_LONG).show(); }
                        dlg.dismiss();
                    });
                } catch (Throwable e) { act.runOnUiThread(() -> android.widget.Toast.makeText(act, "3D : " + e, android.widget.Toast.LENGTH_LONG).show()); }
            }

            @JavascriptInterface
            public void close() {
                act.runOnUiThread(dlg::dismiss);
            }
        }, "NASTA");
        dlg.setContentView(wv);
        if (onClose != null) dlg.setOnDismissListener(d -> onClose.run());
        dlg.setOnDismissListener(d -> wv.destroy());
        dlg.show();
        wv.loadUrl("https://nasta.local/viewer/index.html" + hash);
    }

    private String list() {
        org.json.JSONArray a = new org.json.JSONArray();
        walk(dir, "", 0, a);
        return a.toString();
    }

    private void walk(File f, String rel, int depth, org.json.JSONArray a) {
        File[] fs = f.listFiles();
        if (fs == null || depth > 4) return;
        java.util.Arrays.sort(fs);
        for (File x : fs) {
            String r = rel.isEmpty() ? x.getName() : rel + "/" + x.getName();
            if (x.isDirectory()) { walk(x, r, depth + 1, a); continue; }
            String n = x.getName().toLowerCase();
            for (String e : EXT) {
                if (n.endsWith("." + e)) {
                    try { a.put(new org.json.JSONObject().put("name", r).put("path", "/models/" + r)); } catch (Exception ignored) { }
                    break;
                }
            }
        }
    }

    private String find(File f, String rel, int depth) {
        if (f.isFile()) {
            String n = f.getName().toLowerCase();
            for (String e : EXT) if (n.endsWith("." + e)) return rel;
            return null;
        }
        File[] c = f.listFiles();
        if (c == null || depth > 3) return null;
        String best = null;
        for (File x : c) {
            String r = find(x, rel + "/" + x.getName(), depth + 1);
            if (r == null) continue;
            String l = r.toLowerCase();
            if (best == null || l.endsWith(".gltf") || l.endsWith(".glb")) best = r;
        }
        return best;
    }

    private WebResourceResponse serve(Uri u) {
        if (!"nasta.local".equals(u.getHost())) return null;
        String p = u.getPath() == null ? "" : u.getPath();
        try {
            InputStream in;
            if (p.startsWith("/viewer/")) {
                in = act.getAssets().open(p.substring(1));
            } else if (p.startsWith("/models/")) {
                File f = new File(dir, p.substring(8));
                if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)) throw new Exception();
                in = new FileInputStream(f);
            } else {
                throw new Exception();
            }
            String e = p.substring(p.lastIndexOf('.') + 1).toLowerCase();
            String mime = e.equals("html") ? "text/html" : e.equals("js") ? "application/javascript"
                    : e.equals("png") ? "image/png" : (e.equals("jpg") || e.equals("jpeg")) ? "image/jpeg"
                    : e.equals("gltf") ? "model/gltf+json" : "application/octet-stream";
            return new WebResourceResponse(mime, null, in);
        } catch (Exception ex) {
            return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                    new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
        }
    }
}
