package com.virtixstudio.nastapaint;

import com.virtixstudio.nastapaint.Model3DActivity.Mesh;

final class ModelCatalog {
    static String[] TABS = {"Chaussures", "Accessoires", "Objets", "Éléments", "Armes", "Mains", "Décor"};
    static String[][] NAMES = {
        {"Basket", "Botte", "Talon"},
        {"Parapluie", "Chapeau", "Lunettes"},
        {"Tasse", "Livre", "Ballon", "Cube", "Maison"},
        {"Feu", "Éclair", "Étoile"},
        {"Épée", "Bouclier", "Bâton"},
        {"Poing", "Main ouverte"},
        {"Chaise", "Arbre", "Rocher", "Maison", "Sapin", "Palmier", "Forêt"}};
    static final float[][] FL = {{0, 0}, {.38f, .1f}, {.42f, .35f}, {.3f, .7f}, {.14f, 1.1f}, {0, 1.4f}};

    static void rev(Mesh m, float[][] pr, float cx, float cy, float cz, float s, int n) {
        for (int i = 0; i + 1 < pr.length; i++) {
            float r1 = pr[i][0], y1 = pr[i][1], r2 = pr[i + 1][0], y2 = pr[i + 1][1];
            float dr = r2 - r1, dy = y2 - y1;
            float l = (float) Math.sqrt(dr * dr + dy * dy);
            if (l < 1e-6f) continue;
            float nr = dy / l, ny = -dr / l;
            for (int k = 0; k < n; k++) {
                double a0 = 2 * Math.PI * k / n, a1 = 2 * Math.PI * (k + 1) / n;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                m.qv(new float[]{cx + s * r1 * c0, cy + s * y1, cz + s * r1 * s0, nr * c0, ny, nr * s0},
                     new float[]{cx + s * r1 * c1, cy + s * y1, cz + s * r1 * s1, nr * c1, ny, nr * s1},
                     new float[]{cx + s * r2 * c1, cy + s * y2, cz + s * r2 * s1, nr * c1, ny, nr * s1},
                     new float[]{cx + s * r2 * c0, cy + s * y2, cz + s * r2 * s0, nr * c0, ny, nr * s0});
            }
        }
    }

    static void sph(Mesh m, float cx, float cy, float cz, float r, int n) {
        float[][] p = new float[n + 1][2];
        for (int i = 0; i <= n; i++) {
            double a = -Math.PI / 2 + Math.PI * i / n;
            p[i][0] = (float) Math.cos(a);
            p[i][1] = (float) Math.sin(a);
        }
        rev(m, p, cx, cy, cz, r, 20);
    }

    static float[] mat(int code) {
        int t = code / 100, i = code % 100;
        switch (t) {
            case 0: return new float[]{.85f, .14f, .14f, .5f, 48, 0};
            case 1: return new float[]{.2f, .35f, .8f, .4f, 32, 0};
            case 2: return i == 0 ? new float[]{.95f, .95f, .92f, .9f, 96, 0} : new float[]{.85f, .78f, .65f, .3f, 16, 0};
            case 3: return new float[]{1f, i == 1 ? .9f : .5f, i == 1 ? .3f : .08f, 0, 1, .85f};
            case 4: return new float[]{.75f, .77f, .8f, 1f, 96, 0};
            case 5: return new float[]{.9f, .7f, .58f, .2f, 12, 0};
            case 7: return new float[]{.8f, .8f, .8f, .4f, 32, 0};
            default: return i == 1 ? new float[]{.25f, .55f, .22f, .1f, 8, 0}
                    : i == 2 ? new float[]{.5f, .5f, .5f, .15f, 10, 0} : new float[]{.55f, .36f, .2f, .15f, 10, 0};
        }
    }

    static android.content.res.AssetManager am;
    static String[] objs = new String[0];

    static void init(android.content.res.AssetManager a) {
        am = a;
        try {
            java.util.ArrayList<String> l = new java.util.ArrayList<>();
            String[] ls = a.list("models");
            if (ls != null) {
                for (String f : ls) {
                    if (f.toLowerCase().endsWith(".obj")) l.add(f);
                }
            }
            objs = l.toArray(new String[0]);
        } catch (Exception e) {
            objs = new String[0];
        }
        if (objs.length > 0 && TABS.length == 7) {
            TABS = java.util.Arrays.copyOf(TABS, 8);
            TABS[7] = "Modèles";
            NAMES = java.util.Arrays.copyOf(NAMES, 8);
            String[] n = new String[objs.length];
            for (int i = 0; i < n.length; i++) n[i] = objs[i].substring(0, objs[i].length() - 4);
            NAMES[7] = n;
        }
    }

    static float[] vx(java.util.ArrayList<float[]> l, String tok) {
        int k = Integer.parseInt(tok);
        return l.get(k < 0 ? l.size() + k : k - 1);
    }

    static void face(Mesh m, java.util.ArrayList<float[]> v, java.util.ArrayList<float[]> vn, String... t) {
        float[][] p = new float[3][];
        float[][] nn = new float[3][];
        for (int k = 0; k < 3; k++) {
            String[] q = t[k].split("/");
            p[k] = vx(v, q[0]);
            nn[k] = q.length > 2 && !q[2].isEmpty() ? vx(vn, q[2]) : null;
        }
        if (nn[0] == null) {
            m.tri(p[0], p[1], p[2]);
            return;
        }
        for (int k = 0; k < 3; k++) m.v(p[k][0], p[k][1], p[k][2], nn[k][0], nn[k][1], nn[k][2]);
    }

    static Mesh obj(String path) {
        Mesh m = new Mesh();
        java.util.ArrayList<float[]> v = new java.util.ArrayList<>(), vn = new java.util.ArrayList<>();
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(am.open(path), "UTF-8"))) {
            String ln;
            while ((ln = r.readLine()) != null) {
                String[] w = ln.trim().split("\\s+");
                if (w.length < 4) continue;
                if (w[0].equals("usemtl")) {
                    String[] c = w[1].split(",");
                    if (c.length == 5) m.mat(Float.parseFloat(c[0]), Float.parseFloat(c[1]), Float.parseFloat(c[2]), Float.parseFloat(c[3]), Float.parseFloat(c[4]), 0);
                } else if (w[0].equals("v")) v.add(new float[]{Float.parseFloat(w[1]), Float.parseFloat(w[2]), Float.parseFloat(w[3])});
                else if (w[0].equals("vn")) vn.add(new float[]{Float.parseFloat(w[1]), Float.parseFloat(w[2]), Float.parseFloat(w[3])});
                else if (w[0].equals("f")) {
                    for (int j = 2; j < w.length - 1; j++) face(m, v, vn, w[1], w[j], w[j + 1]);
                }
            }
        } catch (Exception e) {
            m.box(-.5f, -.5f, -.5f, .5f, .5f, .5f);
            return m;
        }
        float[] lo = {1e9f, 1e9f, 1e9f}, hi = {-1e9f, -1e9f, -1e9f};
        for (int k = 0; k < m.n; k += 6)
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], m.a[k + a]);
                hi[a] = Math.max(hi[a], m.a[k + a]);
            }
        float ext = Math.max(hi[0] - lo[0], Math.max(hi[1] - lo[1], hi[2] - lo[2]));
        float sc = ext > 0 ? 1.6f / ext : 1f;
        for (int k = 0; k < m.n; k += 6)
            for (int a = 0; a < 3; a++) m.a[k + a] = (m.a[k + a] - (lo[a] + hi[a]) / 2) * sc;
        return m;
    }

    static Mesh house() {
        Mesh m = new Mesh();
        m.mat(.9f, .85f, .7f, .1f, 8, 0);
        m.box(-.7f, -.6f, -.6f, .7f, .2f, .6f);
        m.tri(new float[]{-.7f, .2f, .6f}, new float[]{.7f, .2f, .6f}, new float[]{0, .8f, .6f});
        m.tri(new float[]{-.7f, .2f, -.6f}, new float[]{.7f, .2f, -.6f}, new float[]{0, .8f, -.6f});
        m.mat(.55f, .15f, .12f, .2f, 16, 0);
        float[] A = {-.85f, .2f, -.75f}, B = {-.85f, .2f, .75f}, C = {0, .85f, .75f}, D = {0, .85f, -.75f};
        float[] E = {.85f, .2f, -.75f}, F = {.85f, .2f, .75f};
        m.quad(A, B, C, D);
        m.quad(D, C, F, E);
        m.mat(.5f, .45f, .42f, .1f, 8, 0);
        m.box(.35f, .45f, -.35f, .5f, 1f, -.2f);
        m.mat(.35f, .2f, .1f, .1f, 8, 0);
        m.box(-.15f, -.6f, .6f, .15f, -.1f, .64f);
        m.mat(.5f, .75f, .9f, .9f, 64, 0);
        m.box(.3f, -.35f, .6f, .55f, -.1f, .63f);
        m.box(-.55f, -.35f, .6f, -.3f, -.1f, .63f);
        return m;
    }

    static void tree(Mesh m, float x, float z, float s, int type, float gy) {
        float cy = gy + .9f * s;
        m.mat(.38f, .24f, .12f, .1f, 8, 0);
        rev(m, new float[][]{{.1f, -.9f}, {.08f, .2f}}, x, cy, z, s, 10);
        if (type == 0) {
            m.mat(.1f, .38f, .18f, .12f, 12, 0);
            float[][] c = {{-.5f, .75f, .6f}, {-.1f, .65f, .48f}, {.3f, .6f, .34f}};
            for (float[] k : c) rev(m, new float[][]{{0, k[1]}, {k[2], 0}, {0, 0}}, x, cy + s * k[0], z, s, 12);
        } else {
            m.mat(.2f, .5f, .2f, .12f, 12, 0);
            sph(m, x, cy + s * .5f, z, .55f * s, 14);
            sph(m, x + .25f * s, cy + s * .8f, z, .35f * s, 12);
            sph(m, x - .3f * s, cy + s * .7f, z + .1f * s, .32f * s, 12);
        }
    }

    static void palm(Mesh m) {
        m.mat(.45f, .32f, .18f, .1f, 8, 0);
        for (int k = 0; k < 8; k++) {
            float y = -.9f + k * .25f, x = k * k * .012f;
            m.box(x - .06f, y, -.06f, x + .06f, y + .27f, .06f);
        }
        float tx = .588f, ty = 1.1f;
        m.mat(.15f, .5f, .15f, .15f, 12, 0);
        m.box(tx, ty, -.06f, tx + .8f, ty + .05f, .06f);
        m.box(tx - .8f, ty, -.06f, tx, ty + .05f, .06f);
        m.box(tx - .06f, ty, 0f, tx + .06f, ty + .05f, .8f);
        m.box(tx - .06f, ty, -.8f, tx + .06f, ty + .05f, 0f);
        m.box(tx + .75f, ty - .2f, -.05f, tx + 1.1f, ty - .12f, .05f);
        m.box(tx - 1.1f, ty - .2f, -.05f, tx - .75f, ty - .12f, .05f);
        m.mat(.3f, .2f, .1f, .2f, 16, 0);
        sph(m, tx, ty - .12f, 0, .1f, 8);
    }

    static void forest(Mesh m) {
        m.mat(.28f, .45f, .2f, .05f, 4, 0);
        rev(m, new float[][]{{0, -.9f}, {1.6f, -.9f}}, 0, 0, 0, 1, 24);
        float[][] t = {{-.9f, -.7f, .7f, 0}, {.3f, -.9f, .8f, 1}, {1f, -.5f, .6f, 0}, {-.5f, .2f, .9f, 1},
                {.5f, .1f, .75f, 0}, {-1.1f, .6f, .65f, 1}, {.1f, .9f, .8f, 0}, {.9f, .8f, .6f, 1}, {-.3f, -.4f, .55f, 0}};
        for (float[] k : t) tree(m, k[0], k[1], k[2], (int) k[3], -.9f);
    }

    static Mesh scene(int i) {
        Mesh m = new Mesh();
        if (i == 1) tree(m, 0, 0, 1f, 1, -.9f);
        else if (i == 4) tree(m, 0, 0, 1f, 0, -.9f);
        else if (i == 5) palm(m);
        else forest(m);
        return m;
    }

    static Mesh build(int code) {
        int t = code / 100, i = code % 100;
        if (t == 2 && i == 0) return obj("models/tasse.obj");
        if (t == 2 && i == 3) return obj("models/cube.obj");
        if ((t == 2 && i == 4) || (t == 6 && i == 3)) return obj("models/maison.obj");
        if (t == 7) return obj("models/" + objs[i]);
        if (t == 6 && (i == 1 || i >= 4)) return scene(i);
        Mesh m = new Mesh();
        switch (t * 10 + i) {
            case 0: // basket
                m.box(-.7f, -.35f, -.25f, .7f, -.2f, .25f); m.box(-.7f, -.2f, -.22f, .1f, .2f, .22f);
                m.box(.1f, -.2f, -.2f, .65f, 0f, .2f); m.box(-.1f, .2f, -.16f, .05f, .38f, .16f);
                m.box(-.7f, .2f, -.2f, -.1f, .3f, .2f); break;
            case 1: // botte
                m.box(-.7f, -.2f, -.22f, .65f, .05f, .22f); m.box(-.7f, .05f, -.22f, -.15f, .95f, .22f);
                m.box(-.7f, -.5f, -.22f, -.4f, -.2f, .22f); break;
            case 2: // talon
                m.box(-.7f, -.1f, -.15f, .6f, 0f, .15f); m.box(0f, 0f, -.13f, .6f, .12f, .13f);
                m.box(-.7f, 0f, -.13f, -.3f, .5f, .13f); m.box(-.7f, -.6f, -.05f, -.6f, -.1f, .05f); break;
            case 10: // parapluie
                rev(m, new float[][]{{0, .95f}, {.35f, .9f}, {.75f, .6f}, {1f, .25f}, {.97f, .2f}, {0, .2f}}, 0, 0, 0, 1, 24);
                rev(m, new float[][]{{.03f, -.9f}, {.03f, .95f}}, 0, 0, 0, 1, 10);
                m.box(-.03f, -1f, -.03f, .2f, -.9f, .03f); break;
            case 11: // chapeau
                rev(m, new float[][]{{0, .35f}, {.35f, .35f}, {.4f, 0f}, {.95f, -.05f}, {1f, -.1f}, {.4f, -.1f}, {0, -.1f}}, 0, 0, 0, 1, 24); break;
            case 12: // lunettes
                m.box(-.6f, -.2f, -.03f, -.1f, .2f, .03f); m.box(.1f, -.2f, -.03f, .6f, .2f, .03f);
                m.box(-.1f, .05f, -.03f, .1f, .12f, .03f); m.box(-.65f, .1f, -.03f, -.6f, .15f, .9f);
                m.box(.6f, .1f, -.03f, .65f, .15f, .9f); break;
            case 21: // livre
                m.box(-.5f, -.12f, -.7f, .5f, -.08f, .7f); m.box(-.5f, .08f, -.7f, .5f, .12f, .7f);
                m.box(-.5f, -.12f, -.7f, -.45f, .12f, .7f); m.box(-.45f, -.08f, -.66f, .5f, .08f, .66f); break;
            case 22: sph(m, 0, 0, 0, .7f, 16); break;
            case 30: // feu
                m.box(-.7f, -.5f, -.1f, .7f, -.35f, .1f); m.box(-.1f, -.5f, -.7f, .1f, -.35f, .7f);
                rev(m, FL, 0, -.35f, 0, 1f, 20); rev(m, FL, .2f, -.35f, .1f, .55f, 16); break;
            case 31: // éclair
                m.box(0f, .45f, -.08f, .4f, .9f, .08f); m.box(-.4f, .15f, -.08f, .3f, .5f, .08f);
                m.box(-.2f, -.8f, -.08f, .15f, .2f, .08f); break;
            case 32: // étoile 3D
                m.box(-.8f, -.06f, -.06f, .8f, .06f, .06f); m.box(-.06f, -.8f, -.06f, .06f, .8f, .06f);
                m.box(-.06f, -.06f, -.8f, .06f, .06f, .8f); break;
            case 40: // épée
                m.box(-.07f, -.3f, -.015f, .07f, 1.2f, .015f); m.box(-.3f, -.4f, -.05f, .3f, -.3f, .05f);
                rev(m, new float[][]{{.04f, -.4f}, {.04f, -.9f}}, 0, 0, 0, 1, 10); sph(m, 0, -.95f, 0, .08f, 10); break;
            case 41: // bouclier
                m.box(-.6f, -.7f, -.06f, .6f, .7f, .06f); m.box(-.1f, -.7f, .06f, .1f, .7f, .1f);
                m.box(-.6f, -.1f, .06f, .6f, .1f, .1f); sph(m, 0, 0, .1f, .15f, 10); break;
            case 42: // bâton
                rev(m, new float[][]{{.05f, -1.2f}, {.05f, 1.2f}}, 0, 0, 0, 1, 10);
                sph(m, 0, 1.2f, 0, .07f, 8); sph(m, 0, -1.2f, 0, .07f, 8); break;
            case 50: // poing
                m.box(-.3f, -.3f, -.25f, .3f, .2f, .25f);
                for (int k = 0; k < 4; k++) { float z = -.22f + k * .12f; m.box(.3f, -.25f, z, .5f, .15f, z + .1f); }
                m.box(-.1f, .2f, -.2f, .25f, .35f, .05f); break;
            case 51: // main ouverte
                m.box(-.3f, -.3f, -.25f, .3f, .2f, .25f);
                for (int k = 0; k < 4; k++) { float z = -.22f + k * .12f; m.box(.3f, -.1f, z, 1f, .05f, z + .1f); }
                m.box(-.2f, -.1f, .25f, .1f, .1f, .7f); break;
            case 60: // chaise
                m.box(-.5f, -.05f, -.5f, .5f, .05f, .5f); m.box(-.5f, .05f, -.5f, .5f, .9f, -.42f);
                for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2)
                    m.box(a * .42f - .06f, -.8f, b * .42f - .06f, a * .42f + .06f, -.05f, b * .42f + .06f);
                break;
            case 61: // arbre
                rev(m, new float[][]{{.12f, -.9f}, {.1f, .1f}}, 0, 0, 0, 1, 10);
                sph(m, 0, .5f, 0, .55f, 14); sph(m, 0, .95f, 0, .38f, 12); break;
            case 62: // rocher
                rev(m, new float[][]{{0, -.5f}, {.6f, -.45f}, {.8f, -.1f}, {.55f, .25f}, {.25f, .5f}, {0, .55f}}, 0, 0, 0, 1, 9); break;
            default: m.box(-.5f, -.5f, -.5f, .5f, .5f, .5f);
        }
        return m;
    }
}
