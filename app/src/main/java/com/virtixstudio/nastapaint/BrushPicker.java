package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Random;

/** Liste des pinceaux : la forme en grand, le nom en petit dessous. */
final class BrushPicker {

    private BrushPicker() {
    }

    static void show(final Activity a, final DrawingView view) {
        final List<Brush> all = BrushLibrary.all();
        final float d = a.getResources().getDisplayMetrics().density;
        final int pw = Math.round(300 * d);
        final int ph = Math.round(64 * d);
        final LruCache<Integer, Bitmap> cache = new LruCache<>(40);
        final AlertDialog[] dlg = new AlertDialog[1];
        final boolean gommeOn = view.isEraser();
        final int[] ord = BrushLibrary.order();
        int selTmp = 0;
        for (int q = 0; q < ord.length; q++) {
            if (ord[q] == view.getBrush()) { selTmp = q + 1; }
        }
        final int sel = selTmp;
        final int[][] shown = { catList(all, ord, 0) };

        GridView grid = new GridView(a);
        grid.setNumColumns(1);
        grid.setHorizontalSpacing(Math.round(8 * d));
        grid.setVerticalSpacing(Math.round(10 * d));
        grid.setPadding(Math.round(12 * d), Math.round(8 * d),
                Math.round(12 * d), Math.round(8 * d));
        grid.setClipToPadding(false);

        grid.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return shown[0].length;
            }

            @Override
            public Object getItem(int i) {
                return i;
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int i, View cv, ViewGroup parent) {
                LinearLayout cell;
                ImageView img;
                TextView name;
                if (cv == null) {
                    cell = new LinearLayout(a);
                    cell.setOrientation(LinearLayout.VERTICAL);
                    img = new ImageView(a);
                    img.setScaleType(ImageView.ScaleType.FIT_XY);
                    cell.addView(img, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ph));
                    name = new TextView(a);
                    name.setTextSize(11f);
                    name.setTextColor(0xFFFFFFFF);
                    name.setGravity(Gravity.CENTER);
                    name.setSingleLine(true);
                    name.setPadding(0, Math.round(3 * d), 0, 0);
                    cell.addView(name, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                } else {
                    cell = (LinearLayout) cv;
                    img = (ImageView) cell.getChildAt(0);
                    name = (TextView) cell.getChildAt(1);
                }

                final int p = shown[0][i];
                Bitmap bmp = cache.get(p);
                if (bmp == null) {
                    bmp = render(p == 0 ? null : all.get(ord[p - 1]), pw, ph);
                    cache.put(p, bmp);
                }
                img.setImageBitmap(bmp);
                img.setRotation(gommeOn ? 180f : 0f);
                name.setText(p == 0 ? "Stylo lisse (classique)" : all.get(ord[p - 1]).name);
                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setCornerRadius(10 * d);
                bg.setColor(p == sel ? 0x22FFFFFF : 0);
                bg.setStroke(p == sel ? Math.round(2 * d) : 0, 0xFF4DA3FF);
                cell.setBackground(bg);
                cell.setPadding(Math.round(6 * d), Math.round(4 * d), Math.round(6 * d), Math.round(4 * d));
                return cell;
            }
        });

        grid.setOnItemClickListener((p, v, pos, id) -> {
            int pp = shown[0][pos];
            view.setBrush(pp == 0 ? -1 : ord[pp - 1]);
            if (dlg[0] != null) {
                dlg[0].dismiss();
            }
        });

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        int pd = Math.round(10 * d);
        root.setPadding(pd, pd, pd, pd);
        android.graphics.drawable.GradientDrawable rb = new android.graphics.drawable.GradientDrawable();
        rb.setColor(0xFF55555A);
        rb.setCornerRadius(16 * d);
        root.setBackground(rb);
        TextView head = new TextView(a);
        head.setText("Pinceaux (" + all.size() + ")");
        head.setTextColor(0xFFFFFFFF);
        head.setTextSize(14f);
        head.setPadding(0, 0, 0, Math.round(6 * d));
        root.addView(head);
        ImageView cur = new ImageView(a);
        cur.setScaleType(ImageView.ScaleType.FIT_XY);
        cur.setImageBitmap(render(sel == 0 ? null : all.get(ord[sel - 1]), pw, ph));
        cur.setRotation(gommeOn ? 180f : 0f);
        root.addView(cur, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(56 * d)));
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout side = new LinearLayout(a);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setBackgroundColor(0xFF000000);
        final BaseAdapter ad = (BaseAdapter) grid.getAdapter();
        final TextView[] tabs = new TextView[CATS.length];
        for (int c = 0; c < CATS.length; c++) {
            final int ci = c;
            TextView t = new TextView(a);
            t.setText(CAT_ICONS[c] + "\n" + CATS[c]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(10f);
            t.setPadding(0, Math.round(12 * d), 0, Math.round(12 * d));
            t.setTextColor(c == 0 ? 0xFF4DA3FF : 0xFFFFFFFF);
            t.setOnClickListener(v -> {
                shown[0] = catList(all, ord, ci);
                ad.notifyDataSetChanged();
                grid.setSelection(0);
                for (int k = 0; k < tabs.length; k++) {
                    tabs[k].setTextColor(k == ci ? 0xFF4DA3FF : 0xFFFFFFFF);
                }
            });
            tabs[c] = t;
            side.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.addView(side);
        body.addView(sv, new LinearLayout.LayoutParams(Math.round(72 * d), ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(grid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(sliderRow(a, view, true));
        root.addView(sliderRow(a, view, false));
        dlg[0] = new AlertDialog.Builder(a).setView(root).create();
        dlg[0].show();
        android.view.Window w = dlg[0].getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.96f), (int) (a.getResources().getDisplayMetrics().heightPixels * 0.6f));
            android.view.WindowManager.LayoutParams lp = w.getAttributes();
            lp.y = Math.round(56 * a.getResources().getDisplayMetrics().density);
            w.setAttributes(lp);
        }
        grid.post(() -> grid.setSelection(sel));
        root.post(() -> { root.setTranslationY(root.getHeight()); root.animate().translationY(0).setDuration(220).start(); });
    }

    private static final String[] CATS = {"Tout", "Simple", "Croquis", "BD", "Encre", "Aérographe", "Aquarelle", "Formes"};
    private static final String[] CAT_ICONS = {"▦", "✎", "✏", "▤", "✒", "☁", "💧", "★"};
    private static final String[][] CAT_KEYS = {
        null,
        {"stylo", "feutre", "marqueur", "gel"},
        {"crayon", "fusain", "pastel", "craie"},
        {"g-pen", "maru", "mapping", "contour", "cheveux"},
        {"encre", "plume", "calligraphie"},
        {"aérographe", "spray", "poussière"},
        {"aquarelle", "lavis", "pinceau", "huile", "acrylique"}
    };

    private static boolean match(String nm, int c) {
        for (String k : CAT_KEYS[c]) {
            if (nm.contains(k)) { return true; }
        }
        return false;
    }

    private static int[] catList(List<Brush> all, int[] ord, int cat) {
        int n = ord.length + 1;
        int[] tmp = new int[n];
        int k = 0;
        for (int q = 0; q < n; q++) {
            boolean ok;
            if (cat == 0) {
                ok = true;
            } else if (q == 0) {
                ok = cat == 1;
            } else {
                String nm = all.get(ord[q - 1]).name.toLowerCase();
                if (cat == CATS.length - 1) {
                    ok = true;
                    for (int c = 1; c < CATS.length - 1 && ok; c++) {
                        if (match(nm, c)) { ok = false; }
                    }
                } else {
                    ok = match(nm, cat);
                }
            }
            if (ok) { tmp[k++] = q; }
        }
        return java.util.Arrays.copyOf(tmp, k);
    }

    private static View sliderRow(final Activity a, final DrawingView view, final boolean size) {
        final float d = a.getResources().getDisplayMetrics().density;
        final android.widget.SeekBar main = a.findViewById(size ? R.id.seekSize : R.id.seekOpacity);
        final TextView mainTxt = a.findViewById(size ? R.id.textSize : R.id.textOpacity);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(a);
        t.setText(size ? "Épaisseur" : "Opacité");
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(12f);
        row.addView(t, new LinearLayout.LayoutParams(Math.round(70 * d), ViewGroup.LayoutParams.WRAP_CONTENT));
        final TextView val = new TextView(a);
        val.setTextColor(0xFFFFFFFF);
        val.setTextSize(12f);
        val.setGravity(Gravity.END);
        final int p0 = main.getProgress();
        val.setText(size ? (p0 + 1) + " px" : Math.max(1, p0) + " %");
        android.widget.SeekBar sb = new android.widget.SeekBar(a);
        sb.setMax(main.getMax());
        sb.setProgress(p0);
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar b, int p, boolean u) {
                if (!u) { return; }
                if (size) {
                    int px = p + 1;
                    view.setSize(px);
                    mainTxt.setText(a.getString(R.string.size_value, px));
                    val.setText(px + " px");
                } else {
                    int pct = Math.max(1, p);
                    view.setToolOpacity(Math.round(pct * 255f / 100f));
                    mainTxt.setText(pct + " %");
                    val.setText(pct + " %");
                }
                main.setProgress(p);
            }
            @Override
            public void onStartTrackingTouch(android.widget.SeekBar b) { }
            @Override
            public void onStopTrackingTouch(android.widget.SeekBar b) { }
        });
        row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(val, new LinearLayout.LayoutParams(Math.round(56 * d), ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    /** Dessine un trait en S avec le pinceau demandé (null = stylo lisse). */
    private static Bitmap render(Brush b, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);

        final int n = 80;
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            float t = i / (float) (n - 1);
            xs[i] = w * (0.12f + 0.76f * t);
            ys[i] = h * 0.5f + (float) Math.sin(t * Math.PI * 2) * h * 0.18f;
        }

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFF1C1C1E);

        if (b == null) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(h * 0.09f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            Path path = new Path();
            path.moveTo(xs[0], ys[0]);
            for (int i = 1; i < n; i++) {
                path.lineTo(xs[i], ys[i]);
            }
            c.drawPath(path, paint);
            return bmp;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(Math.round(255 * b.opacity));

        float base = h * 0.28f;
        float size = Math.max(1f, base * b.sizeScale);
        float step = Math.max(1f, size * b.spacing);
        Random rnd = new Random(7);

        stamp(c, paint, b, rnd, base, xs[0], ys[0], 0f);

        float carry = 0f;
        for (int i = 1; i < n; i++) {
            float dx = xs[i] - xs[i - 1];
            float dy = ys[i] - ys[i - 1];
            float dist = (float) Math.hypot(dx, dy);
            if (dist <= 0f) {
                continue;
            }
            float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
            float pos = step - carry;
            while (pos <= dist) {
                float t = pos / dist;
                stamp(c, paint, b, rnd, base, xs[i - 1] + dx * t, ys[i - 1] + dy * t, angle);
                pos += step;
            }
            carry = dist - (pos - step);
        }
        return bmp;
    }

    private static void stamp(Canvas c, Paint p, Brush b, Random rnd,
                              float base, float x, float y, float angle) {
        float s = base * b.sizeScale;
        if (b.sizeJitter > 0f) {
            s *= 1f - b.sizeJitter * rnd.nextFloat();
        }
        s = Math.max(1f, s);
        float ox = 0f;
        float oy = 0f;
        if (b.scatter > 0f) {
            ox = (rnd.nextFloat() - 0.5f) * 2f * base * b.scatter;
            oy = (rnd.nextFloat() - 0.5f) * 2f * base * b.scatter;
        }
        float a = b.followStroke ? angle : (b.randomAngle ? rnd.nextFloat() * 360f : 0f);
        b.drawStamp(c, p, x + ox, y + oy, s, a);
    }
}
