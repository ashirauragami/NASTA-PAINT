package com.virtixstudio.nastapaint;

import java.util.ArrayList;
import java.util.List;

/** Format d'une page ou d'une toile, exprimé en pixels. */
public class PageFormat {

    public static final int DPI = 150;
    public static final int MIN_SIDE = 200;
    public static final int MAX_SIDE = 3000;
    public static final long MAX_PIXELS = 9000000L;

    public static final int OK = 0;
    public static final int ERR_RANGE = 1;
    public static final int ERR_TOO_BIG = 2;

    public final String label;
    public final int width;
    public final int height;
    public final boolean custom;

    public PageFormat(String label, int width, int height, boolean custom) {
        this.label = label;
        this.width = width;
        this.height = height;
        this.custom = custom;
    }

    private static int mm(int millimeters) {
        return Math.round(millimeters / 25.4f * DPI);
    }

    public static List<PageFormat> mangaFormats() {
        List<PageFormat> list = new ArrayList<>();
        list.add(new PageFormat("B5 – 182 × 257 mm (magazine)", mm(182), mm(257), false));
        list.add(new PageFormat("B4 – 257 × 364 mm (planche)", mm(257), mm(364), false));
        list.add(new PageFormat("A4 – 210 × 297 mm", mm(210), mm(297), false));
        list.add(new PageFormat("A5 – 148 × 210 mm", mm(148), mm(210), false));
        list.add(new PageFormat("Tankōbon – 127 × 188 mm", mm(127), mm(188), false));
        list.add(new PageFormat("Personnalisé…", 0, 0, true));
        return list;
    }

    public static List<PageFormat> illustrationFormats() {
        List<PageFormat> list = new ArrayList<>();
        list.add(new PageFormat("Carré – 1500 × 1500 px", 1500, 1500, false));
        list.add(new PageFormat("Portrait A4 – 1240 × 1754 px", 1240, 1754, false));
        list.add(new PageFormat("Paysage A4 – 1754 × 1240 px", 1754, 1240, false));
        list.add(new PageFormat("Écran – 1080 × 1920 px", 1080, 1920, false));
        list.add(new PageFormat("HD – 1440 × 3200 px", 1440, 3200, false));
        list.add(new PageFormat("1:1 2K – 2048 × 2048 px", 2048, 2048, false));
        list.add(new PageFormat("3:4 2K – 1536 × 2048 px", 1536, 2048, false));
        list.add(new PageFormat("Bannière – 1500 × 500 px", 1500, 500, false));
        list.add(new PageFormat("Vertical webtoon – 690 × 4096 px", 690, 4096, false));
        list.add(new PageFormat("Personnalisé…", 0, 0, true));
        return list;
    }

    /** Retourne OK, ERR_RANGE ou ERR_TOO_BIG. */
    public static int validateSize(int w, int h) {
        if (w < MIN_SIDE || h < MIN_SIDE || w > MAX_SIDE || h > MAX_SIDE) {
            return ERR_RANGE;
        }
        if ((long) w * (long) h > MAX_PIXELS) {
            return ERR_TOO_BIG;
        }
        return OK;
    }

    @Override
    public String toString() {
        return label;
    }
}
