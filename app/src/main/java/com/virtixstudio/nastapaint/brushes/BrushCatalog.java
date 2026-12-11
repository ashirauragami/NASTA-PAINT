package com.virtixstudio.nastapaint.brushes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BrushCatalog {
    public static final int TOTAL_BRUSHES = 200;
    private static List<BrushItem> cachedBrushes;

    public static List<BrushItem> getAll() {
        if (cachedBrushes != null) {
            return cachedBrushes;
        }

        List<BrushItem> list = new ArrayList<>(TOTAL_BRUSHES);

        // Pinceaux mis en avant demandés
        list.add(new BrushItem(1, "Tourbillon", "Effets", BrushItem.Kind.TOURBILLON, 28f, 8f, 18f, 220));
        list.add(new BrushItem(2, "Feuilles", "Nature", BrushItem.Kind.FEUILLES, 24f, 18f, 22f, 235));
        list.add(new BrushItem(3, "Poissons", "Aquatique", BrushItem.Kind.POISSONS, 26f, 24f, 20f, 240));
        list.add(new BrushItem(4, "Pluie", "Meteo", BrushItem.Kind.PLUIE, 22f, 10f, 34f, 195));

        BrushItem.Kind[] kinds = BrushItem.Kind.values();
        String[] categories = {
            "Classiques", "Nature", "Aquatique", "Meteo",
            "Effets", "Lumiere", "Textures", "Artistique"
        };

        int id = list.size() + 1;
        while (list.size() < TOTAL_BRUSHES) {
            BrushItem.Kind kind = kinds[(id - 1) % kinds.length];
            String category = categories[(id - 1) % categories.length];
            int variant = ((id - 1) / kinds.length) + 1;
            String label = formatKindName(kind) + " " + variant;

            float size = 10f + ((id * 7) % 36);
            float spacing = 5f + ((id * 11) % 24);
            float spread = 6f + ((id * 13) % 32);
            int alpha = 140 + ((id * 19) % 116);

            list.add(new BrushItem(id, label, category, kind, size, spacing, spread, alpha));
            id++;
        }

        cachedBrushes = Collections.unmodifiableList(list);
        return cachedBrushes;
    }

    private static String formatKindName(BrushItem.Kind kind) {
        String raw = kind.name().toLowerCase();
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }
}
