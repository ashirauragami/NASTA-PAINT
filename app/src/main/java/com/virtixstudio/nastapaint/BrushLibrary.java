package com.virtixstudio.nastapaint;

import java.util.ArrayList;
import java.util.List;

public class BrushLibrary {
    private static List<Brush> cache;
    private static final String[] SHAPES = {"Rond", "Carré", "Triangle", "Losange", "Hexagone", "Étoile",
            "Cœur", "Fleur", "Feuille", "Tiret", "Anneau", "Croix"};
    private static final String[] VARIANTS = {"Plein", "Doux", "Espacé", "Dispersé", "Aléatoire",
            "Directionnel", "Transparent", "Fin", "Épais"};

    private static int penStart = 0;

    private static Brush pen(String name, float scale, float spacing, float in, float out, float tip) {
        Brush b = new Brush(name, Brush.CIRCLE);
        b.sizeScale = scale; b.spacing = spacing; b.taperIn = in; b.taperOut = out; b.tipMin = tip;
        return b;
    }

    /** Ordre d'affichage : les stylos d'abord, puis le reste (les indices enregistres ne changent pas). */
    public static int[] order() {
        List<Brush> l = all();
        int n = l.size();
        int[] o = new int[n];
        int k = 0;
        for (int i = penStart; i < n; i++) { o[k++] = i; }
        for (int i = 0; i < penStart; i++) { o[k++] = i; }
        return o;
    }

    public static List<Brush> all() {
        if (cache != null) return cache;
        List<Brush> l = new ArrayList<>();

        Brush b = new Brush("Crayon", Brush.CIRCLE);
        b.sizeScale = 0.5f; b.hardness = 0.9f; b.scatter = 0.06f; b.spacing = 0.05f;
        l.add(b);
        b = new Brush("Marqueur", Brush.CIRCLE);
        b.opacity = 0.6f; b.spacing = 0.05f;
        l.add(b);
        b = new Brush("Aquarelle", Brush.CIRCLE);
        b.hardness = 0.2f; b.opacity = 0.35f; b.spacing = 0.06f;
        l.add(b);

        for (int s = 0; s < SHAPES.length; s++) {
            for (int v = 0; v < VARIANTS.length; v++) {
                Brush k = new Brush(SHAPES[s] + " " + VARIANTS[v], s);
                switch (v) {
                    case 0: k.spacing = 0.1f; break;
                    case 1: k.hardness = 0.3f; k.spacing = 0.08f; break;
                    case 2: k.spacing = 1.2f; break;
                    case 3: k.spacing = 0.35f; k.scatter = 0.8f; break;
                    case 4: k.spacing = 0.4f; k.sizeJitter = 0.7f; k.randomAngle = true; break;
                    case 5: k.spacing = 0.5f; k.followStroke = true; break;
                    case 6: k.opacity = 0.35f; k.spacing = 0.1f; break;
                    case 7: k.sizeScale = 0.5f; k.spacing = 0.1f; break;
                    case 8: k.sizeScale = 2f; k.spacing = 0.15f; break;
                }
                l.add(k);
            }
        }
        penStart = l.size();
        l.add(pen("G-pen (manga)", 0.45f, 0.04f, 5f, 9f, 0.1f));
        l.add(pen("Maru-pen (fin)", 0.28f, 0.04f, 3f, 5f, 0.2f));
        l.add(pen("Pinceau encre", 0.9f, 0.04f, 3f, 12f, 0.05f));
        l.add(pen("Mapping pen", 0.18f, 0.04f, 0f, 0f, 1f));
        l.add(pen("Plume calligraphie", 1.1f, 0.03f, 8f, 14f, 0.05f));
        l.add(pen("Cheveux (très fin)", 0.14f, 0.03f, 6f, 16f, 0.02f));
        l.add(pen("Contour épais", 1.8f, 0.04f, 2f, 3f, 0.5f));
        b = pen("Fusain", 1.4f, 0.08f, 0f, 2f, 0.6f); b.hardness = 0.5f; b.opacity = 0.45f; b.scatter = 0.2f; l.add(b);
        b = pen("Spray trame", 2.2f, 0.25f, 0f, 0f, 1f); b.opacity = 0.7f; b.scatter = 1f; l.add(b);
        b = pen("Crayon graphite", 0.5f, 0.06f, 2f, 4f, 0.4f); b.hardness = 0.8f; b.opacity = 0.55f; b.scatter = 0.05f; l.add(b);
        b = pen("Feutre", 0.8f, 0.05f, 0f, 0f, 1f); b.opacity = 0.8f; l.add(b);
        b = pen("Aérographe", 1.6f, 0.05f, 0f, 0f, 1f); b.hardness = 0.1f; b.opacity = 0.25f; l.add(b);
        b = pen("Marqueur", 1.2f, 0.05f, 0f, 0f, 1f); b.opacity = 0.6f; l.add(b);
        b = pen("Pinceau sec", 1.5f, 0.07f, 2f, 6f, 0.3f); b.hardness = 0.6f; b.scatter = 0.3f; b.opacity = 0.7f; l.add(b);
        b = pen("Crayon de couleur", 0.6f, 0.05f, 1f, 3f, 0.5f); b.hardness = 0.7f; b.opacity = 0.5f; b.scatter = 0.1f; l.add(b);
        b = pen("Lavis", 2.0f, 0.04f, 0f, 0f, 1f); b.hardness = 0.05f; b.opacity = 0.2f; l.add(b);
        b = pen("Stylo gel", 0.35f, 0.03f, 1f, 2f, 0.4f); l.add(b);
        b = pen("Poussière", 2.5f, 0.3f, 0f, 0f, 1f); b.scatter = 1f; b.opacity = 0.5f; l.add(b);
        cache = l;
        return l;
    }
}
