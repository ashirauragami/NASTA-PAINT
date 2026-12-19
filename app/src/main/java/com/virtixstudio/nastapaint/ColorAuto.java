package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Colorie les zones fermées d'un trait avec les couleurs d'une image de référence. */
final class ColorAuto {

    static Bitmap color(Bitmap art, Bitmap ref) {
        int pw = art.getWidth();
        int ph = art.getHeight();
        float k = Math.min(1f, 1600f / Math.max(pw, ph));
        int w = Math.max(1, Math.round(pw * k));
        int h = Math.max(1, Math.round(ph * k));

        int[] line = new int[w * h];
        Bitmap small = Bitmap.createScaledBitmap(art, w, h, true);
        small.getPixels(line, 0, w, 0, 0, w, h);

        Bitmap page = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        float s = Math.min((float) w / ref.getWidth(), (float) h / ref.getHeight());
        float rw = ref.getWidth() * s;
        float rh = ref.getHeight() * s;
        float left = (w - rw) / 2f;
        float top = (h - rh) / 2f;
        new Canvas(page).drawBitmap(ref, null, new RectF(left, top, left + rw, top + rh),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] src = new int[w * h];
        page.getPixels(src, 0, w, 0, 0, w, h);

        boolean[] seen = new boolean[w * h];
        for (int i = 0; i < seen.length; i++) {
            int c = line[i];
            int lum = (((c >> 16) & 255) * 3 + ((c >> 8) & 255) * 6 + (c & 255)) / 10;
            seen[i] = lum < 160;
        }

        int[] out = new int[w * h];
        int[] queue = new int[w * h];
        int[] num = new int[4096];
        int[] sr = new int[4096];
        int[] sg = new int[4096];
        int[] sb = new int[4096];
        for (int start = 0; start < seen.length; start++) {
            if (seen[start]) {
                continue;
            }
            seen[start] = true;
            queue[0] = start;
            int head = 0;
            int tail = 1;
            while (head < tail) {
                int i = queue[head++];
                int x = i % w;
                if (x > 0 && !seen[i - 1]) {
                    seen[i - 1] = true;
                    queue[tail++] = i - 1;
                }
                if (x < w - 1 && !seen[i + 1]) {
                    seen[i + 1] = true;
                    queue[tail++] = i + 1;
                }
                if (i >= w && !seen[i - w]) {
                    seen[i - w] = true;
                    queue[tail++] = i - w;
                }
                if (i < w * (h - 1) && !seen[i + w]) {
                    seen[i + w] = true;
                    queue[tail++] = i + w;
                }
            }
            int best = -1;
            for (int j = 0; j < tail; j++) {
                int c = src[queue[j]];
                if ((c >>> 24) < 128) {
                    continue;
                }
                int r = (c >> 16) & 255;
                int g = (c >> 8) & 255;
                int b = c & 255;
                int key = (r >> 4) << 8 | (g >> 4) << 4 | (b >> 4);
                num[key]++;
                sr[key] += r;
                sg[key] += g;
                sb[key] += b;
                if (best < 0 || num[key] > num[best]) {
                    best = key;
                }
            }
            if (best < 0) {
                continue;
            }
            int fill = 0xFF000000 | (sr[best] / num[best]) << 16
                    | (sg[best] / num[best]) << 8 | (sb[best] / num[best]);
            for (int j = 0; j < tail; j++) {
                out[queue[j]] = fill;
                int c = src[queue[j]];
                int key = ((c >> 20) & 15) << 8 | ((c >> 12) & 15) << 4 | ((c >> 4) & 15);
                num[key] = 0;
                sr[key] = 0;
                sg[key] = 0;
                sb[key] = 0;
            }
        }
        Bitmap res = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
        return Bitmap.createScaledBitmap(res, pw, ph, false);
    }
}
