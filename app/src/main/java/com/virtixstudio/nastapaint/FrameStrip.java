package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;

/** Bande d'images façon ibisPaint pour les projets d'animation, dans l'espace de dessin. */
final class FrameStrip {

    interface Callback {
        /** action : 0 = choisir l'image idx, 1 = ajouter, 2 = lecture, 3 = menu. */
        void on(int action, int idx);
    }

    static final int ID = View.generateViewId();

    private static final class Holder {
        TextView count;
        LinearLayout thumbs;
        HorizontalScrollView scroll;
        Callback cb;
    }

    private FrameStrip() {
    }

    static void attach(Activity act, ViewGroup parent, Project p, ProjectStore store,
                       final Callback cb) {
        final float d = act.getResources().getDisplayMetrics().density;
        Holder h = new Holder();
        h.cb = cb;
        LinearLayout strip = new LinearLayout(act);
        strip.setId(ID);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setBackgroundColor(0x99000000);
        strip.setClickable(true);
        strip.setTag(h);

        h.count = new TextView(act);
        h.count.setTextColor(0xFFDDDDDD);
        h.count.setTextSize(12);
        h.count.setPadding((int) (10 * d), (int) (3 * d), 0, 0);
        LinearLayout tools = new LinearLayout(act);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.addView(tool(act, "◀", v -> cb.on(10, -1)));
        tools.addView(h.count);
        tools.addView(tool(act, "▶", v -> cb.on(11, -1)));
        tools.addView(tool(act, "Oignon", v -> cb.on(12, -1)));
        strip.addView(tools);

        LinearLayout line = new LinearLayout(act);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding((int) (6 * d), (int) (2 * d), (int) (6 * d), (int) (6 * d));
        h.thumbs = new LinearLayout(act);
        h.thumbs.setGravity(Gravity.CENTER_VERTICAL);
        h.scroll = new HorizontalScrollView(act);
        h.scroll.setHorizontalScrollBarEnabled(false);
        h.scroll.addView(h.thumbs);
        line.addView(h.scroll, new LinearLayout.LayoutParams(0, (int) (64 * d), 1f));
        int[] icons = {R.drawable.ic_add, R.drawable.ic_art_play, R.drawable.ic_art_menu};
        for (int i = 0; i < 3; i++) {
            final int action = i + 1;
            ImageButton b = new ImageButton(act);
            b.setImageResource(icons[i]);
            b.setColorFilter(Color.WHITE);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(0xFF000000);
            b.setBackground(g);
            b.setOnClickListener(v -> cb.on(action, -1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    (int) (44 * d), (int) (44 * d));
            lp.leftMargin = (int) (6 * d);
            line.addView(b, lp);
        }
        strip.addView(line);
        parent.addView(strip, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        // Les curseurs taille / opacité remontent au-dessus de la bande.
        View seek = act.findViewById(R.id.seekSize);
        if (seek != null && seek.getParent() instanceof View) {
            View row = (View) seek.getParent();
            if (row.getParent() instanceof View && row.getParent() != parent
                    && ((View) row.getParent()).getParent() == parent) {
                View box = (View) row.getParent();
                ViewGroup.LayoutParams lp = box.getLayoutParams();
                if (lp instanceof ViewGroup.MarginLayoutParams) {
                    ((ViewGroup.MarginLayoutParams) lp).bottomMargin += (int) (120 * d);
                    box.setLayoutParams(lp);
                }
            }
        }
        View bar = act.findViewById(R.id.pageBar);
        if (bar != null) {
            bar.setVisibility(View.GONE);
        }
        refresh(act, p, store, p.currentPage);
    }

    private static TextView tool(Activity act, String s, View.OnClickListener l) {
        float d = act.getResources().getDisplayMetrics().density;
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(16);
        t.setPadding((int) (16 * d), (int) (6 * d), (int) (16 * d), (int) (6 * d));
        t.setOnClickListener(l);
        return t;
    }

    private static final android.util.LruCache<String, Bitmap> CACHE = new android.util.LruCache<>(320);

    private static Bitmap cached(File f, int target) {
        String key = f.getPath() + f.lastModified() + ":" + f.length();
        Bitmap b = CACHE.get(key);
        if (b == null) {
            b = thumb(f, target);
            if (b != null) {
                CACHE.put(key, b);
            }
        }
        return b;
    }

    static void refresh(Activity act, Project p, ProjectStore store, int cur) {
        View v = act.findViewById(ID);
        if (v == null || !(v.getTag() instanceof Holder)) {
            return;
        }
        final Holder h = (Holder) v.getTag();
        final float d = act.getResources().getDisplayMetrics().density;
        h.count.setText((cur + 1) + "/" + p.pageCount + (p.holdAt(cur) > 1 ? "  ×" + p.holdAt(cur) : ""));
        h.thumbs.removeAllViews();
        int sz = (int) (56 * d);
        for (int i = 0; i < p.pageCount; i++) {
            final int idx = i;
            ImageView iv = new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = (int) (2 * d);
            iv.setPadding(pad, pad, pad, pad);
            Bitmap bm = cached(store.pageFile(p, i), sz * 2);
            if (bm != null) {
                iv.setImageBitmap(bm);
            }
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.WHITE);
            g.setCornerRadius(6 * d);
            g.setStroke((int) (2 * d), i == cur ? 0xFF3D8BFD : 0x00000000);
            iv.setBackground(g);
            iv.setOnClickListener(x -> h.cb.on(0, idx));
            iv.setOnLongClickListener(x -> {
                h.cb.on(13, idx);
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            lp.rightMargin = (int) (6 * d);
            h.thumbs.addView(iv, lp);
        }
        final View sel = h.thumbs.getChildAt(cur);
        if (sel != null) {
            h.scroll.post(() -> h.scroll.smoothScrollTo(
                    Math.max(0, sel.getLeft() - (int) (40 * d)), 0));
        }
    }

    private static Bitmap thumb(File f, int target) {
        if (!f.exists()) {
            return null;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / target);
        o.inJustDecodeBounds = false;
        try {
            return BitmapFactory.decodeFile(f.getPath(), o);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }
}
