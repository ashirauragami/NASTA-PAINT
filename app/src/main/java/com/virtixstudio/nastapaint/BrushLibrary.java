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

    private static final String[] XSHAPES = {"Tourbillon", "Poisson", "Pluie", "Hachure", "Hachure croisée",
            "Feuille pointue", "Goutte", "Flocon", "Vague", "Étincelle", "Bulle", "Herbe", "Nuage", "Lune",
            "Oiseau", "Plume", "Écaille", "Points", "Zigzag", "Fourrure", "Érable", "Pétale"};
    private static final String[] XVARS = {"Ligne", "Dense", "Éparpillé", "Aléatoire", "Petit", "Grand",
            "Doux", "Pâle"};

    private static Brush ext(String name, int shape, float scale, float spacing, float scatter,
                             float jitter, boolean rand, boolean follow, float opacity, float hardness) {
        Brush b = new Brush(name, shape);
        b.sizeScale = scale; b.spacing = spacing; b.scatter = scatter; b.sizeJitter = jitter;
        b.randomAngle = rand; b.followStroke = follow; b.opacity = opacity; b.hardness = hardness;
        return b;
    }

    /** 200 pinceaux ajoutés à la fin : 22 formes x 8 variantes + 24 pinceaux spéciaux. */
    private static void addExtra(List<Brush> l) {
        for (int s = 0; s < XSHAPES.length; s++) {
            int sh = 12 + s;
            for (int v = 0; v < XVARS.length; v++) {
                String n = XSHAPES[s] + " " + XVARS[v];
                switch (v) {
                    case 0: l.add(ext(n, sh, 1f, 0.55f, 0f, 0f, false, true, 1f, 1f)); break;
                    case 1: l.add(ext(n, sh, 1f, 0.25f, 0f, 0f, false, true, 1f, 1f)); break;
                    case 2: l.add(ext(n, sh, 1f, 0.5f, 0.9f, 0.5f, true, false, 1f, 1f)); break;
                    case 3: l.add(ext(n, sh, 1f, 0.6f, 0f, 0.6f, true, false, 1f, 1f)); break;
                    case 4: l.add(ext(n, sh, 0.5f, 0.4f, 0f, 0f, false, true, 1f, 1f)); break;
                    case 5: l.add(ext(n, sh, 1.8f, 0.8f, 0f, 0f, true, false, 1f, 1f)); break;
                    case 6: l.add(ext(n, sh, 1f, 0.4f, 0f, 0f, false, true, 0.6f, 0.3f)); break;
                    default: l.add(ext(n, sh, 1f, 0.45f, 0f, 0f, true, false, 0.35f, 1f)); break;
                }
            }
        }
        l.add(ext("Hachures fines", Brush.HATCH, 0.6f, 0.5f, 0f, 0f, false, false, 1f, 1f));
        l.add(ext("Hachures serrées", Brush.HATCH, 0.8f, 0.22f, 0f, 0f, false, false, 1f, 1f));
        l.add(ext("Hachures croisées", Brush.CROSSHATCH, 0.9f, 0.35f, 0f, 0f, false, false, 1f, 1f));
        l.add(ext("Hachures diagonales", Brush.HATCH, 1.4f, 0.9f, 0f, 0f, false, false, 1f, 1f));
        l.add(ext("Hachures courbes", Brush.WAVE, 1f, 0.6f, 0f, 0f, false, true, 1f, 1f));
        l.add(ext("Hachures manga", Brush.HATCH, 1.1f, 0.3f, 0.15f, 0f, false, false, 0.85f, 1f));
        l.add(ext("Hachures aléatoires", Brush.HATCH, 1f, 0.35f, 0f, 0.4f, true, false, 1f, 1f));
        l.add(ext("Hachures crayon", Brush.HATCH, 0.9f, 0.25f, 0f, 0f, false, false, 0.5f, 0.8f));
        l.add(ext("Tourbillon vent", Brush.SWIRL, 1.5f, 0.7f, 0f, 0f, false, true, 1f, 1f));
        l.add(ext("Tourbillon géant", Brush.SWIRL, 3f, 1.1f, 0f, 0f, true, false, 1f, 1f));
        l.add(ext("Pluie fine", Brush.RAIN, 1.2f, 0.35f, 1f, 0.4f, false, false, 0.7f, 1f));
        l.add(ext("Pluie forte", Brush.RAIN, 1.8f, 0.18f, 1.1f, 0f, false, false, 0.8f, 1f));
        l.add(ext("Averse diagonale", Brush.RAIN, 2.2f, 0.25f, 1.2f, 0.3f, false, false, 0.9f, 1f));
        l.add(ext("Feuilles tombantes", Brush.LEAF2, 1.4f, 0.6f, 0.7f, 0.5f, true, false, 1f, 1f));
        l.add(ext("Pluie de feuilles", Brush.MAPLE, 1.2f, 0.45f, 1f, 0.5f, true, false, 1f, 1f));
        l.add(ext("Feuillage dense", Brush.LEAF2, 1f, 0.2f, 0.5f, 0.4f, true, false, 1f, 1f));
        l.add(ext("Banc de poissons", Brush.FISH, 1f, 0.7f, 0.6f, 0.3f, false, true, 1f, 1f));
        l.add(ext("Poissons dispersés", Brush.FISH, 1.6f, 1f, 1f, 0.5f, true, false, 1f, 1f));
        l.add(ext("Neige qui tombe", Brush.SNOW, 0.9f, 0.5f, 1f, 0.6f, true, false, 1f, 1f));
        l.add(ext("Herbe", Brush.GRASS, 1.4f, 0.3f, 0.4f, 0.4f, false, false, 1f, 1f));
        l.add(ext("Nuages", Brush.CLOUD, 2.4f, 0.6f, 0f, 0.3f, false, false, 0.8f, 1f));
        l.add(ext("Bulles", Brush.BUBBLE, 1.2f, 0.55f, 0.8f, 0.6f, false, false, 0.8f, 1f));
        l.add(ext("Étincelles", Brush.SPARK, 1.1f, 0.35f, 1f, 0.6f, true, false, 1f, 1f));
        l.add(ext("Fourrure", Brush.FUR, 1.2f, 0.2f, 0.5f, 0.3f, false, true, 1f, 1f));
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
        addExtra(l);
        Brush px = new Brush("Pixel art", Brush.SQUARE); px.pixel = true; l.add(px);
        // Styles ibisPaint (a la fin de la liste : les indices enregistres ne bougent pas)
        l.add(pen("Nasta · Stylo plume", 0.4f, 0.03f, 4f, 7f, 0.12f));
        l.add(pen("Nasta · Feutre fin", 0.3f, 0.04f, 0f, 0f, 1f));
        l.add(pen("Nasta · Stylo digital", 0.5f, 0.03f, 1f, 2f, 0.5f));
        b = pen("Nasta · Stylo gel", 0.35f, 0.03f, 1f, 2f, 0.4f); b.opacity = 0.95f; l.add(b);
        b = pen("Nasta · Aérographe doux", 1.8f, 0.05f, 0f, 0f, 1f); b.hardness = 0.05f; b.opacity = 0.2f; l.add(b);
        b = pen("Nasta · Pinceau rond", 1.0f, 0.04f, 2f, 5f, 0.3f); b.hardness = 0.7f; l.add(b);
        b = pen("Nasta · Pinceau plat", 1.3f, 0.05f, 0f, 0f, 1f); b.hardness = 0.8f; b.opacity = 0.9f; l.add(b);
        b = pen("Nasta · Pinceau éventail", 1.6f, 0.08f, 0f, 3f, 0.4f); b.hardness = 0.5f; b.scatter = 0.6f; b.opacity = 0.6f; l.add(b);
        b = pen("Nasta · Crayon HB", 0.4f, 0.05f, 1f, 3f, 0.4f); b.hardness = 0.8f; b.opacity = 0.6f; b.scatter = 0.05f; l.add(b);
        b = pen("Nasta · Crayon 6B", 0.7f, 0.05f, 1f, 3f, 0.4f); b.hardness = 0.6f; b.opacity = 0.75f; b.scatter = 0.12f; l.add(b);
        b = pen("Nasta · Pastel", 1.5f, 0.07f, 0f, 2f, 0.6f); b.hardness = 0.5f; b.opacity = 0.55f; b.scatter = 0.35f; l.add(b);
        b = pen("Nasta · Craie", 1.7f, 0.09f, 0f, 2f, 0.6f); b.hardness = 0.4f; b.opacity = 0.5f; b.scatter = 0.5f; l.add(b);
        b = pen("Nasta · Aquarelle", 1.9f, 0.04f, 0f, 0f, 1f); b.hardness = 0.15f; b.opacity = 0.3f; l.add(b);
        b = pen("Nasta · Huile", 1.6f, 0.05f, 0f, 4f, 0.5f); b.hardness = 0.65f; b.opacity = 0.9f; b.scatter = 0.1f; l.add(b);
        b = pen("Nasta · Acrylique", 1.3f, 0.05f, 1f, 3f, 0.5f); b.hardness = 0.85f; b.opacity = 0.95f; l.add(b);
        b = pen("Nasta · Marqueur", 1.2f, 0.05f, 0f, 0f, 1f); b.opacity = 0.55f; l.add(b);
        for (int c : new int[]{1, 2, 4, 8}) {
            Brush pxf = new Brush("Pixel · " + c + " px", Brush.SQUARE);
            pxf.pixel = true; pxf.pixelCell = c; l.add(pxf);
        }
        for (int ti = 0; ti < ExtraTools.toneCount(); ti++) { if (!ExtraTools.toneUsable(ti)) { continue; } Brush tb = pen("Trame · " + ExtraTools.toneName(ti), 1f, 0.06f, 0f, 0f, 1f); tb.hardness = 1f; tb.tone = ti; l.add(tb); }
        cache = l;
        return l;
    }
}
