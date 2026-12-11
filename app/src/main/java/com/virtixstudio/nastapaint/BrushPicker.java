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
        final int pw = Math.round(150 * d);
        final int ph = Math.round(100 * d);
        final LruCache<Integer, Bitmap> cache = new LruCache<>(40);
        final AlertDialog[] dlg = new AlertDialog[1];
        final int[] ord = BrushLibrary.order();
        int selTmp = 0;
        for (int q = 0; q < ord.length; q++) {
            if (ord[q] == view.getBrush()) { selTmp = q + 1; }
        }
        final int sel = selTmp;

        GridView grid = new GridView(a);
        grid.setNumColumns(2);
        grid.setHorizontalSpacing(Math.round(8 * d));
        grid.setVerticalSpacing(Math.round(10 * d));
        grid.setPadding(Math.round(12 * d), Math.round(8 * d),
                Math.round(12 * d), Math.round(8 * d));
        grid.setClipToPadding(false);

        grid.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return all.size() + 1;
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

                Bitmap bmp = cache.get(i);
                if (bmp == null) {
                    bmp = render(i == 0 ? null : all.get(ord[i - 1]), pw, ph);
                    cache.put(i, bmp);
                }
                img.setImageBitmap(bmp);
                name.setText(i == 0 ? "Stylo lisse (classique)" : all.get(ord[i - 1]).name);
                cell.setBackgroundColor(i == sel ? 0x66FFFFFF : 0);
                return cell;
            }
        });

        grid.setOnItemClickListener((p, v, pos, id) -> {
            view.setBrush(pos == 0 ? -1 : ord[pos - 1]);
            if (dlg[0] != null) {
                dlg[0].dismiss();
            }
        });

        dlg[0] = new AlertDialog.Builder(a)
                .setTitle("Pinceaux (" + all.size() + ")")
                .setView(grid)
                .setNegativeButton("Fermer", null)
                .create();
        dlg[0].show();
        grid.post(() -> grid.setSelection(sel));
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
