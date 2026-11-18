package com.virtixstudio.nastapaint;

import android.graphics.Path;
import android.graphics.Region;

/** Garde les points d'un tracé automatique situés dans (ou hors de) une zone. */
final class ZoneFilter {

    private ZoneFilter() {
    }

    static float[] filter(float[] pts, Path zone, int w, int h, boolean inside) {
        Region reg = new Region();
        reg.setPath(zone, new Region(0, 0, w, h));
        float[] out = new float[pts.length + 4];
        int n = 0;
        int run = -1;
        for (int i = 0; i + 1 < pts.length; i += 2) {
            float x = pts[i];
            float y = pts[i + 1];
            boolean keep = !Float.isNaN(x) && reg.contains(Math.round(x), Math.round(y)) == inside;
            if (keep) {
                if (run < 0) {
                    run = n;
                }
                out[n++] = x;
                out[n++] = y;
            } else if (run >= 0) {
                if (n - run < 4) {
                    n = run;
                } else {
                    out[n++] = Float.NaN;
                    out[n++] = Float.NaN;
                }
                run = -1;
            }
        }
        if (run >= 0) {
            if (n - run < 4) {
                n = run;
            } else {
                out[n++] = Float.NaN;
                out[n++] = Float.NaN;
            }
        }
        return java.util.Arrays.copyOf(out, n);
    }
}
