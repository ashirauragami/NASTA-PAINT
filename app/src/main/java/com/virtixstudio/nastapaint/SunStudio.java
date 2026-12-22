package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;

final class SunStudio {
    static void start(Activity a, DrawingView dv) {
        Bitmap comp = dv.exportBitmap();
        if (comp == null) return;
        final Bitmap src = Bitmap.createBitmap(comp.getWidth(), comp.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(src);
        cv.drawColor(Color.WHITE);
        cv.drawBitmap(comp, 0, 0, null);
        float k = Math.min(1f, 600f / Math.max(src.getWidth(), src.getHeight()));
        final Bitmap small = Bitmap.createScaledBitmap(src, Math.round(src.getWidth() * k), Math.round(src.getHeight() * k), true);

        final ArrayList<float[]> suns = new ArrayList<>();
        suns.add(new float[]{0.2f, 0.15f});
        final float[] tap = {-1, -1};
        final int[] color = {0xFFF2C6A0};
        final int[] mode = {0};
        final Bitmap[] preview = {null};

        final View view = new View(a) {
            final RectF r = new RectF();
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            int drag = -1;

            @Override
            protected void onDraw(Canvas c) {
                float e = 0.9f * Math.min(getWidth() / (float) small.getWidth(), getHeight() / (float) small.getHeight());
                float w = small.getWidth() * e, h = small.getHeight() * e;
                r.set((getWidth() - w) / 2, (getHeight() - h) / 2, (getWidth() + w) / 2, (getHeight() + h) / 2);
                c.drawBitmap(small, null, r, p);
                if (preview[0] != null) c.drawBitmap(preview[0], null, r, p);
                p.setColor(0xFFFFB300);
                for (float[] s : suns) c.drawCircle(r.left + s[0] * r.width(), r.top + s[1] * r.height(), 30, p);
                p.setColor(Color.BLACK);
            }

            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                float x = (ev.getX() - r.left) / r.width(), y = (ev.getY() - r.top) / r.height();
                if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                    drag = -1;
                    for (int i = 0; i < suns.size(); i++) {
                        float dx = (x - suns.get(i)[0]) * r.width(), dy = (y - suns.get(i)[1]) * r.height();
                        if (dx * dx + dy * dy < 70 * 70) drag = i;
                    }
                } else if (ev.getAction() == MotionEvent.ACTION_MOVE && drag >= 0) {
                    suns.get(drag)[0] = x;
                    suns.get(drag)[1] = y;
                    invalidate();
                } else if (ev.getAction() == MotionEvent.ACTION_UP) {
                    if (drag < 0 && x >= 0 && x < 1 && y >= 0 && y < 1) {
                        tap[0] = x;
                        tap[1] = y;
                    }
                    preview[0] = render(small, tap, suns, color[0], mode[0]);
                    invalidate();
                }
                return true;
            }
        };

        final Dialog d = new Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF1A1A1A);
        root.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
        final Runnable maj = () -> {
            preview[0] = render(small, tap, suns, color[0], mode[0]);
            view.invalidate();
        };
        LinearLayout colors = row(a, root), tools = row(a, root);
        String[] noms = {"Peau", "Peau foncée", "Cheveux", "Rouge", "Bleu", "Vert"};
        int[] vals = {0xFFF2C6A0, 0xFF8D5524, 0xFF4A3020, 0xFFD64545, 0xFF4A78D0, 0xFF5DA85D};
        for (int i = 0; i < noms.length; i++) {
            final int v = vals[i];
            button(a, colors, noms[i], () -> { color[0] = v; mode[0] = 0; maj.run(); });
        }
        String[] modes = {"Couleur", "Points", "Lignes", "Grille", "Hachures"};
        for (int i = 0; i < modes.length; i++) {
            final int m = i;
            button(a, tools, modes[i], () -> { mode[0] = m; maj.run(); });
        }
        button(a, tools, "+ Soleil", () -> { if (suns.size() < 3) suns.add(new float[]{0.8f, 0.15f}); maj.run(); });
        button(a, tools, "- Soleil", () -> { if (suns.size() > 1) suns.remove(suns.size() - 1); maj.run(); });
        button(a, tools, "Poser", () -> {
            Bitmap full = render(src, tap, suns, color[0], mode[0]);
            boolean ok = full != null && dv.addImageLayer("Lumière", full);
            Toast.makeText(a, ok ? "Calque posé" : "Touche d'abord une zone", Toast.LENGTH_SHORT).show();
        });
        button(a, tools, "Fermer", d::dismiss);
        d.setContentView(root);
        d.show();
    }

    private static LinearLayout row(Activity a, LinearLayout root) {
        HorizontalScrollView s = new HorizontalScrollView(a);
        LinearLayout l = new LinearLayout(a);
        s.addView(l);
        root.addView(s);
        return l;
    }

    private static void button(Activity a, LinearLayout l, String t, Runnable r) {
        Button b = new Button(a);
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        l.addView(b);
    }

    private static int mix(int a, int b, float t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    private static float light(int x, int y, int w, int h, ArrayList<float[]> suns) {
        float sum = 0, big = Math.max(w, h);
        for (float[] s : suns) {
            float dx = (x - s[0] * w) / big, dy = (y - s[1] * h) / big;
            sum += 1f / (1f + 4f * (dx * dx + dy * dy));
        }
        return sum;
    }

    private static Bitmap render(Bitmap src, float[] tap, ArrayList<float[]> suns, int color, int mode) {
        if (tap[0] < 0) return null;
        try {
            int w = src.getWidth(), h = src.getHeight(), n = w * h;
            int[] px = new int[n], stack = new int[n];
            src.getPixels(px, 0, w, 0, 0, w, h);
            boolean[] zone = new boolean[n];
            int start = (int) (tap[1] * h) * w + (int) (tap[0] * w), top = 0;
            if (dark(px[start])) return null;
            zone[start] = true;
            stack[top++] = start;
            while (top > 0) {
                int i = stack[--top], x = i % w;
                int[] near = {x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, i - w, i + w};
                for (int j : near) {
                    if (j >= 0 && j < n && !zone[j] && !dark(px[j])) {
                        zone[j] = true;
                        stack[top++] = j;
                    }
                }
            }
            float lo = 1e9f, hi = -1e9f;
            for (int i = 0; i < n; i++) {
                if (!zone[i]) continue;
                float l = light(i % w, i / w, w, h, suns);
                lo = Math.min(lo, l);
                hi = Math.max(hi, l);
            }
            int shade = mix(color, Color.BLACK, 0.45f), bright = mix(color, Color.WHITE, 0.35f);
            int cell = Math.max(4, w / 180);
            int[] out = new int[n];
            for (int i = 0; i < n; i++) {
                if (!zone[i]) continue;
                int x = i % w, y = i / w;
                float t = hi > lo ? (light(x, y, w, h, suns) - lo) / (hi - lo) : 1f;
                if (mode == 0) {
                    out[i] = t < 0.5f ? mix(shade, color, t * 2) : mix(color, bright, t * 2 - 1);
                } else {
                    float nuit = 1f - t;
                    int dx = x % cell - cell / 2, dy = y % cell - cell / 2;
                    boolean noir = mode == 1 ? dx * dx + dy * dy < nuit * cell * cell * 0.4f
                            : mode == 2 ? (x + y) % cell < nuit * cell * 0.7f
                            : mode == 3 ? x % cell < nuit * cell * 0.35f || y % cell < nuit * cell * 0.35f : hachure(x, y, cell, nuit);
                    out[i] = noir ? Color.BLACK : Color.WHITE;
                }
            }
            return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    private static boolean hachure(int x, int y, int c, float n) {
        int l = Math.max(1, c / 5);
        return n > 0.25f && (x + y) % c < l || n > 0.55f && Math.floorMod(x - y, c) < l || n > 0.8f && y % c < l;
    }

    private static boolean dark(int c) {
        return Color.red(c) + Color.green(c) + Color.blue(c) < 384;
    }
}
