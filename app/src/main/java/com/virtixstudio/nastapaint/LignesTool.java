package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.*;
import android.view.*;
import android.widget.*;

final class LignesTool {
    private static final String[] MODES = {"Focus", "Parallèles", "Croisées", "Explosion"};
    private static final String[] NOMS = {"X", "Y", "Taille", "Longueur", "Nombre", "Épaisseur", "Angle"};
    private final int[] val = {50, 50, 35, 50, 40, 30, 0};
    private final int[] max = {100, 100, 100, 100, 100, 100, 360};
    private int mode = 0;

    static void start(Activity a, DrawingView dv) {
        if (dv.importPageW() <= 0 || dv.importPageH() <= 0) return;
        new LignesTool().ouvrir(a, dv);
    }

    private void ouvrir(final Activity a, final DrawingView dv) {
        final int pw = dv.importPageW(), ph = dv.importPageH();
        final ViewGroup par = (ViewGroup) dv.getParent();
        final ViewGroup root = a.findViewById(android.R.id.content);
        final SeekBar[] barres = new SeekBar[NOMS.length];
        final View apercu = new View(a) {
            @Override protected void onDraw(Canvas c) {
                c.concat(dv.importViewMatrix());
                c.clipRect(0, 0, pw, ph);
                dessiner(c, pw, ph);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                Matrix inv = new Matrix();
                dv.importViewMatrix().invert(inv);
                float[] p = {e.getX(), e.getY()};
                inv.mapPoints(p);
                barres[0].setProgress(Math.round(100 * p[0] / pw));
                barres[1].setProgress(Math.round(100 * p[1] / ph));
                return true;
            }
        };
        par.addView(apercu, par.indexOfChild(dv) + 1, new ViewGroup.LayoutParams(-1, -1));
        PanelTool.barres(a, false);

        final LinearLayout bloc = new LinearLayout(a);
        bloc.setOrientation(LinearLayout.VERTICAL);
        bloc.setBackgroundColor(0xF21A1A1A);
        bloc.setPadding(24, 8, 24, 16);
        bloc.setClickable(true);
        LinearLayout haut = new LinearLayout(a);
        Button non = new Button(a), type = new Button(a), ok = new Button(a);
        non.setText("✕");
        type.setText(MODES[mode]);
        type.setAllCaps(false);
        ok.setText("✓");
        haut.addView(non);
        haut.addView(type, new LinearLayout.LayoutParams(0, -2, 1f));
        haut.addView(ok);
        bloc.addView(haut);
        for (int i = 0; i < NOMS.length; i++) {
            final int k = i;
            LinearLayout l = new LinearLayout(a);
            TextView n = new TextView(a);
            n.setText(NOMS[i]);
            n.setTextColor(Color.WHITE);
            l.addView(n, new LinearLayout.LayoutParams((int) (80 * a.getResources().getDisplayMetrics().density), -2));
            barres[i] = new SeekBar(a);
            barres[i].setMax(max[i]);
            barres[i].setProgress(val[i]);
            barres[i].setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int v, boolean u) {
                    val[k] = v;
                    apercu.invalidate();
                }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            l.addView(barres[i], new LinearLayout.LayoutParams(0, -2, 1f));
            bloc.addView(l);
        }
        root.addView(bloc, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        final Runnable fermer = () -> {
            par.removeView(apercu);
            root.removeView(bloc);
            PanelTool.barres(a, true);
        };
        type.setOnClickListener(v -> {
            mode = (mode + 1) % MODES.length;
            type.setText(MODES[mode]);
            apercu.invalidate();
        });
        non.setOnClickListener(v -> fermer.run());
        ok.setOnClickListener(v -> {
            Bitmap b = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
            dessiner(new Canvas(b), pw, ph);
            if (dv.addImageLayer("Lignes " + MODES[mode], b)) fermer.run();
            else Toast.makeText(a, "Impossible d'ajouter le calque.", Toast.LENGTH_SHORT).show();
        });
    }

    private void dessiner(Canvas c, int pw, int ph) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.BLACK);
        java.util.Random h = new java.util.Random(7);
        float diag = (float) Math.hypot(pw, ph);
        float x = pw * val[0] / 100f, y = ph * val[1] / 100f;
        float vide = diag * val[2] / 250f, lon = diag * (0.1f + val[3] / 100f);
        int n = 20 + val[4] * 3;
        float ep = diag * (0.0005f + val[5] / 8000f);
        for (int i = 0; i < n; i++) {
            float e = ep * (0.4f + h.nextFloat());
            if (mode == 0 || mode == 3) {
                double a = Math.toRadians(val[6]) + h.nextDouble() * Math.PI * 2;
                float r = vide * (1f + h.nextFloat() * 0.4f);
                float fin = mode == 0 ? diag * 1.5f : r + lon * (0.3f + h.nextFloat() * 0.7f);
                float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
                trait(c, p, x + cos * r, y + sin * r, x + cos * fin, y + sin * fin, mode == 0 ? e * 3 : e * 2);
            } else {
                double a = Math.toRadians(val[6]) + (mode == 2 && i % 2 == 1 ? Math.PI / 2 : 0);
                float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
                float cote = (h.nextFloat() - 0.5f) * diag * (0.2f + val[2] / 80f);
                float long_ = (h.nextFloat() - 0.5f) * diag * 0.8f;
                float cx = x - sin * cote + cos * long_, cy = y + cos * cote + sin * long_;
                float demi = lon * (0.2f + h.nextFloat() * 0.5f) / 2f;
                trait(c, p, cx - cos * demi, cy - sin * demi, cx + cos * demi, cy + sin * demi, e * 2);
            }
        }
    }

    private void trait(Canvas c, Paint p, float x1, float y1, float x2, float y2, float e) {
        float dx = x2 - x1, dy = y2 - y1;
        float d = Math.max(1f, (float) Math.hypot(dx, dy));
        float nx = -dy / d * e / 2f, ny = dx / d * e / 2f;
        Path t = new Path();
        t.moveTo(x1, y1);
        t.lineTo(x2 + nx, y2 + ny);
        t.lineTo(x2 - nx, y2 - ny);
        t.close();
        c.drawPath(t, p);
    }
}
