package com.virtixstudio.nastapaint;

import com.virtixstudio.nastapaint.Model3DActivity.Mesh;

final class ModelCatalog {
    static final String[] TABS = {"Chaussures", "Accessoires", "Objets", "Éléments", "Armes", "Mains", "Décor"};
    static final String[][] NAMES = {
        {"Basket", "Botte", "Talon"},
        {"Parapluie", "Chapeau", "Lunettes"},
        {"Tasse", "Livre", "Ballon", "Cube", "Maison"},
        {"Feu", "Éclair", "Étoile"},
        {"Épée", "Bouclier", "Bâton"},
        {"Poing", "Main ouverte"},
        {"Chaise", "Arbre", "Rocher"}};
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
            default: return i == 1 ? new float[]{.25f, .55f, .22f, .1f, 8, 0}
                    : i == 2 ? new float[]{.5f, .5f, .5f, .15f, 10, 0} : new float[]{.55f, .36f, .2f, .15f, 10, 0};
        }
    }

    static Mesh build(int code) {
        int t = code / 100, i = code % 100;
        if (t == 2 && i == 0) return Model3DActivity.tasse();
        if (t == 2 && i == 3) return Model3DActivity.cube();
        if (t == 2 && i == 4) return Model3DActivity.maison();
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
