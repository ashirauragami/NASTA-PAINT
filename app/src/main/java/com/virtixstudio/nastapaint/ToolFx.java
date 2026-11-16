package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

import java.nio.ByteBuffer;

/**
 * Effets pixel des outils Flou, Estompe et Remplissage.
 * Chaque fonction est déterministe : l'historique (annuler / rétablir) les rejoue à l'identique.
 * pts = tableau x,y,x,y... en coordonnées de la page, n = nombre de valeurs utilisées.
 */
final class ToolFx {

    private static final int FILL_TOLERANCE = 32;

    private ToolFx() {
    }

    // ------------------------------------------------------------------
    // Flou
    // ------------------------------------------------------------------

    static void blur(Bitmap bmp, float[] pts, int n, float width) {
        if (bmp == null || bmp.isRecycled() || n < 2) {
            return;
        }
        float radius = Math.max(4f, width);
        int k = Math.max(1, Math.min(10, Math.round(radius / 6f)));
        int[] box = bounds(pts, n, radius + k + 1f, bmp.getWidth(), bmp.getHeight());
        if (box == null) {
            return;
        }
        int x0 = box[0];
        int y0 = box[1];
        int w = box[2] - box[0];
        int h = box[3] - box[1];
        try {
            byte[] mask = makeMask(pts, n, radius, x0, y0, w, h);
            int[] px = new int[w * h];
            bmp.getPixels(px, 0, w, x0, y0, w, h);
            int[] res = blurPixels(px, mask, w, h, k);
            bmp.setPixels(res, 0, w, x0, y0, w, h);
        } catch (OutOfMemoryError e) {
            // Image trop grande pour cet appareil : l'effet est ignoré.
        }
    }

    /** Mélange chaque pixel avec sa version floutée, selon le masque (0..255). */
    static int[] blurPixels(int[] px, byte[] mask, int w, int h, int k) {
        int total = w * h;
        int[] res = new int[total];
        int[] ch = new int[total];
        int[] tmp = new int[total];
        byte[] aBlur = new byte[total];

        for (int i = 0; i < total; i++) {
            ch[i] = px[i] >>> 24;
        }
        boxBlur(ch, tmp, w, h, k);
        boxBlur(ch, tmp, w, h, k);
        for (int i = 0; i < total; i++) {
            int m = mask[i] & 0xFF;
            int a0 = px[i] >>> 24;
            int ab = ch[i];
            aBlur[i] = (byte) ab;
            int aR = a0 + (ab - a0) * m / 255;
            res[i] = aR << 24;
        }

        int[] shifts = {16, 8, 0};
        for (int s = 0; s < shifts.length; s++) {
            int shift = shifts[s];
            for (int i = 0; i < total; i++) {
                int a0 = px[i] >>> 24;
                int c = (px[i] >> shift) & 255;
                ch[i] = (c * a0 + 127) / 255;
            }
            boxBlur(ch, tmp, w, h, k);
            boxBlur(ch, tmp, w, h, k);
            for (int i = 0; i < total; i++) {
                int m = mask[i] & 0xFF;
                int orig = (px[i] >> shift) & 255;
                if (m == 0) {
                    res[i] |= orig << shift;
                    continue;
                }
                int a0 = px[i] >>> 24;
                int aR = res[i] >>> 24;
                int c0 = (orig * a0 + 127) / 255;
                int cR = c0 + (ch[i] - c0) * m / 255;
                int out = aR == 0 ? 0 : Math.min(255, (cR * 255 + aR / 2) / aR);
                res[i] |= out << shift;
            }
        }
        return res;
    }

    /** Flou "boîte" (moyenne glissante) horizontal puis vertical, bords répétés. */
    static void boxBlur(int[] data, int[] tmp, int w, int h, int k) {
        int div = 2 * k + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int sum = 0;
            for (int i = -k; i <= k; i++) {
                sum += data[row + Math.max(0, Math.min(w - 1, i))];
            }
            for (int x = 0; x < w; x++) {
                tmp[row + x] = sum / div;
                sum += data[row + Math.min(w - 1, x + k + 1)] - data[row + Math.max(0, x - k)];
            }
        }
        for (int x = 0; x < w; x++) {
            int sum = 0;
            for (int i = -k; i <= k; i++) {
                sum += tmp[Math.max(0, Math.min(h - 1, i)) * w + x];
            }
            for (int y = 0; y < h; y++) {
                data[y * w + x] = sum / div;
                sum += tmp[Math.min(h - 1, y + k + 1) * w + x] - tmp[Math.max(0, y - k) * w + x];
            }
        }
    }

    // ------------------------------------------------------------------
    // Estompe
    // ------------------------------------------------------------------

    static void smudge(Bitmap bmp, float[] pts, int n, float width) {
        if (bmp == null || bmp.isRecycled() || n < 4) {
            return;
        }
        float radius = Math.max(4f, width);
        int[] box = bounds(pts, n, radius + 2f, bmp.getWidth(), bmp.getHeight());
        if (box == null) {
            return;
        }
        int x0 = box[0];
        int y0 = box[1];
        int w = box[2] - box[0];
        int h = box[3] - box[1];
        try {
            int[] px = new int[w * h];
            bmp.getPixels(px, 0, w, x0, y0, w, h);
            smudgePixels(px, w, h, pts, n, x0, y0, radius);
            bmp.setPixels(px, 0, w, x0, y0, w, h);
        } catch (OutOfMemoryError e) {
            // Image trop grande pour cet appareil : l'effet est ignoré.
        }
    }

    /**
     * Traîne la couleur le long du trait : un "pinceau" porte de la matière qui se mélange
     * à chaque pas avec ce qu'il rencontre, puis se vide peu à peu.
     */
    static void smudgePixels(int[] px, int w, int h, float[] pts, int n,
                             float offX, float offY, float radius) {
        int ri = (int) Math.ceil(radius);
        int d = 2 * ri + 1;
        int[] weight = new int[d * d];
        for (int oy = -ri; oy <= ri; oy++) {
            for (int ox = -ri; ox <= ri; ox++) {
                double dist = Math.sqrt((double) ox * ox + (double) oy * oy);
                if (dist < radius) {
                    weight[(oy + ri) * d + (ox + ri)] = (int) (205.0 * (1.0 - dist / radius));
                }
            }
        }

        for (int i = 0; i < px.length; i++) {
            px[i] = premul(px[i]);
        }

        float lx = pts[0] - offX;
        float ly = pts[1] - offY;
        int[] carry = new int[d * d];
        int cx = Math.round(lx);
        int cy = Math.round(ly);
        for (int oy = -ri; oy <= ri; oy++) {
            for (int ox = -ri; ox <= ri; ox++) {
                int xx = cx + ox;
                int yy = cy + oy;
                if (xx >= 0 && xx < w && yy >= 0 && yy < h) {
                    carry[(oy + ri) * d + (ox + ri)] = px[yy * w + xx];
                }
            }
        }

        float step = Math.max(1f, radius / 3f);
        float rem = 0f;
        for (int i = 2; i + 1 < n; i += 2) {
            float nx = pts[i] - offX;
            float ny = pts[i + 1] - offY;
            float dx = nx - lx;
            float dy = ny - ly;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            if (dist <= 0f) {
                continue;
            }
            float next = step - rem;
            while (next <= dist) {
                float t = next / dist;
                dab(px, w, h, carry, weight, ri, d, lx + dx * t, ly + dy * t);
                next += step;
            }
            rem = dist - (next - step);
            lx = nx;
            ly = ny;
        }

        for (int i = 0; i < px.length; i++) {
            px[i] = unpremul(px[i]);
        }
    }

    private static void dab(int[] px, int w, int h, int[] carry, int[] weight,
                            int ri, int d, float fx, float fy) {
        int cx = Math.round(fx);
        int cy = Math.round(fy);
        for (int oy = -ri; oy <= ri; oy++) {
            int yy = cy + oy;
            if (yy < 0 || yy >= h) {
                continue;
            }
            for (int ox = -ri; ox <= ri; ox++) {
                int xx = cx + ox;
                if (xx < 0 || xx >= w) {
                    continue;
                }
                int j = (oy + ri) * d + (ox + ri);
                int wgt = weight[j];
                if (wgt <= 0) {
                    continue;
                }
                int idx = yy * w + xx;
                int cur = px[idx];
                int c = carry[j];
                px[idx] = lerpPm(cur, c, wgt);
                carry[j] = lerpPm(c, cur, 30);
            }
        }
    }

    // ------------------------------------------------------------------
    // Remplissage
    // ------------------------------------------------------------------

    static void fill(Bitmap bmp, float fx, float fy, int color) {
        if (bmp == null || bmp.isRecycled()) {
            return;
        }
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int sx = (int) Math.floor(fx);
        int sy = (int) Math.floor(fy);
        if (sx < 0 || sy < 0 || sx >= w || sy >= h) {
            return;
        }
        try {
            int[] px = new int[w * h];
            bmp.getPixels(px, 0, w, 0, 0, w, h);
            if (fillPixels(px, w, h, sx, sy, color, FILL_TOLERANCE)) {
                bmp.setPixels(px, 0, w, 0, 0, w, h);
            }
        } catch (OutOfMemoryError e) {
            // Image trop grande pour cet appareil : l'effet est ignoré.
        }
    }

    /** Remplissage par lignes (sans récursion). Retourne false si rien n'a changé. */
    static boolean fillPixels(int[] px, int w, int h, int sx, int sy, int color, int tol) {
        int target = px[sy * w + sx];
        if (target == color) {
            return false;
        }
        boolean[] seen = new boolean[w * h];
        int[] stack = new int[1024];
        int sp = 0;
        stack[sp++] = sy * w + sx;
        boolean changed = false;

        while (sp > 0) {
            int start = stack[--sp];
            int y = start / w;
            int x = start % w;
            int row = y * w;

            int xl = x;
            while (xl >= 0 && !seen[row + xl] && near(px[row + xl], target, tol)) {
                xl--;
            }
            xl++;
            int xr = x;
            while (xr < w && !seen[row + xr] && near(px[row + xr], target, tol)) {
                xr++;
            }
            xr--;
            if (xl > xr) {
                continue;
            }

            for (int xx = xl; xx <= xr; xx++) {
                seen[row + xx] = true;
                px[row + xx] = color;
            }
            changed = true;

            for (int dy = -1; dy <= 1; dy += 2) {
                int yy = y + dy;
                if (yy < 0 || yy >= h) {
                    continue;
                }
                int r2 = yy * w;
                boolean inRun = false;
                for (int xx = xl; xx <= xr; xx++) {
                    boolean ok = !seen[r2 + xx] && near(px[r2 + xx], target, tol);
                    if (ok && !inRun) {
                        if (sp == stack.length) {
                            stack = java.util.Arrays.copyOf(stack, stack.length * 2);
                        }
                        stack[sp++] = r2 + xx;
                        inRun = true;
                    } else if (!ok) {
                        inRun = false;
                    }
                }
            }
        }
        return changed;
    }

    private static boolean near(int p, int t, int tol) {
        int pa = p >>> 24;
        int ta = t >>> 24;
        if (pa == 0 && ta == 0) {
            return true;
        }
        return Math.abs(pa - ta) <= tol
                && Math.abs(((p >> 16) & 255) - ((t >> 16) & 255)) <= tol
                && Math.abs(((p >> 8) & 255) - ((t >> 8) & 255)) <= tol
                && Math.abs((p & 255) - (t & 255)) <= tol;
    }

    // ------------------------------------------------------------------
    // Outils communs
    // ------------------------------------------------------------------

    /** Rectangle {x0, y0, x1, y1} (x1 et y1 exclus) englobant le trait, limité à l'image. */
    static int[] bounds(float[] pts, int n, float margin, int w, int h) {
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int i = 0; i + 1 < n; i += 2) {
            minX = Math.min(minX, pts[i]);
            maxX = Math.max(maxX, pts[i]);
            minY = Math.min(minY, pts[i + 1]);
            maxY = Math.max(maxY, pts[i + 1]);
        }
        int x0 = Math.max(0, (int) Math.floor(minX - margin));
        int y0 = Math.max(0, (int) Math.floor(minY - margin));
        int x1 = Math.min(w, (int) Math.ceil(maxX + margin));
        int y1 = Math.min(h, (int) Math.ceil(maxY + margin));
        if (x1 <= x0 || y1 <= y0) {
            return null;
        }
        return new int[]{x0, y0, x1, y1};
    }

    /** Masque 0..255 : la zone touchée par un pinceau rond qui suit le trait. */
    private static byte[] makeMask(float[] pts, int n, float radius, int x0, int y0, int w, int h) {
        Bitmap m = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(m);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(radius * 2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        Path path = new Path();
        path.moveTo(pts[0] - x0, pts[1] - y0);
        if (n == 2) {
            path.lineTo(pts[0] - x0 + 0.01f, pts[1] - y0);
        }
        for (int i = 2; i + 1 < n; i += 2) {
            path.lineTo(pts[i] - x0, pts[i + 1] - y0);
        }
        c.drawPath(path, p);

        int rb = m.getRowBytes();
        ByteBuffer buf = ByteBuffer.allocate(rb * h);
        m.copyPixelsToBuffer(buf);
        m.recycle();
        byte[] raw = buf.array();
        if (rb == w) {
            return raw;
        }
        byte[] out = new byte[w * h];
        for (int y = 0; y < h; y++) {
            System.arraycopy(raw, y * rb, out, y * w, w);
        }
        return out;
    }

    private static int premul(int p) {
        int a = p >>> 24;
        if (a == 255) {
            return p;
        }
        if (a == 0) {
            return 0;
        }
        int r = (((p >> 16) & 255) * a + 127) / 255;
        int g = (((p >> 8) & 255) * a + 127) / 255;
        int b = ((p & 255) * a + 127) / 255;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int unpremul(int p) {
        int a = p >>> 24;
        if (a == 255) {
            return p;
        }
        if (a == 0) {
            return 0;
        }
        int r = Math.min(255, (((p >> 16) & 255) * 255 + a / 2) / a);
        int g = Math.min(255, (((p >> 8) & 255) * 255 + a / 2) / a);
        int b = Math.min(255, ((p & 255) * 255 + a / 2) / a);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Mélange p (poids 256 - wgt) et q (poids wgt), en couleurs prémultipliées. */
    private static int lerpPm(int p, int q, int wgt) {
        int inv = 256 - wgt;
        int a = ((p >>> 24) * inv + (q >>> 24) * wgt + 128) >> 8;
        int r = ((((p >> 16) & 255) * inv) + (((q >> 16) & 255) * wgt) + 128) >> 8;
        int g = ((((p >> 8) & 255) * inv) + (((q >> 8) & 255) * wgt) + 128) >> 8;
        int b = (((p & 255) * inv) + ((q & 255) * wgt) + 128) >> 8;
        return (Math.min(a, 255) << 24) | (Math.min(r, 255) << 16) | (Math.min(g, 255) << 8) | Math.min(b, 255);
    }
}
