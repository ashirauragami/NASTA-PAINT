package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Liens de l'accueil (virtix comics, réseaux, politique, à propos).
 * Ils viennent de links.json sur le dépôt : on les change côté serveur
 * sans republier l'appli. Mis en cache, téléchargé au plus toutes les 6 h (~1 Ko).
 */
public final class Links {

    public static final String REMOTE =
            "https://raw.githubusercontent.com/ashirauragami/NASTA-PAINT/main/links.json";
    public static final String[] KEYS = {
            "comics", "facebook", "instagram", "x", "reddit", "youtube", "privacy", "about"};
    private static final String PREF = "nasta_links";
    private static final long EVERY = 6L * 60L * 60L * 1000L;

    private Links() {
    }

    public static String get(Context c, String key) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(key, "");
    }

    public static void refresh(Context c) {
        final Context app = c.getApplicationContext();
        final SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - sp.getLong("last", 0L) < EVERY) {
            return;
        }
        new Thread(() -> {
            HttpURLConnection con = null;
            try {
                con = (HttpURLConnection) new URL(REMOTE).openConnection();
                con.setConnectTimeout(5000);
                con.setReadTimeout(5000);
                con.setUseCaches(false);
                if (con.getResponseCode() != 200) {
                    return;
                }
                InputStream in = con.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[2048];
                int n;
                while ((n = in.read(buf)) > 0 && out.size() < 16384) {
                    out.write(buf, 0, n);
                }
                in.close();
                JSONObject o = new JSONObject(out.toString("UTF-8"));
                SharedPreferences.Editor e = sp.edit();
                for (String k : KEYS) {
                    e.putString(k, o.optString(k, ""));
                }
                e.putLong("last", System.currentTimeMillis());
                e.apply();
            } catch (Exception ignored) {
                // pas de réseau : on garde le cache
            } finally {
                if (con != null) {
                    con.disconnect();
                }
            }
        }).start();
    }

    /** Ouvre le lien ; s'il est vide, affiche « Bientôt disponible ». */
    public static boolean open(Activity a, String key) {
        String u = get(a, key).trim();
        if (!(u.startsWith("https://") || u.startsWith("http://"))) {
            Toast.makeText(a, "Bientôt disponible", Toast.LENGTH_SHORT).show();
            return false;
        }
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
            return true;
        } catch (Exception ex) {
            Toast.makeText(a, "Aucun navigateur trouvé", Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    public static boolean has(Context c, String key) {
        return get(c, key).trim().startsWith("http");
    }
}
