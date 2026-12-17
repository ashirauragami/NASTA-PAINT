package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.io.File;
import java.io.IOException;
import java.util.Random;

/** Exemples d'animation avec son (12 images/s). Personnages sur squelette articulé. */
final class ExampleAnimation {
    static final String[] NOMS = {"ninja qui court", "combat de boxe", "combat ninja",
            "football", "fou rire", "balle", "coeur"};
    static final int[] FRAMES = {12, 24, 18, 24, 12, 12, 12};
    private static final int RATE = 44100;
    private static final int INK = 0xFF1B1C1F;
    private static final int SKIN = 0xFFF2C29B;

    private ExampleAnimation() {
    }

    static Project create(ProjectStore store, String title, int kind, android.content.res.AssetManager am) throws IOException {
        AnimationFormat f = AnimationFormat.defaultFormat();
        int n = FRAMES[kind];
        Project p = store.create(Project.TYPE_ANIMATION, title, n, f.width, f.height, f.label);
        for (int i = 0; i < n; i++) {
            Bitmap b = Bitmap.createBitmap(f.width, f.height, Bitmap.Config.ARGB_8888);
            try {
                Canvas c = new Canvas(b);
                try (java.io.InputStream in = am.open("anim/" + kind + "/" + (i < 10 ? "0" : "") + i + ".png")) {
                    Bitmap img = android.graphics.BitmapFactory.decodeStream(in);
                    float z = Math.min(f.width / (float) img.getWidth(), f.height / (float) img.getHeight());
                    float x = (f.width - img.getWidth() * z) / 2f, y = (f.height - img.getHeight() * z) / 2f;
                    c.drawColor(0xFF000000);
                    c.drawBitmap(img, null, new android.graphics.RectF(x, y, f.width - x, f.height - y), new Paint(Paint.FILTER_BITMAP_FLAG));
                    img.recycle();
                } catch (IOException e) {
                    draw(c, kind, f.width, f.height, i, n);
                }
                store.writePage(p, i, b);
            } finally {
                b.recycle();
            }
        }
        p.fps = 12;
        p.ensureHolds();
        try {
            AudioConvert.fromPcm(sound(kind, n), RATE, new File(store.projectDir(p), "audio.m4a"));
            p.audio = "audio.m4a";
        } catch (Exception e) {
            p.audio = "";
        }
        store.save(p);
        return p;
    }

    // Pose : lift, buste, tete, brasAv, coudeAv, brasAr, coudeAr, hancheAv, genouAv, hancheAr, genouAr
    private static final float[] GARDE = {0, 8, 0, 45, 105, 25, 130, 22, 28, -22, 22};
    private static final float[] JAB = {0, 18, 0, 92, 2, 25, 130, 30, 35, -28, 15};
    private static final float[] DIRECT = {0, 24, 0, 35, 120, 94, 2, 32, 40, -36, 8};
    private static final float[] RECUL = {0, -16, -18, 35, 90, 10, 100, 14, 12, -30, 35};
    private static final float[] BLOC = {0, 14, 8, 65, 125, 50, 135, 26, 40, -24, 35};
    private static final float[] ARME = {0, -6, 0, 30, 100, 50, 100, 70, 115, -8, 15};
    private static final float[] PIED = {0, -28, 8, -30, 50, 55, 80, 108, 0, -6, 8};
    private static final float[] ESQUIVE = {0, 38, -10, 60, 100, 30, 120, 62, 105, -25, 95};
    private static final float[] ELAN = {0, 10, 0, -35, 40, 50, 40, -50, 95, 12, 22};
    private static final float[] FRAPPE = {0, 2, 6, 30, 30, -40, 30, 28, 12, -12, 25};
    private static final float[] SUITE = {.02f, -12, 0, 55, 30, -50, 30, 92, 15, -5, 15};
    private static final float[] RIRE1 = {0, -10, -22, 25, 105, 5, 105, 10, 8, -10, 8};
    private static final float[] RIRE2 = {0, 12, 6, 35, 100, 15, 105, 14, 22, -8, 22};

    private static final float[][] COURSE = course();

    private static float[][] course() {
        float[][] k = {
                {0, 24, -8, -45, 85, 60, 90, 38, 18, -18, 80},
                {0, 24, -8, 0, 90, 5, 90, 2, 25, 30, 120},
                {.06f, 24, -8, 45, 95, -40, 80, -32, 40, 58, 80}};
        float[][] r = new float[6][];
        for (int i = 0; i < 3; i++) {
            float[] a = k[i];
            r[i] = a;
            r[i + 3] = new float[]{a[0], a[1], a[2], a[5], a[6], a[3], a[4], a[9], a[10], a[7], a[8]};
        }
        return r;
    }

    private static float[] pose(float[][] keys, int i, int n) {
        float t = i * keys.length / (float) n;
        float[] a = keys[(int) t % keys.length];
        float[] b = keys[((int) t + 1) % keys.length];
        float u = t - (int) t;
        float[] r = new float[a.length];
        for (int j = 0; j < r.length; j++) {
            r[j] = a[j] + (b[j] - a[j]) * u;
        }
        return r;
    }

    static void draw(Canvas c, int kind, int w, int h, int i, int n) {
        c.drawColor(0xFFFFFFFF);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        float s = Math.min(h * 0.66f, w * 0.6f);
        float g = h * 0.86f;
        float x = w / 2f;
        if (kind == 5) {
            ball(c, w, h, i, n);
            return;
        }
        if (kind == 6) {
            heart(c, p, w, h, i);
            return;
        }
        line(c, p, 0, g, w, g, h * 0.006f, INK);
        if (kind == 0) {
            for (int k = 0; k < 6; k++) {
                float lx = ((k * 0.29f - i / (float) n) % 1f + 1f) % 1f * w;
                float ly = h * (0.2f + 0.11f * k);
                line(c, p, lx, ly, lx + s * 0.2f, ly, h * 0.005f, 0x55555555);
            }
            body(c, p, pose(COURSE, i, n), x, g, s, 1, 0);
        } else if (kind == 1) {
            float[][] a = {GARDE, JAB, GARDE, DIRECT, GARDE, GARDE, RECUL, GARDE};
            float[][] b = {GARDE, RECUL, GARDE, BLOC, GARDE, JAB, DIRECT, GARDE};
            body(c, p, pose(a, i, n), x - s * 0.30f, g, s, 1, 1);
            body(c, p, pose(b, i, n), x + s * 0.30f, g, s, -1, 2);
        } else if (kind == 2) {
            float[][] a = {GARDE, ARME, PIED, PIED, ARME, GARDE};
            float[][] b = {GARDE, GARDE, ESQUIVE, ESQUIVE, BLOC, GARDE};
            body(c, p, pose(b, i, n), x + s * 0.32f, g, s, -1, 3);
            body(c, p, pose(a, i, n), x - s * 0.28f, g, s, 1, 0);
        } else if (kind == 3) {
            float gx = w * 0.88f;
            for (int k = 0; k <= 5; k++) {
                float y = g - s * 0.6f * k / 5f;
                line(c, p, gx, y, w, y, h * 0.003f, 0xFF9AA0A6);
            }
            line(c, p, gx, g, gx, g - s * 0.6f, h * 0.012f, INK);
            float[][] a = {GARDE, ELAN, ELAN, FRAPPE, SUITE, SUITE, GARDE, GARDE};
            float px = x - s * 0.35f;
            body(c, p, pose(a, i, n), px, g, s, 1, 4);
            float u = Math.max(0, i - 9) / (float) (n - 10);
            float bx = px + s * 0.24f + (w * 0.93f - px - s * 0.24f) * u;
            float by = g - s * 0.055f - s * 0.9f * u * (1.4f - u);
            disc(c, p, bx, by, s * 0.055f, INK);
            disc(c, p, bx, by, s * 0.045f, 0xFFFFFFFF);
            disc(c, p, bx, by, s * 0.018f, INK);
        } else {
            body(c, p, pose(new float[][]{RIRE1, RIRE2}, i * 3 % n, n), x, g, s, 1, 5);
            p.setStyle(Paint.Style.FILL);
            p.setColor(INK);
            p.setTextSize(s * 0.12f);
            p.setFakeBoldText(true);
            float d = (i % 4 < 2) ? 0 : s * 0.04f;
            c.drawText("HA!", x + s * 0.2f, g - s * 0.85f - d, p);
            c.drawText("HA!", x - s * 0.45f, g - s * 0.7f + d, p);
        }
    }

    /** 0 ninja, 1 boxeur rouge, 2 boxeur bleu, 3 ninja gris, 4 footballeur, 5 rieur. */
    private static void body(Canvas c, Paint p, float[] q, float x, float ground, float s, int dir, int look) {
        int[] top = {0xFF2B3252, SKIN, SKIN, 0xFF6B6F76, 0xFFF4C430, 0xFF2E9E6A};
        int[] arm = {0xFF2B3252, SKIN, SKIN, 0xFF6B6F76, SKIN, 0xFF2E9E6A};
        int[] leg = {0xFF232842, 0xFFD64535, 0xFF2F6FD0, 0xFF55595F, SKIN, 0xFF3A4A63};
        float th = .245f * s, sh = .235f * s, up = .17f * s, fo = .155f * s;
        float[] kf = joint(0, 0, q[7], th, dir);
        float[] ff = joint(kf[0], kf[1], q[7] - q[8], sh, dir);
        float[] kb = joint(0, 0, q[9], th, dir);
        float[] fb = joint(kb[0], kb[1], q[9] - q[10], sh, dir);
        float hy = ground - Math.max(ff[1], fb[1]) - .035f * s - q[0] * s;
        float[] neck = joint(x, hy, 180 - q[1], .29f * s, dir);
        float[] sho = joint(x, hy, 180 - q[1], .25f * s, dir);
        float[] head = joint(neck[0], neck[1], 180 - q[1] - q[2], .085f * s, dir);

        limb(c, p, sho[0], sho[1], q[5], q[5] + q[6], up, fo, .07f * s, .058f * s, shade(arm[look]), shade(arm[look]), dir);
        hand(c, p, sho[0], sho[1], q[5], q[5] + q[6], up, fo, s, dir, look);
        limb(c, p, x, hy, q[9], q[9] - q[10], th, sh, .105f * s, .072f * s, shade(leg[look]), shade(look == 4 ? 0xFFF0F0F0 : leg[look]), dir);
        foot(c, p, x + fb[0], hy + fb[1], s, dir);

        line(c, p, x, hy, sho[0], sho[1], .148f * s, INK);
        line(c, p, x, hy, sho[0], sho[1], .128f * s, top[look]);
        disc(c, p, x, hy, .066f * s, leg[look]);

        limb(c, p, x, hy, q[7], q[7] - q[8], th, sh, .105f * s, .072f * s, leg[look], look == 4 ? 0xFFF0F0F0 : leg[look], dir);
        foot(c, p, x + ff[0], hy + ff[1], s, dir);
        head(c, p, head[0], head[1], s * .078f, dir, dir * (q[1] + q[2]), look);
        limb(c, p, sho[0], sho[1], q[3], q[3] + q[4], up, fo, .072f * s, .06f * s, arm[look], arm[look], dir);
        hand(c, p, sho[0], sho[1], q[3], q[3] + q[4], up, fo, s, dir, look);
    }

    /** Angle en degrés depuis la verticale basse, positif vers l'avant. */
    private static float[] joint(float x, float y, float deg, float len, int dir) {
        double a = Math.toRadians(deg);
        return new float[]{x + dir * len * (float) Math.sin(a), y + len * (float) Math.cos(a)};
    }

    private static void limb(Canvas c, Paint p, float x, float y, float a1, float a2, float l1, float l2,
                             float w1, float w2, int c1, int c2, int dir) {
        float[] m = joint(x, y, a1, l1, dir);
        float[] e = joint(m[0], m[1], a2, l2, dir);
        float o = w2 * 0.28f;
        line(c, p, x, y, m[0], m[1], w1 + o, INK);
        line(c, p, m[0], m[1], e[0], e[1], w2 + o, INK);
        line(c, p, x, y, m[0], m[1], w1, c1);
        line(c, p, m[0], m[1], e[0], e[1], w2, c2);
    }

    private static void hand(Canvas c, Paint p, float x, float y, float a1, float a2, float l1, float l2,
                             float s, int dir, int look) {
        float[] m = joint(x, y, a1, l1, dir);
        float[] e = joint(m[0], m[1], a2, l2 + .012f * s, dir);
        boolean gant = look == 1 || look == 2;
        float r = (gant ? .05f : .03f) * s;
        disc(c, p, e[0], e[1], r + .008f * s, INK);
        disc(c, p, e[0], e[1], r, look == 1 ? 0xFFD64535 : look == 2 ? 0xFF2F6FD0 : SKIN);
    }

    private static void foot(Canvas c, Paint p, float x, float y, float s, int dir) {
        line(c, p, x, y, x + dir * .065f * s, y + .008f * s, .062f * s, INK);
        line(c, p, x, y, x + dir * .065f * s, y + .008f * s, .042f * s, 0xFF44474F);
    }

    private static void head(Canvas c, Paint p, float x, float y, float r, int dir, float tilt, int look) {
        c.save();
        c.rotate(tilt, x, y);
        boolean ninja = look == 0 || look == 3;
        if (look == 0) {
            line(c, p, x - dir * r, y - r * .3f, x - dir * r * 2.6f, y - r * .1f, r * .3f, 0xFFD64535);
        }
        disc(c, p, x, y, r * 1.13f, INK);
        disc(c, p, x, y, r, ninja ? (look == 0 ? 0xFF2B3252 : 0xFF6B6F76) : SKIN);
        if (ninja) {
            line(c, p, x + dir * r * .15f, y - r * .12f, x + dir * r * .75f, y - r * .12f, r * .42f, SKIN);
            line(c, p, x - dir * r * .8f, y - r * .55f, x + dir * r * .8f, y - r * .55f, r * .28f,
                    look == 0 ? 0xFFD64535 : INK);
        } else {
            int hair = look == 5 ? 0xFF2E5AAC : look == 2 ? 0xFFB5652B : INK;
            for (int k = 0; k < 6; k++) {
                float[] t = joint(x, y, 180 - 55 + k * 28, r * (look == 5 ? 1.45f : 1.05f), -dir);
                line(c, p, x, y - r * .6f, t[0], t[1], r * .42f, hair);
            }
        }
        if (look == 5) {
            line(c, p, x + dir * r * .3f, y - r * .15f, x + dir * r * .7f, y - r * .3f, r * .14f, INK);
            disc(c, p, x + dir * r * .5f, y + r * .4f, r * .38f, INK);
            disc(c, p, x + dir * r * .5f, y + r * .52f, r * .2f, 0xFFE5655A);
        } else {
            disc(c, p, x + dir * r * .55f, y - r * .12f, r * .11f, INK);
            if (!ninja) {
                line(c, p, x + dir * r * .4f, y + r * .45f, x + dir * r * .7f, y + r * .45f, r * .1f, INK);
            }
        }
        c.restore();
    }

    private static int shade(int c) {
        return 0xFF000000 | ((c >> 16 & 255) * 3 / 4 << 16) | ((c >> 8 & 255) * 3 / 4 << 8) | (c & 255) * 3 / 4;
    }

    private static void line(Canvas c, Paint p, float x1, float y1, float x2, float y2, float w, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
    }

    private static void disc(Canvas c, Paint p, float x, float y, float r, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    private static void heart(Canvas c, Paint p, int w, int h, int i) {
        float[] beat = {1.18f, 1.08f, 1f, 1.14f, 1.06f, 1f, 1f, 1f, 1f, 1f, 1f, 1f};
        float r = h * 0.11f * beat[i];
        float x = w / 2f;
        float y = h * 0.45f;
        disc(c, p, x - r * .85f, y, r, 0xFFE5533D);
        disc(c, p, x + r * .85f, y, r, 0xFFE5533D);
        for (int k = 0; k <= 40; k++) {
            float u = k / 40f;
            line(c, p, x - r * 1.45f * (1 - u), y + r * (.55f + 1.4f * u), x + r * 1.45f * (1 - u),
                    y + r * (.55f + 1.4f * u), r * .12f, 0xFFE5533D);
        }
        line(c, p, x - r * .8f, y + r * .35f, x + r * .8f, y + r * .35f, r * .9f, 0xFFE5533D);
    }

    private static void ball(Canvas c, int w, int h, int i, int n) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float ground = h * 0.78f;
        float r = h * 0.09f;
        float k = (float) Math.abs(Math.sin(Math.PI * i / n));
        float sq = k < 0.25f ? 0.25f * (1f - k / 0.25f) : 0f;
        float rx = r * (1f + sq);
        float ry = r * (1f - sq);
        float cx = w / 2f;
        float cy = ground - ry - h * 0.45f * k;
        float sw = rx * (1.3f - 0.6f * k);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33000000);
        c.drawOval(new RectF(cx - sw, ground - h * 0.012f, cx + sw, ground + h * 0.012f), p);
        p.setColor(INK);
        p.setStrokeWidth(Math.max(2f, h * 0.006f));
        c.drawLine(w * 0.1f, ground, w * 0.9f, ground, p);
        RectF b = new RectF(cx - rx, cy - ry, cx + rx, cy + ry);
        p.setColor(0xFFE5533D);
        c.drawOval(b, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(INK);
        c.drawOval(b, p);
    }

    private static short[] sound(int kind, int n) {
        short[] s = new short[RATE * n / 12];
        if (kind == 0) {
            hit(s, 0, 110, .8f);
            hit(s, .5f, 110, .8f);
        } else if (kind == 1) {
            hit(s, .25f, 160, .5f);
            hit(s, .75f, 130, .5f);
            hit(s, 1.5f, 130, .5f);
        } else if (kind == 2) {
            hit(s, .5f, 300, .9f);
        } else if (kind == 3) {
            hit(s, .75f, 150, .3f);
        } else if (kind == 4) {
            for (int k = 0; k < 6; k++) {
                hit(s, k * .16f, 420 - 25 * k, 0);
            }
        } else if (kind == 5) {
            hit(s, 0, 250, 0);
        } else {
            hit(s, 0, 110, 0);
            hit(s, .25f, 110, 0);
        }
        return s;
    }

    private static void hit(short[] s, float at, float freq, float noise) {
        Random r = new Random(1);
        int from = (int) (at * RATE);
        for (int i = from; i < s.length && i < from + RATE / 4; i++) {
            double t = (i - from) / (double) RATE;
            double v = Math.sin(2 * Math.PI * freq * t) * (1 - noise) + (r.nextDouble() * 2 - 1) * noise;
            s[i] = (short) (v * Math.exp(-18 * t) * Math.min(1, t * 300) * 24000);
        }
    }
}
