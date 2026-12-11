package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** Galerie d'animation : exemples animés et nouvelle animation. */
final class AnimationGallery {
    private AnimationGallery() {
    }

    static void show(Activity act, Runnable nouvelle, IntConsumer exemple) {
        float d = act.getResources().getDisplayMetrics().density;
        int pad = (int) (8 * d);
        int cardW = (act.getResources().getDisplayMetrics().widthPixels - 6 * pad) / 2;
        Dialog dlg = new Dialog(act, android.R.style.Theme_Black_NoTitleBar);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(0xFF141518);

        TextView title = new TextView(act);
        title.setText("Animation");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(22);
        title.setPadding(pad, pad, pad, pad);
        root.addView(title);

        Button add = new Button(act);
        add.setAllCaps(false);
        add.setText("+ Nouvelle animation");
        add.setOnClickListener(v -> {
            dlg.dismiss();
            nouvelle.run();
        });
        root.addView(add);

        GridLayout grid = new GridLayout(act);
        grid.setColumnCount(2);
        for (int k = 0; k < ExampleAnimation.NOMS.length; k++) {
            final int kind = k;
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(pad, pad, pad, pad);

            AnimationDrawable anim = new AnimationDrawable();
            anim.setOneShot(false);
            int n = ExampleAnimation.FRAMES[k];
            for (int i = 0; i < n; i++) {
                Bitmap b = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888);
                ExampleAnimation.draw(new Canvas(b), k, 320, 180, i, n);
                anim.addFrame(new BitmapDrawable(act.getResources(), b), 83);
            }
            ImageView iv = new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageDrawable(anim);
            iv.post(anim::start);
            card.addView(iv, new LinearLayout.LayoutParams(cardW, cardW * 9 / 16));

            TextView name = new TextView(act);
            name.setText(ExampleAnimation.NOMS[k]);
            name.setTextColor(0xFFE8EAED);
            name.setGravity(Gravity.CENTER);
            card.addView(name, new LinearLayout.LayoutParams(cardW, -2));

            card.setOnClickListener((View v) -> {
                dlg.dismiss();
                exemple.accept(kind);
            });
            grid.addView(card);
        }
        ScrollView scroll = new ScrollView(act);
        scroll.addView(grid);
        root.addView(scroll);
        dlg.setContentView(root);
        dlg.show();
    }
}
