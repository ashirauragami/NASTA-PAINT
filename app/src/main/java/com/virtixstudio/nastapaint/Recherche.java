package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.GridView;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Barre de recherche des bibliothèques (mannequins, bulles). */
final class Recherche {
    private static final String[] FORMES = {"ovale", "arrondie", "rectangle", "capsule", "ronde",
            "nuage pensée", "nuage", "nuage pensée", "nuage", "explosion", "cri", "explosion pointue",
            "éclat cri", "octogone", "hexagone", "losange", "ovale", "arrondie", "nuage festonné", "biseautée"};
    private static final String[] QUEUES = {"bas gauche", "bas droite", "haut gauche", "haut droite",
            "sans queue"};

    private Recherche() {
    }

    static String bulle(int idx) {
        String queue = QUEUES[idx % 5];
        if (idx < 100) {
            return FORMES[idx / 5] + " " + queue;
        }
        return "spéciale style " + ((idx - 100) / 20 % 10 + 1) + " " + queue;
    }

    private static boolean contient(String nom, String texte) {
        String n = nom.toLowerCase(Locale.FRENCH);
        for (String mot : texte.toLowerCase(Locale.FRENCH).trim().split("\\s+")) {
            if (!n.contains(mot)) {
                return false;
            }
        }
        return true;
    }

    private static View entete(Activity a, View contenu, String aide, Consumer<String> filtre) {
        EditText champ = new EditText(a);
        champ.setSingleLine(true);
        champ.setHint(aide);
        champ.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int f) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                filtre.accept(s.toString());
            }
        });
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(champ);
        box.addView(contenu);
        return box;
    }

    static View grille(Activity a, GridLayout grille, View contenu, String aide) {
        List<View> tous = new ArrayList<>();
        for (int i = 0; i < grille.getChildCount(); i++) {
            tous.add(grille.getChildAt(i));
        }
        return entete(a, contenu, aide, texte -> {
            grille.removeAllViews();
            for (View v : tous) {
                if (contient((String) v.getTag(), texte)) {
                    grille.addView(v);
                }
            }
        });
    }

    static View poses(Activity a, GridView gv, List<String> noms, List<Integer> vus) {
        return entete(a, gv, "Chercher une pose (nom ou numéro)", texte -> {
            vus.clear();
            for (int i = 0; i < noms.size(); i++) {
                if (contient(noms.get(i) + " " + (i + 1), texte)) {
                    vus.add(i);
                }
            }
            ((BaseAdapter) gv.getAdapter()).notifyDataSetChanged();
        });
    }
}
