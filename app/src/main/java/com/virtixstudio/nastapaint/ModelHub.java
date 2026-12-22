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

    public ModelHub(Activity act) {
        this.act = act;
        dir = new File(act.getFilesDir(), "models");
        dir.mkdirs();
        try { for (String n : act.getAssets().list("persos")) { File o = new File(dir, n); if (o.exists()) continue; try (InputStream i = act.getAssets().open("persos/" + n); java.io.OutputStream s = new java.io.FileOutputStream(o)) { byte[] b = new byte[8192]; int r; while ((r = i.read(b)) > 0) s.write(b, 0, r); } } } catch (java.io.IOException ignored) { }
    }

    public void show() {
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
            public void close() {
                act.runOnUiThread(dlg::dismiss);
            }
        }, "NASTA");
        dlg.setContentView(wv);
        dlg.setOnDismissListener(d -> wv.destroy());
        dlg.show();
        wv.loadUrl("https://nasta.local/viewer/index.html");
    }

    private String list() {
        org.json.JSONArray a = new org.json.JSONArray();
        File[] fs = dir.listFiles();
        if (fs != null) {
            for (File f : fs) {
                String m = find(f, f.getName(), 0);
                if (m == null) continue;
                try {
                    a.put(new org.json.JSONObject().put("name", f.getName()).put("path", "/models/" + m));
                } catch (Exception ignored) {
                }
            }
        }
        return a.toString();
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
