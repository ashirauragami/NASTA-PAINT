package com.virtixstudio.nastapaint;

import java.util.ArrayList;
import java.util.List;

public class BrushLibrary {
    private static List<Brush> cache;
    private static final String[] SHAPES = {"Rond", "Carré", "Triangle", "Losange", "Hexagone", "Étoile",
            "Cœur", "Fleur", "Feuille", "Tiret", "Anneau", "Croix"};
    private static final String[] VARIANTS = {"Plein", "Doux", "Espacé", "Dispersé", "Aléatoire",
            "Directionnel", "Transparent", "Fin", "Épais"};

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
        cache = l;
        return l;
    }
}
