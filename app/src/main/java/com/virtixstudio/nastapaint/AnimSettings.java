package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.IOException;

/** Paramètres d'animation façon ibis : vitesse, lecture, pelure d'oignon. */
final class AnimSettings {
    interface Chg {
        void on(int v);
    }

    static final int PLAY_LOOP = 0;
    static final int ONION_NONE = 0;
    static final int ONION_BOTH = 1;
    static final int ONION_PAST = 2;
    static final int ONION_FUTURE = 3;
    private static final int[] COLORS = {
        0xFFFF0000, 0xFFE05050, 0xFFFFA000, 0xFF00C800, 0xFF3A74D6, 0xFF9B30FF
    };
    private static final int FG = 0xFFFFFFFF;
    private static final int BG = 0xFF3C3C3C;
    private static final int DARK = 0xFF2A2A2A;

    private AnimSettings() {
    }

    /** Applique les réglages enregistrés à la vue. */
    static void apply(Context c, AnimationView v) {
        SharedPreferences sp = c.getSharedPreferences("nasta", Context.MODE_PRIVATE);
        int mode = sp.getInt("an_mode", ONION_BOTH);
        int n = sp.getInt("an_count", 1);
        v.setOnion(mode != ONION_NONE);
        v.setOnionConfig(
                mode == ONION_BOTH || mode == ONION_PAST ? n : 0,
                mode == ONION_BOTH || mode == ONION_FUTURE ? n : 0,
                sp.getInt("an_a1", 50) * 255 / 100,
                sp.getInt("an_a2", 50) * 255 / 100,
                sp.getInt("an_cp", 0xFFE05050),
                sp.getInt("an_cf", 0xFF3A74D6));
        v.setPlayMode(sp.getInt("an_play", PLAY_LOOP));
    }

    static void show(final Activity a, final AnimationView v, final Project p,
                     final ProjectStore store, final Runnable after, final Runnable hold) {
        final SharedPreferences sp = a.getSharedPreferences("nasta", Context.MODE_PRIVATE);
        final float d = a.getResources().getDisplayMetrics().density;
        final Runnable changed = new Runnable() {
            @Override
            public void run() {
                apply(a, v);
            }
        };
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (16 * d), (int) (4 * d), (int) (16 * d), (int) (16 * d));
        box.setBackgroundColor(BG);

        box.addView(slider(a, "Images par seconde", 1, 60, p.fps, "", new Chg() {
            @Override
            public void on(int val) {
                p.fps = val;
                v.stop();
                v.getClip().fps = val;
                after.run();
            }
        }));

        box.addView(section(a, "Options de lecture"));
        box.addView(seg(a, new String[]{"Boucle", "Aller-retour", "Une fois"},
                sp.getInt("an_play", PLAY_LOOP), new Chg() {
                    @Override
                    public void on(int val) {
                        sp.edit().putInt("an_play", val).apply();
                        changed.run();
                    }
                }));

        box.addView(section(a, "Pelure d'oignon"));
        box.addView(seg(a, new String[]{"Aucun", "Les deux", "Passé", "Avenir"},
                sp.getInt("an_mode", ONION_BOTH), new Chg() {
                    @Override
                    public void on(int val) {
                        sp.edit().putInt("an_mode", val).apply();
                        changed.run();
                    }
                }));
        box.addView(slider(a, "Nombre de pelures d'oignon", 1, 5, sp.getInt("an_count", 1), "",
                new Chg() {
                    @Override
                    public void on(int val) {
                        sp.edit().putInt("an_count", val).apply();
                        changed.run();
                    }
                }));
        box.addView(slider(a, "Première opacité", 0, 100, sp.getInt("an_a1", 50), "%", new Chg() {
            @Override
            public void on(int val) {
                sp.edit().putInt("an_a1", val).apply();
                changed.run();
            }
        }));
        box.addView(slider(a, "Dernière opacité", 0, 100, sp.getInt("an_a2", 50), "%", new Chg() {
            @Override
            public void on(int val) {
                sp.edit().putInt("an_a2", val).apply();
                changed.run();
            }
        }));
        box.addView(colors(a, "Couleur du passé", "an_cp", sp, 0xFFE05050, changed));
        box.addView(colors(a, "Couleur du futur", "an_cf", sp, 0xFF3A74D6, changed));

        TextView holdBtn = text(a, "Durée de l'image courante…", 16);
        holdBtn.setGravity(Gravity.CENTER);
        holdBtn.setBackgroundColor(DARK);
        holdBtn.setPadding(0, (int) (12 * d), 0, (int) (12 * d));
        holdBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                hold.run();
            }
        });
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hp.topMargin = (int) (18 * d);
        box.addView(holdBtn, hp);

        ScrollView sv = new ScrollView(a);
        sv.setBackgroundColor(BG);
        sv.addView(box);

        TextView tt = text(a, "Paramètres d'animation", 20);
        tt.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (6 * d));

        AlertDialog dlg = new AlertDialog.Builder(a)
                .setCustomTitle(tt)
                .setView(sv)
                .setPositiveButton("OK", null)
                .create();
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface x) {
                try {
                    store.save(p);
                } catch (IOException ignore) {
                    // La vitesse reste appliquée à l'écran même si l'écriture échoue.
                }
            }
        });
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(BG));
        }
    }

    private static TextView text(Context c, String s, int sp) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(FG);
        return t;
    }

    private static View section(Context c, String s) {
        float d = c.getResources().getDisplayMetrics().density;
        TextView t = text(c, s, 18);
        t.setTextColor(0xFFB8B8B8);
        t.setPadding(0, (int) (20 * d), 0, 0);
        return t;
    }

    private static View slider(Context c, String name, final int min, int max, int value,
                               final String unit, final Chg l) {
        float d = c.getResources().getDisplayMetrics().density;
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, (int) (12 * d), 0, 0);
        LinearLayout head = new LinearLayout(c);
        final TextView val = text(c, value + unit, 14);
        head.addView(text(c, name, 16),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(val);
        col.addView(head);
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final SeekBar sb = new SeekBar(c);
        sb.setMax(max - min);
        sb.setProgress(value - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int pr, boolean user) {
                val.setText((pr + min) + unit);
                if (user) {
                    l.on(pr + min);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        int sz = (int) (34 * d);
        row.addView(round(c, "−", step(sb, min, -1, val, unit, l)), new LinearLayout.LayoutParams(sz, sz));
        row.addView(sb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(round(c, "+", step(sb, min, 1, val, unit, l)), new LinearLayout.LayoutParams(sz, sz));
        col.addView(row);
        return col;
    }

    private static View.OnClickListener step(final SeekBar sb, final int min, final int dir,
                                             final TextView val, final String unit, final Chg l) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View x) {
                int nv = Math.max(min, Math.min(sb.getMax() + min, sb.getProgress() + min + dir));
                sb.setProgress(nv - min);
                val.setText(nv + unit);
                l.on(nv);
            }
        };
    }

    private static View round(Context c, String s, View.OnClickListener l) {
        TextView t = text(c, s, 18);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFF000000);
        t.setBackground(g);
        t.setOnClickListener(l);
        return t;
    }

    private static View seg(Context c, String[] labels, int sel, final Chg l) {
        float d = c.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(c);
        row.setPadding(0, (int) (8 * d), 0, 0);
        final TextView[] tv = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView t = text(c, labels[i], 14);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, (int) (10 * d), 0, (int) (10 * d));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View x) {
                    paint(tv, idx);
                    l.on(idx);
                }
            });
            tv[i] = t;
            row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        paint(tv, sel);
        return row;
    }

    private static void paint(TextView[] tv, int sel) {
        for (int i = 0; i < tv.length; i++) {
            boolean on = i == sel;
            tv[i].setBackgroundColor(on ? 0xFFFFFFFF : DARK);
            tv[i].setTextColor(on ? 0xFF1B1C1F : FG);
        }
    }

    private static View colors(Context c, String name, final String key, final SharedPreferences sp,
                               final int def, final Runnable changed) {
        final float d = c.getResources().getDisplayMetrics().density;
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, (int) (14 * d), 0, 0);
        col.addView(text(c, name, 16));
        LinearLayout row = new LinearLayout(c);
        final TextView[] sw = new TextView[COLORS.length];
        for (int i = 0; i < COLORS.length; i++) {
            final int color = COLORS[i];
            TextView t = new TextView(c);
            sw[i] = t;
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View x) {
                    sp.edit().putInt(key, color).apply();
                    mark(sw, sp.getInt(key, def), d);
                    changed.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (40 * d), (int) (32 * d));
            lp.setMargins(0, (int) (6 * d), (int) (8 * d), 0);
            row.addView(t, lp);
        }
        mark(sw, sp.getInt(key, def), d);
        col.addView(row);
        return col;
    }

    private static void mark(TextView[] sw, int cur, float d) {
        for (int i = 0; i < sw.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(COLORS[i]);
            boolean on = COLORS[i] == cur;
            g.setStroke((int) ((on ? 3 : 1) * d), on ? 0xFFFFFFFF : 0xFF777777);
            sw[i].setBackground(g);
        }
    }
}
