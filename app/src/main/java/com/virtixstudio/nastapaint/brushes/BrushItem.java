package com.virtixstudio.nastapaint.brushes;

public class BrushItem {
    public enum Kind {
        TOURBILLON,
        FEUILLES,
        POISSONS,
        PLUIE,
        ETOILES,
        BULLES,
        HERBE,
        NEIGE,
        FLAMMES,
        CALLIGRAPHIE,
        AEROGRAPHE,
        NEON,
        POINTILLES,
        GEOMETRIE,
        CLASSIQUE
    }

    public final int id;
    public final String name;
    public final String category;
    public final Kind kind;
    public final float size;
    public final float spacing;
    public final float spread;
    public final int alpha;

    public BrushItem(int id, String name, String category, Kind kind,
                     float size, float spacing, float spread, int alpha) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.kind = kind;
        this.size = size;
        this.spacing = spacing;
        this.spread = spread;
        this.alpha = alpha;
    }
}
