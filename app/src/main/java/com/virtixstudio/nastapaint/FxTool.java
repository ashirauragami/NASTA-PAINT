package com.virtixstudio.nastapaint;
import android.app.*;
import android.graphics.*;
import android.widget.EditText;
import java.util.Random;

final class FxTool {
    static void show(Activity a, DrawingView dv) {
        String[] items = {"Impact", "Lignes de vitesse", "Onde de choc", "Poussière",
                "ドン", "バキッ", "ゴゴゴ", "ドカーン", "シュッ", "Bulle japonaise"};
        new AlertDialog.Builder(a).setTitle("FX et japonais").setItems(items, (d, i) -> {
            if (i < 9) { draw(dv, i, items[i]); return; }
            EditText e = new EditText(a);
            e.setText("いくぞ！");
            new AlertDialog.Builder(a).setTitle("Texte (une ligne = une colonne)").setView(e)
                    .setPositiveButton("Ajouter", (x, y) -> draw(dv, 9, e.getText().toString())).show();
        }).show();
    }

    private static void draw(DrawingView dv, int kind, String text) {
        int w = dv.getPageWidth(), h = dv.getPageHeight();
        if (w <= 0 || h <= 0) return;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random();
        float cx = w / 2f, cy = h / 2f, u = Math.min(w, h), far = (float) Math.hypot(w, h);
        if (kind == 0) {
            Path s = new Path();
            for (int i = 0; i < 36; i++) {
                double t = i * Math.PI / 18;
                float d = u * (i % 2 == 0 ? .25f + r.nextFloat() * .2f : .12f);
                float x = cx + d * (float) Math.cos(t), y = cy + d * (float) Math.sin(t);
                if (i == 0) s.moveTo(x, y); else s.lineTo(x, y);
            }
            s.close();
            p.setColor(Color.WHITE);
            c.drawPath(s, p);
            p.setColor(Color.BLACK);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(u * .008f);
            c.drawPath(s, p);
        } else if (kind == 1) {
            p.setColor(Color.BLACK);
            for (int i = 0; i < 260; i++) {
                double t = r.nextDouble() * 6.2832, k = .006 + r.nextDouble() * .008;
                float d = u * (.25f + r.nextFloat() * .2f);
                Path s = new Path();
                s.moveTo(cx + d * (float) Math.cos(t), cy + d * (float) Math.sin(t));
                s.lineTo(cx + far * (float) Math.cos(t - k), cy + far * (float) Math.sin(t - k));
                s.lineTo(cx + far * (float) Math.cos(t + k), cy + far * (float) Math.sin(t + k));
                s.close();
                c.drawPath(s, p);
            }
        } else if (kind == 2) {
            p.setColor(Color.BLACK);
            p.setStyle(Paint.Style.STROKE);
            for (int n = 1; n <= 3; n++) {
                p.setStrokeWidth(u * .018f / n);
                float rx = u * .15f * n, ry = rx * .35f;
                for (int a0 = 0; a0 < 360; a0 += 45)
                    c.drawArc(cx - rx, cy - ry, cx + rx, cy + ry, a0 + r.nextInt(12), 30, false, p);
            }
        } else if (kind == 3) {
            p.setStrokeWidth(u * .004f);
            for (int i = 0; i < 90; i++) {
                float x = cx + (float) r.nextGaussian() * u * .18f, y = h * .75f + (float) r.nextGaussian() * u * .04f;
                float s = u * (.008f + r.nextFloat() * .04f);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.WHITE);
                c.drawCircle(x, y, s, p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(Color.BLACK);
                c.drawArc(x - s, y - s, x + s, y + s, 180 + r.nextInt(60), 130, false, p);
            }
        } else if (kind < 9) {
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(u * .22f);
            p.setTextSkewX(-.2f);
            c.rotate(-12, cx, cy);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(u * .03f);
            p.setColor(Color.WHITE);
            c.drawText(text, cx, cy, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.BLACK);
            c.drawText(text, cx, cy, p);
        } else {
            String[] cols = text.split("\n");
            int rows = 1;
            for (String s : cols) rows = Math.max(rows, s.length());
            float z = Math.min(u * .06f, h * .6f / rows);
            float bw = cols.length * z * 1.3f + z * 2, bh = rows * z * 1.1f + z * 2.5f;
            RectF o = new RectF(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2);
            p.setColor(Color.WHITE);
            c.drawOval(o, p);
            p.setColor(Color.BLACK);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(u * .006f);
            c.drawOval(o, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextSize(z);
            p.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < cols.length; i++) {
                float x = cx + (cols.length - 1) * z * .65f - i * z * 1.3f;
                for (int j = 0; j < cols[i].length(); j++) {
                    float y = cy - cols[i].length() * z * .55f + (j + .85f) * z * 1.1f;
                    String ch = cols[i].substring(j, j + 1);
                    c.save();
                    if (ch.equals("ー")) c.rotate(90, x, y - z * .38f);
                    c.drawText(ch, x, y, p);
                    c.restore();
                }
            }
        }
        if (!dv.addImageLayer("FX", b)) b.recycle();
    }
}
