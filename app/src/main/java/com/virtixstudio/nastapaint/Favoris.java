package com.virtixstudio.nastapaint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.GridLayout;
import java.util.HashSet;
import java.util.function.Consumer;
final class Favoris {
    private static SharedPreferences prefs(Activity a) { return a.getSharedPreferences("favoris", 0); }
    static boolean est(Activity a, String cle, Object id) {
        return prefs(a).getStringSet(cle, new HashSet<String>()).contains(String.valueOf(id));
    }
    static boolean basculer(Activity a, String cle, Object id) {
        HashSet<String> s = new HashSet<>(prefs(a).getStringSet(cle, new HashSet<String>()));
        String v = String.valueOf(id);
        boolean ajoute = !s.remove(v);
        if (ajoute) s.add(v);
        prefs(a).edit().putStringSet(cle, s).apply();
        return ajoute;
    }
    static void grille(Activity a, GridLayout g, String cle) {
        int n = g.getChildCount(), haut = 0;
        View[] vues = new View[n];
        for (int i = 0; i < n; i++) vues[i] = g.getChildAt(i);
        for (int i = 0; i < n; i++) {
            final int id = i;
            View v = vues[i];
            v.setOnLongClickListener(x -> {
                x.setBackgroundColor(basculer(a, cle, id) ? 0xFFFFD54F : 0xFF9E9E9E);
                return true;
            });
            if (est(a, cle, id)) {
                v.setBackgroundColor(0xFFFFD54F);
                g.removeView(v);
                g.addView(v, haut++);
            }
        }
    }
    static void liste(Activity a, String titre, String[] mots, Consumer<String> choix) {
        String[] tri = new String[mots.length], noms = new String[mots.length];
        int n = 0;
        for (String m : mots) if (est(a, "onoma", m)) tri[n++] = m;
        int favs = n;
        for (String m : mots) if (!est(a, "onoma", m)) tri[n++] = m;
        for (int i = 0; i < n; i++) noms[i] = (i < favs ? "★ " : "") + tri[i];
        AlertDialog d = new AlertDialog.Builder(a).setTitle(titre)
                .setItems(noms, (x, i) -> choix.accept(tri[i])).show();
        d.getListView().setOnItemLongClickListener((p, v, i, id) -> {
            basculer(a, "onoma", tri[i]);
            d.dismiss();
            liste(a, titre, mots, choix);
            return true;
        });
    }
}
