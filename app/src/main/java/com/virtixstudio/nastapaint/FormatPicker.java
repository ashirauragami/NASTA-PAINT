package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Choix du format : la forme de la page en grand, le nom en petit dessous. */
final class FormatPicker {

    private static final int ACCENT = 0xFFE8472B;
    private static final int LINE = 0xFF6B6254;
    private static final int BORDER = 0xFF4A4339;
    private static final int SURFACE = 0xFF1F1C17;
    private static final int PAPER = 0xFFECE4D2;
    private static final int SHADOW = 0xFF3A342B;
    private static final int DIM = 0xFF9C927F;

    private FormatPicker() {
    }

    private static final class Card {
        final LinearLayout root;
        final ShapeView shape;

        Card(Context ctx, PageFormat f, float d) {
            root = new LinearLayout(ctx);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(Gravity.CENTER_HORIZONTAL);
            int p = Math.round(6 * d);
            root.setPadding(p, p, p, p);

            float ratio = f.custom || f.height <= 0 ? 0f : (float) f.width / f.height;
            shape = new ShapeView(ctx, ratio, f.custom);
            root.addView(shape, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.round(128 * d)));

            String name = f.label == null ? "" : f.label;
            String dims = "";
            int cut = name.indexOf(" – ");
            if (cut > 0) {
                dims = name.substring(cut + 3);
                name = name.substring(0, cut);
            }
            name = name.replace("…", "");

            TextView t = new TextView(ctx);
            t.setText(name);
            t.setTextSize(11f);
            t.setTextColor(PAPER);
            t.setTypeface(android.graphics.Typeface.MONOSPACE);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(0, Math.round(6 * d), 0, 0);
            root.addView(t, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            if (!dims.isEmpty()) {
                TextView s = new TextView(ctx);
                s.setText(dims);
                s.setTextSize(9f);
                s.setTextColor(DIM);
                s.setTypeface(android.graphics.Typeface.MONOSPACE);
                s.setGravity(Gravity.CENTER);
                s.setMaxLines(2);
                s.setEllipsize(TextUtils.TruncateAt.END);
                root.addView(s, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }

        void mark(boolean on, float d) {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.RECTANGLE);
            g.setCornerRadius(2f * d);
            g.setColor(SURFACE);
            g.setStroke(Math.round(2 * d), on ? ACCENT : BORDER);
            root.setBackground(g);
            shape.mark(on);
        }
    }

    static void build(Activity a, LinearLayout row, List<PageFormat> formats,
                      final Spinner spinner, final Runnable onSelect) {
        final float d = a.getResources().getDisplayMetrics().density;
        row.removeAllViews();
        final List<Card> cards = new ArrayList<>();

        for (int i = 0; i < formats.size(); i++) {
            final int index = i;
            Card c = new Card(a, formats.get(i), d);
            c.root.setOnClickListener(v -> {
                spinner.setSelection(index);
                refresh(cards, index, d);
                if (onSelect != null) {
                    onSelect.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    Math.round(112 * d), ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, Math.round(8 * d), 0);
            row.addView(c.root, lp);
            cards.add(c);
        }
        refresh(cards, Math.max(0, spinner.getSelectedItemPosition()), d);
    }

    private static void refresh(List<Card> cards, int selected, float d) {
        for (int i = 0; i < cards.size(); i++) {
            cards.get(i).mark(i == selected, d);
        }
    }

    /** Dessine la page à la bonne proportion, avec une ombre décalée nette. */
    private static final class ShapeView extends View {

        private final float ratio;
        private final boolean custom;
        private final float d;
        private boolean on;

        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        ShapeView(Context ctx, float ratio, boolean custom) {
            super(ctx);
            this.ratio = ratio;
            this.custom = custom;
            this.d = ctx.getResources().getDisplayMetrics().density;
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(2f * d);
            shadow.setColor(SHADOW);
        }

        void mark(boolean value) {
            on = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float pad = 8f * d;
            float off = 4f * d;
            float bw = getWidth() - 2f * pad - off;
            float bh = getHeight() - 2f * pad - off;
            if (bw <= 0f || bh <= 0f) {
                return;
            }
            float rr = ratio > 0f ? ratio : 0.72f;
            float w;
            float h;
            if (bw / bh > rr) {
                h = bh;
                w = h * rr;
            } else {
                w = bw;
                h = w / rr;
            }
            float left = (getWidth() - off - w) / 2f;
            float top = (getHeight() - off - h) / 2f;
            r.set(left, top, left + w, top + h);

            if (!custom) {
                canvas.save();
                canvas.translate(off, off);
                canvas.drawRect(r, shadow);
                canvas.restore();
            }

            fill.setColor(custom ? 0xFF2A2620 : PAPER);
            canvas.drawRect(r, fill);

            stroke.setColor(on ? ACCENT : LINE);
            if (custom) {
                stroke.setPathEffect(new DashPathEffect(
                        new float[]{8f * d, 6f * d}, 0f));
            } else {
                stroke.setPathEffect(null);
            }
            canvas.drawRect(r, stroke);

            if (custom) {
                float cx = r.centerX();
                float cy = r.centerY();
                float k = 12f * d;
                Paint plus = new Paint(Paint.ANTI_ALIAS_FLAG);
                plus.setColor(on ? ACCENT : DIM);
                plus.setStrokeWidth(3f * d);
                canvas.drawLine(cx - k, cy, cx + k, cy, plus);
                canvas.drawLine(cx, cy - k, cx, cy + k, plus);
            }
        }
    }
}
