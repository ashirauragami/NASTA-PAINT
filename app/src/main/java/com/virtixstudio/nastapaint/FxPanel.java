package com.virtixstudio.nastapaint;
import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;

final class FxPanel {
    static void show(Activity a, DrawingView dv) {
        String[][] items = {
            {"怒","Bulle : colère"}, {"叫","Bulle : cri"}, {"考","Bulle : pensée"}, {"囁","Bulle : chuchotement"}, {"話","Bulle : parole calme"},
            {"ドン","choc lourd"}, {"バキッ","ça casse"}, {"ゴゴゴ","menace qui monte"}, {"ドカーン","explosion"}, {"シュッ","geste rapide"},
            {"バン","coup sec"}, {"ズバッ","coup tranchant"}, {"ドキドキ","cœur qui bat"}, {"ギリッ","dents serrées"}, {"ハァハァ","essoufflement"}, {"シーン","silence"},
            {"✸","impact"}, {"≋","lignes de vitesse"}, {"◎","onde de choc"}, {"☁","poussière"}};
        Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        GridLayout g = new GridLayout(a);
        g.setColumnCount(4);
        int cell = a.getResources().getDisplayMetrics().widthPixels / 4;
        for (int i = 0; i < items.length; i++) {
            final int n = i;
            Button t = new Button(a);
            t.setAllCaps(false);
            t.setText(items[i][0] + "\n" + items[i][1]);
            t.setTextSize(12);
            t.setOnClickListener(v -> {
                dlg.dismiss();
                if (n < 5) bubble(dv, n);
                else if (n < 16) FxTool.draw(dv, 4, items[n][0]);
                else FxTool.draw(dv, n - 16, "");
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cell;
            g.addView(t, lp);
        }
        ScrollView s = new ScrollView(a);
        s.addView(g);
        dlg.setContentView(s);
        dlg.show();
        dlg.getWindow().setGravity(Gravity.BOTTOM);
        dlg.getWindow().setLayout(-1, a.getResources().getDisplayMetrics().heightPixels * 2 / 5);
    }

    private static void bubble(DrawingView dv, int type) {
        int w = dv.getPageWidth(), h = dv.getPageHeight();
        if (w <= 0 || h <= 0) return;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float cx = w / 2f, cy = h / 2f, rx = Math.min(w, h) * .2f, ry = rx * 1.3f;
        Path path = new Path();
        if (type < 2) {
            int n = type == 0 ? 24 : 48;
            for (int i = 0; i < n; i++) {
                double t = i * 2 * Math.PI / n;
                float k = i % 2 == 0 ? (type == 0 ? 1.45f : 1.18f) : .95f;
                float x = cx + rx * k * (float) Math.cos(t), y = cy + ry * k * (float) Math.sin(t);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close();
        } else {
            path.addOval(cx - rx, cy - ry, cx + rx, cy + ry, Path.Direction.CW);
            if (type == 2) {
                for (int i = 0; i < 14; i++) {
                    double t = i * Math.PI / 7;
                    Path o = new Path();
                    o.addCircle(cx + rx * (float) Math.cos(t), cy + ry * (float) Math.sin(t), rx * .27f, Path.Direction.CW);
                    path.op(o, Path.Op.UNION);
                }
                path.addCircle(cx - rx, cy + ry * 1.15f, rx * .13f, Path.Direction.CW);
                path.addCircle(cx - rx * 1.25f, cy + ry * 1.35f, rx * .08f, Path.Direction.CW);
            }
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        c.drawPath(path, p);
        p.setColor(Color.BLACK);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(rx * (type == 0 ? .045f : .028f));
        if (type == 3) p.setPathEffect(new DashPathEffect(new float[]{rx * .12f, rx * .08f}, 0));
        c.drawPath(path, p);
        if (!dv.addImageLayer("Bulle", b)) b.recycle();
    }
}
