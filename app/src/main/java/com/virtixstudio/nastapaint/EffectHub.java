package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.Window;
import android.widget.*;
import java.util.*;

final class EffectHub {
    private static final String[] TABS = {"Favoris", "Trames", "Onomatopées", "Bulles", "Effets"};
    private static int current = 1;
    private final Activity a;
    private final SharedPreferences prefs;
    private final List<Integer> tabs = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private final List<Runnable> actions = new ArrayList<>();
    private Dialog dialog;
    private LinearLayout bar;
    private GridLayout grid;

    EffectHub(Activity a) {
        this.a = a;
        prefs = a.getSharedPreferences("effect_hub", 0);
    }

    void add(int tab, String name, Runnable action) {
        tabs.add(tab);
        names.add(name);
        actions.add(action);
    }

    void show() {
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF1C1C1E);
        bar = new LinearLayout(a);
        HorizontalScrollView h = new HorizontalScrollView(a);
        h.addView(bar);
        root.addView(h);
        grid = new GridLayout(a);
        grid.setColumnCount(3);
        ScrollView s = new ScrollView(a);
        s.addView(grid);
        root.addView(s);
        render();
        dialog.setContentView(root);
        dialog.show();
        dialog.getWindow().setGravity(Gravity.BOTTOM);
        dialog.getWindow().setLayout(-1, a.getResources().getDisplayMetrics().heightPixels / 2);
    }

    private TextView label(String text, int color, int size) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER);
        t.setPadding(28, 20, 28, 20);
        return t;
    }

    private void render() {
        bar.removeAllViews();
        grid.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            TextView t = label(TABS[i], i == current ? 0xFF4A9EFF : 0xFFFFFFFF, 15);
            if (i == 0) { t.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_hub_star, 0, 0, 0); t.setCompoundDrawablePadding(8); }
            t.setOnClickListener(v -> { current = n; render(); });
            bar.addView(t);
        }
        Set<String> pins = new HashSet<>(prefs.getStringSet("pins", new HashSet<String>()));
        int cell = a.getResources().getDisplayMetrics().widthPixels / 3;
        for (int i = 0; i < names.size(); i++) {
            final String name = names.get(i);
            final Runnable action = actions.get(i);
            boolean pinned = pins.contains(name);
            if (current == 0 ? !pinned : tabs.get(i) != current) continue;
            LinearLayout tile = new LinearLayout(a);
            tile.setOrientation(LinearLayout.VERTICAL);
            ImageView pin = new ImageView(a); pin.setImageResource(R.drawable.ic_hub_pin); pin.setPadding(12, 12, 12, 12);
            pin.setAlpha(pinned ? 1f : 0.25f);
            pin.setScaleType(ImageView.ScaleType.FIT_END);
            pin.setOnClickListener(v -> {
                if (!pins.remove(name)) pins.add(name);
                prefs.edit().putStringSet("pins", new HashSet<>(pins)).apply();
                render();
            });
            tile.addView(pin, new LinearLayout.LayoutParams(-1, (int) (34 * a.getResources().getDisplayMetrics().density)));
            tile.addView(label(name, 0xFFFFFFFF, 13), new LinearLayout.LayoutParams(-1, -2));
            tile.setOnClickListener(v -> { dialog.dismiss(); action.run(); });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cell;
            grid.addView(tile, lp);
        }
        if (current == 0 && grid.getChildCount() == 0) {
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(0), GridLayout.spec(0, 3));
            lp.width = cell * 3;
            grid.addView(label("Touche la punaise d’un outil pour l’ajouter ici", 0xFF999999, 14), lp);
        }
    }
}
