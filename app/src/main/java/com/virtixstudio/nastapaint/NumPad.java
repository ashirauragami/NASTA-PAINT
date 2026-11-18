package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

public class NumPad {

    public interface OnValue {
        void onValue(int v);
    }

    private static GradientDrawable box(int fill, int stroke, float d, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setStroke(Math.round(2 * d), stroke);
        g.setCornerRadius(radius * d);
        return g;
    }

    public static void show(Activity a, String title, int current, final int min, final int max,
                            final String unit, final OnValue cb) {
        final float d = a.getResources().getDisplayMetrics().density;
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Math.round(14 * d);
        root.setPadding(pad, pad, pad, pad);
        root.setBackground(box(0xFF000000, 0xFFFFFFFF, d, 18));

        TextView tt = new TextView(a);
        tt.setText(title);
        tt.setTextColor(0xFFFFFFFF);
        tt.setTextSize(14f);
        tt.setTypeface(Typeface.DEFAULT_BOLD);
        tt.setGravity(Gravity.CENTER);
        root.addView(tt, new LinearLayout.LayoutParams(-1, -2));

        final TextView screen = new TextView(a);
        screen.setTextColor(0xFF000000);
        screen.setTextSize(30f);
        screen.setTypeface(Typeface.DEFAULT_BOLD);
        screen.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        screen.setPadding(Math.round(14 * d), 0, Math.round(14 * d), 0);
        screen.setBackground(box(0xFFFFFFFF, 0xFFFFFFFF, d, 14));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, Math.round(60 * d));
        sl.topMargin = Math.round(10 * d);
        root.addView(screen, sl);

        TextView hint = new TextView(a);
        hint.setText(min + " – " + max + (unit.isEmpty() ? "" : " " + unit));
        hint.setTextColor(0xFFAAAAAA);
        hint.setTextSize(11f);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = Math.round(4 * d);
        hl.bottomMargin = Math.round(8 * d);
        root.addView(hint, hl);

        final StringBuilder buf = new StringBuilder(String.valueOf(current));
        final boolean[] fresh = {true};
        final Runnable refresh = () -> screen.setText(buf.toString() + (unit.isEmpty() ? "" : " " + unit));
        refresh.run();

        final String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"\u232B", "0", "OK"}};
        for (String[] row : rows) {
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (final String k : row) {
                TextView key = new TextView(a);
                key.setText(k);
                key.setGravity(Gravity.CENTER);
                key.setTextSize(20f);
                key.setTypeface(Typeface.DEFAULT_BOLD);
                boolean ok = k.equals("OK");
                key.setTextColor(ok ? 0xFF000000 : 0xFFFFFFFF);
                key.setBackground(box(ok ? 0xFFFFFFFF : 0xFF000000, 0xFFFFFFFF, d, 14));
                key.setOnClickListener(v -> {
                    if (k.equals("OK")) {
                        if (buf.length() > 0) {
                            int val;
                            try {
                                val = Integer.parseInt(buf.toString());
                            } catch (NumberFormatException e) {
                                val = min;
                            }
                            cb.onValue(Math.max(min, Math.min(max, val)));
                        }
                        dlg.dismiss();
                    } else if (k.equals("\u232B")) {
                        if (buf.length() > 0) {
                            buf.deleteCharAt(buf.length() - 1);
                        }
                        fresh[0] = false;
                        refresh.run();
                    } else {
                        if (fresh[0]) {
                            buf.setLength(0);
                            fresh[0] = false;
                        }
                        if (buf.length() < 4) {
                            buf.append(k);
                        }
                        refresh.run();
                    }
                });
                if (k.equals("\u232B")) {
                    key.setOnLongClickListener(v -> {
                        buf.setLength(0);
                        fresh[0] = false;
                        refresh.run();
                        return true;
                    });
                }
                LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(0, Math.round(54 * d), 1f);
                kl.setMargins(Math.round(4 * d), Math.round(4 * d), Math.round(4 * d), Math.round(4 * d));
                line.addView(key, kl);
            }
            root.addView(line, new LinearLayout.LayoutParams(-1, -2));
        }

        dlg.setContentView(root, new ViewGroup.LayoutParams(Math.round(270 * d), -2));
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        dlg.show();
    }
}
