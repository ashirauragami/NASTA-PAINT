package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Polices gratuites (Google Fonts, licence OFL) : recherche en direct et téléchargement dans le dossier des polices de l'appli. */
public class FontStore {
    private static List<String> index;
    private final Activity act;
    private final File dir;
    private final Runnable changed;
    private final Runnable closed;

    public FontStore(Activity act, File dir, Runnable changed, Runnable closed) {
        this.act = act;
        this.dir = dir;
        this.changed = changed;
        this.closed = closed;
    }

    private static String get(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "NASTA-Paint");
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream()) {
            byte[] b = new byte[16384];
            int r;
            while ((r = in.read(b)) > 0) {
                o.write(b, 0, r);
            }
            return o.toString("UTF-8");
        }
    }

    public void show() {
        int p = (int) (12 * act.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p, p, p, p);
        final EditText q = new EditText(act);
        q.setHint("Chercher une police (ex : bangers)");
        q.setSingleLine(true);
        final TextView st = new TextView(act);
        st.setText("Chargement de la liste...");
        final ArrayAdapter<String> ad = new ArrayAdapter<>(act, android.R.layout.simple_list_item_1, new ArrayList<String>());
        ListView lv = new ListView(act);
        lv.setAdapter(ad);
        box.addView(q);
        box.addView(st);
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (act.getResources().getDisplayMetrics().heightPixels * 0.5f)));
        final Runnable filter = () -> {
            String s = q.getText().toString().trim().toLowerCase().replace(" ", "");
            ad.clear();
            if (index != null) {
                int n = 0;
                for (String f : index) {
                    if (s.isEmpty() || f.contains(s)) {
                        ad.add(f);
                        if (++n >= 80) {
                            break;
                        }
                    }
                }
            }
            ad.notifyDataSetChanged();
        };
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { filter.run(); }
        });
        lv.setOnItemClickListener((pa, v, pos, id) -> download(ad.getItem(pos), st));
        final String ready = " polices gratuites : tape pour chercher, touche pour télécharger";
        if (index == null) {
            new Thread(() -> {
                String m;
                try {
                    JSONArray t = new JSONObject(get("https://api.github.com/repos/google/fonts/git/trees/main:ofl")).getJSONArray("tree");
                    List<String> l = new ArrayList<>();
                    for (int i = 0; i < t.length(); i++) {
                        JSONObject o = t.getJSONObject(i);
                        if ("tree".equals(o.optString("type"))) {
                            l.add(o.getString("path"));
                        }
                    }
                    index = l;
                    m = l.size() + ready;
                } catch (Exception e) {
                    m = "Impossible de charger la liste (connexion ?)";
                }
                final String fm = m;
                act.runOnUiThread(() -> {
                    st.setText(fm);
                    filter.run();
                });
            }).start();
        } else {
            st.setText(index.size() + ready);
            filter.run();
        }
        new AlertDialog.Builder(act).setTitle("Polices gratuites").setView(box)
                .setNegativeButton("Fermer", (dg, w) -> closed.run())
                .setOnCancelListener(dg -> closed.run())
                .show();
    }

    private void download(final String fam, final TextView st) {
        st.setText("Téléchargement de " + fam + "...");
        new Thread(() -> {
            int ok = 0;
            try {
                JSONArray fs = new JSONArray(get("https://api.github.com/repos/google/fonts/contents/ofl/" + fam));
                for (int i = 0; i < fs.length() && ok < 6; i++) {
                    JSONObject o = fs.getJSONObject(i);
                    String n = o.optString("name");
                    String u = o.optString("download_url", "");
                    if (!n.toLowerCase().endsWith(".ttf") || u.isEmpty() || "null".equals(u)) {
                        continue;
                    }
                    File dst = new File(dir, n.replaceAll("[^A-Za-z0-9._-]", "_"));
                    File tmp = new File(dir, dst.getName() + ".tmp");
                    HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                        byte[] b = new byte[16384];
                        int r;
                        while ((r = in.read(b)) > 0) {
                            out.write(b, 0, r);
                        }
                    }
                    try {
                        Typeface.createFromFile(tmp);
                        dst.delete();
                        if (tmp.renameTo(dst)) {
                            ok++;
                        } else {
                            tmp.delete();
                        }
                    } catch (RuntimeException e) {
                        tmp.delete();
                    }
                }
            } catch (Exception e) {
                // échec réseau : on garde ce qui a déjà été téléchargé
            }
            final int res = ok;
            act.runOnUiThread(() -> {
                if (res > 0) {
                    st.setText(fam + " : " + res + " fichier(s) ajouté(s)");
                    changed.run();
                } else {
                    st.setText("Échec du téléchargement de " + fam);
                }
            });
        }).start();
    }
}
