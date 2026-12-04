package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Colonne de petites pages numérotées, à droite de l'écran (mode manga). */
public class PageStrip {

    public interface Callback {
        void onPage(int index);
    }

    private final Activity act;
    private final Project project;
    private final ProjectStore store;
    private final float d;
    private final ExecutorService pool = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "page-thumbs");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private final android.widget.HorizontalScrollView scroll;
    private final LinearLayout column;
    private final FrameLayout[] cells;
    private final ImageView[] thumbs;
    private final TextView[] labels;
    private int current = -1;

    private PageStrip(Activity act, Project project, ProjectStore store, final Callback cb) {
        this.act = act;
        this.project = project;
        this.store = store;
        this.d = act.getResources().getDisplayMetrics().density;
        int n = Math.max(1, project.pageCount);
        cells = new FrameLayout[n];
        thumbs = new ImageView[n];
        labels = new TextView[n];

        column = new LinearLayout(act);
        column.setOrientation(LinearLayout.HORIZONTAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setPadding(px(5), px(5), px(5), 0);

        float ratio = project.width > 0 ? (float) project.height / project.width : 1.41f;
        int cw = px(42);
        int ch = Math.round(cw * Math.max(0.8f, Math.min(1.8f, ratio)));

        for (int i = 0; i < n; i++) {
            final int index = i;
            FrameLayout cell = new FrameLayout(act);
            cell.setPadding(px(3), px(3), px(3), px(3));
            ImageView iv = new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(0xFFFFFFFF);
            cell.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            TextView tv = new TextView(act);
            tv.setText(String.valueOf(i + 1));
            tv.setTextSize(10f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(px(5), px(1), px(5), px(1));
            FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            tl.bottomMargin = px(4);
            cell.addView(tv, tl);
            cell.setOnClickListener(v -> cb.onPage(index));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cw, ch);
            lp.rightMargin = px(6);
            column.addView(cell, lp);
            cells[i] = cell;
            thumbs[i] = iv;
            labels[i] = tv;
            paint(i);
        }

        scroll = new android.widget.HorizontalScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xB3000000);
        bg.setCornerRadius(px(12));
        bg.setStroke(px(1), 0x66FFFFFF);
        scroll.setBackground(bg);
        scroll.addView(column, new FrameLayout.LayoutParams(-2, -2));
    }

    public static PageStrip attach(Activity act, View pageBar, Project p, ProjectStore store, Callback cb) {
        PageStrip s = new PageStrip(act, p, store, cb);
        float d = act.getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.setMargins(0, 0, 0, Math.round(92 * d));
        FrameLayout host = null;
        if (pageBar != null && pageBar.getParent() instanceof ViewGroup) {
            ViewGroup row = (ViewGroup) pageBar.getParent();
            int at = row.indexOfChild(pageBar);
            if (at > 0 && row.getChildAt(at - 1).getClass() == FrameLayout.class) {
                host = (FrameLayout) row.getChildAt(at - 1);
            }
        }
        if (host != null) {
            host.addView(s.scroll, lp);
        } else {
            act.addContentView(s.scroll, lp);
        }
        final android.widget.TextView tab = new android.widget.TextView(act);
        tab.setText("\u203A");
        tab.setTextColor(0xFFFFFFFF);
        tab.setTextSize(18f);
        tab.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tab.setGravity(Gravity.CENTER);
        GradientDrawable tg = new GradientDrawable();
        tg.setColor(0xFF000000);
        tg.setStroke(Math.round(1 * d), 0xFFFF0000);
        tg.setCornerRadii(new float[]{8 * d, 8 * d, 0f, 0f, 0f, 0f, 8 * d, 8 * d});
        tab.setBackground(tg);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                Math.round(14 * d), Math.round(56 * d), Gravity.END | Gravity.CENTER_VERTICAL);
        tab.setOnClickListener(v -> {
            boolean show = s.scroll.getVisibility() != View.VISIBLE;
            s.scroll.setVisibility(show ? View.VISIBLE : View.GONE);
            tab.setText(show ? "\u203A" : "\u2039");
        });
        if (host != null) {
            host.addView(tab, tlp);
        } else {
            act.addContentView(tab, tlp);
        }
        s.loadAll();
        return s;
    }

    public void setCurrent(final int idx) {
        if (idx < 0 || idx >= cells.length) {
            return;
        }
        int old = current;
        current = idx;
        for (int i = 0; i < cells.length; i++) {
            paint(i);
        }
        if (old >= 0 && old != idx) {
            reload(old, 900);
        }
        cells[idx].post(() -> scroll.smoothScrollTo(Math.max(0, cells[idx].getLeft() - px(60)), 0));
    }

    private void loadAll() {
        int start = Math.max(0, Math.min(project.currentPage, thumbs.length - 1));
        reload(start, 0);
        for (int i = 0; i < thumbs.length; i++) {
            if (i != start) {
                reload(i, 0);
            }
        }
    }

    private void reload(final int i, long delay) {
        final Runnable job = () -> pool.execute(() -> {
            final Bitmap b = decode(i);
            if (b != null) {
                act.runOnUiThread(() -> thumbs[i].setImageBitmap(b));
            }
        });
        if (delay > 0) {
            column.postDelayed(job, delay);
        } else {
            job.run();
        }
    }

    private Bitmap decode(int i) {
        try {
            File f = store.pageFile(project, i);
            if (f == null || !f.exists()) {
                return null;
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int target = Math.round(80 * d);
            int s = 1;
            while (o.outWidth / (s * 2) >= target) {
                s *= 2;
            }
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
        } catch (Throwable t) {
            return null;
        }
    }

    private void paint(int i) {
        boolean on = i == current;
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF000000);
        g.setCornerRadius(px(6));
        g.setStroke(px(on ? 3 : 1), on ? 0xFFFF0000 : 0x66FFFFFF);
        cells[i].setBackground(g);
        GradientDrawable b = new GradientDrawable();
        b.setColor(on ? 0xFFFFFFFF : 0xCC000000);
        b.setCornerRadius(px(7));
        labels[i].setBackground(b);
        labels[i].setTextColor(on ? 0xFF000000 : 0xFFFFFFFF);
    }

    private int px(float dp) {
        return Math.round(dp * d);
    }
}
