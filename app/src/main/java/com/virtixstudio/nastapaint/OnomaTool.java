package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;

final class OnomaTool {
    static void show(Activity a, ImageImporter imp) {
        String[] langues = {"Français", "English", "日本語", "Formes…"};
        String[][] mots = {
                {"BAM !", "PAF !", "BOUM !", "CRAC !", "VLAN !", "GRRR…"},
                {"POW!", "WHAM!", "BOOM!", "CRACK!", "SMASH!", "THUD!"},
                {"ドン", "バキッ", "ドカーン", "ゴゴゴ", "ズドン", "シュッ"}};
        new AlertDialog.Builder(a).setTitle("Langue").setItems(langues, (d, l) -> {
            if (l == 3) {
                ExtraTools.showOnomatopees(a, imp);
                return;
            }
            Favoris.liste(a, langues[l], mots[l], s -> imp.startWithBitmap(render(s), "Onomatopée "));
        }).show();
    }

    private static Bitmap render(String s) {
        Bitmap b = Bitmap.createBitmap(1200, 700, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(300);
        p.setTextSize(Math.min(360, 300 * 1000 / p.measureText(s)));
        c.rotate(-8, 600, 350);
        float y = 350 - (p.ascent() + p.descent()) / 2;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(36);
        p.setColor(Color.BLACK);
        c.drawText(s, 600, y, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        c.drawText(s, 600, y, p);
        return b;
    }
}
