package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Textes modifiables : chaque texte est un calque, ses réglages sont mémorisés pour le retoucher. */
public class TextEditor {

    private static final int[] COLORS = {
            0xFF000000, 0xFFFFFFFF, 0xFF3B82F6, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047,
            0xFF1E88E5, 0xFF8E24AA, 0xFFEC407A, 0xFF6D4C41, 0xFF607D8B, 0xFF00ACC1
    };

    private static class Item {
        String layerId;
        String text = "";
        String font = "Sans";
        int sizePct = 8;
        boolean bold = false;
        boolean italic = false;
        int bulle = 0;
        int color = Color.BLACK;
        int border = 0;
        int borderColor = Color.WHITE;
        int spacing = 0;
        float x;
        float y;
        float boxW;
        int align;
        float w;
        float h;

        Item copy() {
            Item r = new Item();
            r.layerId = layerId; r.bulle = bulle;
            r.text = text;
            r.font = font;
            r.sizePct = sizePct;
            r.bold = bold;
            r.italic = italic;
            r.color = color;
            r.border = border;
            r.borderColor = borderColor;
            r.spacing = spacing;
            r.x = x;
            r.y = y;
            r.boxW = boxW;
            r.align = align;
            r.w = w;
            r.h = h;
            return r;
        }
    }

    private interface IntCb {
        void on(int v);
    }

    private final Activity activity;
    private final DrawingView drawing;
    private final TextTool textTool;
    private final float density;
    private final SharedPreferences prefs;
    private final Map<String, Item> items = new LinkedHashMap<>();
    private List<String> names = new ArrayList<>();
    private List<Typeface> faces = new ArrayList<>();
    private Item last;
    private Overlay overlay;
    private LinearLayout wrapper;
    private String hiddenId;

    public TextEditor(Activity activity, DrawingView drawing, TextTool textTool) {
        this.activity = activity;
        this.drawing = drawing;
        this.textTool = textTool;
        this.density = activity.getResources().getDisplayMetrics().density;
        this.prefs = activity.getSharedPreferences("nasta_text_items", Context.MODE_PRIVATE);
        load();
    }

    // ------------------------------------------------------------------
    // Utilitaires
    // ------------------------------------------------------------------

    private int dp(int v) {
        return Math.round(v * density);
    }

    private void toast(String m) {
        Toast.makeText(activity, m, Toast.LENGTH_SHORT).show();
    }

    private void chip(TextView t, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(18));
        g.setColor(on ? 0xFFFFFFFF : 0xFF000000);
        g.setStroke(dp(2), 0xFF3B82F6);
        t.setBackground(g);
        t.setTextColor(on ? Color.BLACK : Color.WHITE);
    }

    private TextView pill(String text, boolean on) {
        TextView v = new TextView(activity);
        v.setText(text);
        v.setTextSize(13f);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(12), dp(7), dp(12), dp(7));
        chip(v, on);
        return v;
    }

    private LinearLayout.LayoutParams chipLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(3), dp(2), dp(3), dp(2));
        return lp;
    }

    private TextView label(String t) {
        TextView v = new TextView(activity);
        v.setText(t);
        v.setTextSize(12f);
        v.setTextColor(0xFFFFFFFF);
        v.setAlpha(0.7f);
        v.setPadding(0, dp(12), 0, dp(2));
        return v;
    }

    private void reloadFaces() {
        names = textTool.fontLabels();
        faces = textTool.fontFaces();
    }

    private Typeface face(String label) {
        for (int i = 0; i < names.size() && i < faces.size(); i++) {
            if (names.get(i).equals(label)) {
                return faces.get(i);
            }
        }
        return Typeface.DEFAULT;
    }

    private Matrix toPage() {
        Matrix m = drawing.importViewMatrix();
        Matrix inv = new Matrix();
        if (m == null || !m.invert(inv)) {
            return null;
        }
        return inv;
    }

    private int indexOf(String id) {
        List<DrawingLayer> ls = drawing.getLayers();
        for (int i = 0; i < ls.size(); i++) {
            if (ls.get(i).id.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void restoreHidden() {
        if (hiddenId != null) {
            int idx = indexOf(hiddenId);
            if (idx >= 0) {
                drawing.setLayerVisibilitySilent(idx, true);
            }
            hiddenId = null;
        }
    }

    // ------------------------------------------------------------------
    // Mémorisation des textes
    // ------------------------------------------------------------------

    private void load() {
        items.clear();
        try {
            JSONArray a = new JSONArray(prefs.getString("items", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Item it = new Item();
                it.layerId = o.getString("id");
                it.text = o.optString("text", "");
                it.font = o.optString("font", "Sans");
                it.sizePct = o.optInt("size", 8);
                it.bold = o.optBoolean("bold", false);
                it.italic = o.optBoolean("italic", false);
                it.color = o.optInt("color", Color.BLACK);
                it.border = o.optInt("border", 0);
                it.borderColor = o.optInt("bcolor", Color.WHITE);
                it.spacing = o.optInt("spacing", 0);
                it.x = (float) o.optDouble("x", 0.0);
                it.y = (float) o.optDouble("y", 0.0);
                it.boxW = (float) o.optDouble("boxw", 0.0);
                it.align = o.optInt("align", 0);
                it.w = (float) o.optDouble("w", 0.0);
                it.h = (float) o.optDouble("h", 0.0);
                items.put(it.layerId, it);
            }
        } catch (Exception ignored) {
            // mémoire illisible : on repart de zéro
        }
    }

    private void save() {
        try {
            JSONArray a = new JSONArray();
            int skip = Math.max(0, items.size() - 200);
            int i = 0;
            for (Item it : items.values()) {
                if (i++ < skip) {
                    continue;
                }
                JSONObject o = new JSONObject();
                o.put("id", it.layerId);
                o.put("text", it.text);
                o.put("font", it.font);
                o.put("size", it.sizePct);
                o.put("bold", it.bold);
                o.put("italic", it.italic);
                o.put("color", it.color);
                o.put("border", it.border);
                o.put("bcolor", it.borderColor);
                o.put("spacing", it.spacing);
                o.put("x", it.x);
                o.put("y", it.y);
                o.put("boxw", it.boxW);
                o.put("align", it.align);
                o.put("w", it.w);
                o.put("h", it.h);
                a.put(o);
            }
            prefs.edit().putString("items", a.toString()).apply();
        } catch (Exception ignored) {
            // pas de sauvegarde possible
        }
    }

    // ------------------------------------------------------------------
    // Mode Texte : calque transparent qui reçoit les appuis
    // ------------------------------------------------------------------

    private class Overlay extends FrameLayout {
        private boolean forwarding = false;
        private float downX;
        private float downY;
        private long downT;
        private boolean moved;

        Overlay(Context c) {
            super(c);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (forwarding || e.getPointerCount() > 1 || a == MotionEvent.ACTION_POINTER_DOWN) {
                forwarding = true;
                drawing.dispatchTouchEvent(e);
                for (int i = 0; i < getChildCount(); i++) getChildAt(i).invalidate();
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    forwarding = false;
                }
                return true;
            }
            if (a == MotionEvent.ACTION_DOWN) {
                downX = e.getX();
                downY = e.getY();
                downT = e.getEventTime();
                moved = false;
            } else if (a == MotionEvent.ACTION_MOVE) {
                if (Math.hypot(e.getX() - downX, e.getY() - downY) > 12 * density) {
                    moved = true;
                }
            } else if (a == MotionEvent.ACTION_UP) {
                if (!moved && e.getEventTime() - downT < 500L) {
                    onTap(e.getX(), e.getY());
                }
            }
            return true;
        }
    }

    public void start() {
        if (overlay != null) {
            return;
        }
        if (drawing.importPageW() <= 0 || drawing.importPageH() <= 0) {
            return;
        }
        if (!(drawing.getParent() instanceof FrameLayout)) {
            toast("Texte indisponible ici");
            return;
        }
        reloadFaces();
        FrameLayout host = (FrameLayout) drawing.getParent();
        overlay = new Overlay(activity);
        TextView quit = pill("Texte  \u2715", false);
        quit.setOnClickListener(v -> stop());
        FrameLayout.LayoutParams ql = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        ql.topMargin = dp(8);
        overlay.addView(quit, ql);
        host.addView(overlay, host.indexOfChild(drawing) + 1,
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        toast("Touche la page pour écrire, ou un texte pour le modifier");
    }

    public void stop() {
        closeBox();
        restoreHidden();
        if (overlay != null) {
            if (overlay.getParent() instanceof ViewGroup) {
                ((ViewGroup) overlay.getParent()).removeView(overlay);
            }
            overlay = null;
        }
    }

    private void onTap(float x, float y) {
        removeBubble();
        if (wrapper != null) {
            return;
        }
        Matrix inv = toPage();
        if (inv == null) {
            return;
        }
        float[] p = {x, y};
        inv.mapPoints(p);
        List<DrawingLayer> ls = drawing.getLayers();
        for (int i = ls.size() - 1; i >= 0; i--) {
            DrawingLayer l = ls.get(i);
            Item it = items.get(l.id);
            if (it == null || !l.visible) {
                continue;
            }
            float pad = Math.max(10f, it.h * 0.2f);
            if (p[0] >= it.x - pad && p[0] <= it.x + it.w + pad
                    && p[1] >= it.y - pad && p[1] <= it.y + it.h + pad) {
                Item copy = it.copy();
                int idx = indexOf(copy.layerId);
                if (idx >= 0) {
                    drawing.setLayerVisibilitySilent(idx, false);
                    hiddenId = copy.layerId;
                }
                openPanel(copy, true);
                return;
            }
        }
        Item n = new Item();
        if (last != null) {
            n.font = last.font;
            n.sizePct = last.sizePct;
            n.bold = last.bold;
            n.italic = last.italic;
            n.color = last.color;
            n.border = last.border;
            n.borderColor = last.borderColor;
            n.spacing = last.spacing;
            n.align = last.align;
        } else {
            n.color = drawing.getToolColor() | 0xFF000000;
        }
        n.x = p[0];
        n.y = p[1];
        showBubble(n, x, y);
    }

    // ------------------------------------------------------------------
    // Petit champ carré redimensionnable
    // ------------------------------------------------------------------

    // ------------------------------------------------------------------
    // Façon ibis Paint : bulle « Ajouter du texte », aperçu en direct, panneau à onglets
    // ------------------------------------------------------------------

    private View bubble;
    private Live live;

    private void removeBubble() {
        if (bubble != null && bubble.getParent() instanceof ViewGroup) {
            ((ViewGroup) bubble.getParent()).removeView(bubble);
        }
        bubble = null;
    }

    private void removeLive() {
        removeBubble();
        if (live != null) {
            if (live.getParent() instanceof ViewGroup) {
                ((ViewGroup) live.getParent()).removeView(live);
            }
            live = null;
        }
    }

    private void showBubble(final Item n, float x, float y) {
        if (overlay == null) {
            return;
        }
        removeBubble();
        LinearLayout b = new LinearLayout(activity);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView t = new TextView(activity);
        t.setText("Ajouter du texte");
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(15f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(18), dp(12), dp(18), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xF2000000);
        g.setStroke(dp(2), 0xFF3B82F6);
        g.setCornerRadius(dp(16));
        t.setBackground(g);
        TextView tip = new TextView(activity);
        tip.setText("\u25BC");
        tip.setTextColor(0xFF3B82F6);
        tip.setTextSize(14f);
        b.addView(t);
        b.addView(tip);
        b.measure(0, 0);
        int bw = b.getMeasuredWidth();
        int bh = b.getMeasuredHeight();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.TOP);
        lp.leftMargin = Math.max(dp(4), Math.min(Math.round(x) - bw / 2, drawing.getWidth() - bw - dp(4)));
        lp.topMargin = Math.max(dp(48), Math.round(y) - bh - dp(6));
        b.setOnClickListener(v -> {
            removeBubble();
            openPanel(n, false);
        });
        overlay.addView(b, lp);
        bubble = b;
    }

    /** Aperçu en direct du texte sur la page, avec cadre pointillé, déplacement et poignée de largeur. */
    private class Live extends View {
        private final Item it;
        private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path box = new android.graphics.Path();
        private final android.graphics.RectF bounds = new android.graphics.RectF();
        private float hx;
        private float hy;
        private float lx;
        private float ly;
        private int mode;

        Live(Context c, Item item) {
            super(c);
            it = item;
            dash.setStyle(Paint.Style.STROKE);
            dash.setColor(0xFF3B82F6);
            dash.setStrokeWidth(dp(2));
            dash.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(6), dp(4)}, 0f));
            dot.setTextAlign(Paint.Align.CENTER);
            dot.setTextSize(dp(16));
        }

        @Override
        protected void onDraw(Canvas c) {
            Matrix m = drawing.importViewMatrix();
            if (m == null) {
                return;
            }
            float px = Math.max(12f, drawing.importPageW() * Math.max(1, it.sizePct) / 100f);
            c.save();
            c.concat(m);
            float[] sz = drawText(c, it, face(it.font), px, it.x, it.y, it.boxW);
            c.restore();
            float bh = Math.max(sz[1], px * 1.25f);
            float[] q = {it.x, it.y, it.x + it.boxW, it.y, it.x + it.boxW, it.y + bh,
                    it.x, it.y + bh, it.x + it.boxW, it.y + bh / 2f};
            m.mapPoints(q);
            box.reset();
            box.moveTo(q[0], q[1]);
            box.lineTo(q[2], q[3]);
            box.lineTo(q[4], q[5]);
            box.lineTo(q[6], q[7]);
            box.close();
            box.computeBounds(bounds, true);
            c.drawPath(box, dash);
            hx = q[8];
            hy = q[9];
            dot.setStyle(Paint.Style.FILL);
            dot.setColor(0xFF000000);
            c.drawCircle(hx, hy, dp(15), dot);
            dot.setStyle(Paint.Style.STROKE);
            dot.setStrokeWidth(dp(2));
            dot.setColor(0xFF3B82F6);
            c.drawCircle(hx, hy, dp(15), dot);
            dot.setStyle(Paint.Style.FILL);
            dot.setColor(0xFFFFFFFF);
            c.drawText("\u2194", hx, hy + dp(6), dot);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                if (Math.hypot(e.getX() - hx, e.getY() - hy) < dp(28)) {
                    mode = 2;
                } else if (bounds.contains(e.getX(), e.getY())) {
                    mode = 1;
                } else {
                    mode = 0;
                    return false;
                }
                lx = e.getX();
                ly = e.getY();
                return true;
            }
            if (mode == 0) {
                return false;
            }
            if (a == MotionEvent.ACTION_MOVE) {
                Matrix inv = toPage();
                if (inv != null) {
                    float[] d = {e.getX() - lx, e.getY() - ly};
                    inv.mapVectors(d);
                    if (mode == 1) {
                        it.x += d[0];
                        it.y += d[1];
                    } else {
                        float pw = drawing.importPageW();
                        it.boxW = Math.max(pw * 0.08f, Math.min(pw * 1.5f, it.boxW + d[0]));
                    }
                    lx = e.getX();
                    ly = e.getY();
                    invalidate();
                }
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                mode = 0;
            }
            return true;
        }
    }

    private void openPanel(final Item it, final boolean editing) {
        if (overlay == null || drawing.importViewMatrix() == null) {
            return;
        }
        removeBubble();
        final int pw = drawing.importPageW();
        final int ph = drawing.importPageH();
        if (it.boxW <= 0f) {
            it.boxW = pw * 0.6f;
        }
        if (!editing) {
            it.x = Math.max(0f, Math.min(it.x - it.boxW / 2f, pw - it.boxW));
            it.y = Math.max(0f, Math.min(it.y, ph - 10f));
        }
        reloadFaces();
        activity.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        live = new Live(activity, it);
        overlay.addView(live, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final LinearLayout panel = new LinearLayout(activity);
        wrapper = panel;
        PanelTool.barres(activity, false);
        panel.getViewTreeObserver().addOnPreDrawListener(() -> {
            android.graphics.Rect r = new android.graphics.Rect();
            panel.getWindowVisibleDisplayFrame(r);
            int[] p = new int[2];
            panel.getLocationOnScreen(p);
            float t = Math.min(0, r.bottom - (p[1] + panel.getHeight() - panel.getTranslationY()));
            if (t != panel.getTranslationY()) panel.setTranslationY(t);
            return true;
        });
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(6));
        GradientDrawable pg = new GradientDrawable();
        pg.setColor(0xF2000000);
        pg.setStroke(dp(2), 0xFF3B82F6);
        float rr = dp(18);
        pg.setCornerRadii(new float[]{rr, rr, rr, rr, 0, 0, 0, 0});
        panel.setBackground(pg);

        LinearLayout head = new LinearLayout(activity);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(activity);
        title.setText("Texte");
        title.setTextColor(0xFF3B82F6);
        title.setTextSize(18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (editing) {
            TextView del = pill("Supprimer", false);
            del.setOnClickListener(v -> {
                closeBox();
                deleteText(it);
            });
            head.addView(del, chipLp());
        }
        TextView no = new TextView(activity);
        no.setText("\u2715");
        no.setTextColor(0xFFFFFFFF);
        no.setTextSize(24f);
        no.setPadding(dp(14), 0, dp(10), 0);
        no.setOnClickListener(v -> {
            closeBox();
            restoreHidden();
        });
        final EditText ed = new EditText(activity);
        TextView ok = new TextView(activity);
        ok.setText("\u2713");
        ok.setTextColor(0xFF3B82F6);
        ok.setTextSize(26f);
        ok.setPadding(dp(10), 0, dp(6), 0);
        ok.setOnClickListener(v -> {
            String t = ed.getText().toString();
            if (t.trim().isEmpty()) {
                toast("Écris du texte d'abord");
                return;
            }
            it.text = t;
            closeBox();
            commit(it, editing);
        });
        head.addView(no);
        head.addView(ok);
        panel.addView(head);
        panel.addView(rangeeManga(it, ed));

        GradientDrawable eg = new GradientDrawable();
        eg.setColor(0xFFFFFFFF);
        eg.setCornerRadius(dp(10));
        ed.setBackground(eg);
        ed.setHint("Écris ici");
        ed.setHintTextColor(0xFF888888);
        ed.setTextColor(0xFF000000);
        ed.setTextSize(16f);
        ed.setGravity(Gravity.TOP | Gravity.START);
        ed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        ed.setPadding(dp(10), dp(8), dp(10), dp(8));
        ed.setText(it.text);
        ed.setSelection(ed.getText().length());
        ed.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                it.text = s.toString();
                if (live != null) {
                    live.invalidate();
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
            }
        });

        final LinearLayout area = new LinearLayout(activity);
        area.setOrientation(LinearLayout.VERTICAL);
        panel.addView(area, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final String[][] tabs = {{"A", "Texte"}, {"AA", "Taille"}, {"\u25CF", "Couleur"},
                {"A", "Contour"}, {"VA", "Espacement"}, {"B", "Style"}};
        final TextView[] tv = new TextView[tabs.length];
        final Runnable[] show = new Runnable[1];
        final int[] cur = {0};
        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            TextView t = new TextView(activity);
            android.text.SpannableString ss = new android.text.SpannableString(tabs[i][0] + "\n" + tabs[i][1]);
            ss.setSpan(new android.text.style.RelativeSizeSpan(1.7f), 0, tabs[i][0].length(),
                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            t.setText(ss);
            t.setTextSize(11f);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(4), dp(8), dp(4), dp(6));
            t.setOnClickListener(v -> {
                cur[0] = idx;
                show[0].run();
            });
            tv[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        HorizontalScrollView hs = new HorizontalScrollView(activity);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setFillViewport(true);
        hs.addView(bar);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hl.topMargin = dp(6);
        panel.addView(hs, hl);

        show[0] = () -> {
            for (int i = 0; i < tv.length; i++) {
                tv[i].setTextColor(i == cur[0] ? 0xFF3B82F6 : 0xFFFFFFFF);
            }
            if (ed.getParent() instanceof ViewGroup) {
                ((ViewGroup) ed.getParent()).removeView(ed);
            }
            area.removeAllViews();
            switch (cur[0]) {
                case 0: {
                    area.addView(ed, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(110)));
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    final TextView pf = pill("Police", false);
                    final String[] alN = {"Gauche", "Centré", "Droite"};
                    final TextView pa = pill(alN[Math.max(0, Math.min(2, it.align))], false);
                    pf.setOnClickListener(v -> {
                        final List<String> ls = new ArrayList<>(names);
                        ls.add("+ Importer une police");
                        new AlertDialog.Builder(activity).setTitle("Police")
                                .setAdapter(new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_list_item_1, ls) {
                        @Override
                        public android.view.View getView(int apercuPolice, android.view.View old, android.view.ViewGroup parent) {
                            TextView t = (TextView) super.getView(apercuPolice, old, parent);
                            boolean police = apercuPolice < names.size();
                            t.setTypeface(police ? face(names.get(apercuPolice)) : Typeface.DEFAULT);
                            t.setText(police ? names.get(apercuPolice) + "   Héros ! BAM" : ls.get(apercuPolice));
                            t.setTextSize(20);
                            return t;
                        }
                    }, (d, k) -> {
                                    if (k >= names.size()) {
                                        textTool.openFontImport();
                                    } else {
                                        it.font = names.get(k);
                                        live.invalidate();
                                    }
                                }).show();
                    });
                    pa.setOnClickListener(v -> {
                        it.align = (it.align + 1) % 3;
                        pa.setText(alN[it.align]);
                        live.invalidate();
                    });
                    row.addView(pf, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(pa, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rl.topMargin = dp(6);
                    area.addView(row, rl);
                    break;
                }
                case 1:
                    addSlider(area, "Taille", 1, 40, it.sizePct, " %", v -> {
                        it.sizePct = v;
                        live.invalidate();
                    });
                    break;
                case 2:
                    addPalette(area, "Couleur du texte", it.color, v -> {
                        it.color = v;
                        live.invalidate();
                    });
                    break;
                case 3:
                    addSlider(area, "Épaisseur du contour", 0, 30, it.border, "", v -> {
                        it.border = v;
                        live.invalidate();
                    });
                    addPalette(area, "Couleur du contour", it.borderColor, v -> {
                        it.borderColor = v;
                        live.invalidate();
                    });
                    break;
                case 4:
                    addSlider(area, "Espacement des lettres", -10, 50, it.spacing, "", v -> {
                        it.spacing = v;
                        live.invalidate();
                    });
                    break;
                default: {
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    final TextView bb = pill("Gras", it.bold);
                    final TextView bi = pill("Italique", it.italic);
                    bb.setOnClickListener(v -> {
                        it.bold = !it.bold;
                        chip(bb, it.bold);
                        live.invalidate();
                    });
                    bi.setOnClickListener(v -> {
                        it.italic = !it.italic;
                        chip(bi, it.italic);
                        live.invalidate();
                    });
                    row.addView(bb, chipLp());
                    row.addView(bi, chipLp());
                    area.addView(row);
                    break;
                }
            }
        };
        show[0].run();

        overlay.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));
        ed.requestFocus();
        ed.postDelayed(() -> {
            InputMethodManager imm =
                    (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(ed, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 200L);
    }

    private void closeBox() {
        PanelTool.barres(activity, true);
        removeLive();
        if (wrapper != null) {
            InputMethodManager imm =
                    (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(wrapper.getWindowToken(), 0);
            }
            if (wrapper.getParent() instanceof ViewGroup) {
                ((ViewGroup) wrapper.getParent()).removeView(wrapper);
            }
            wrapper = null;
        }
    }

    private void beginBox(final Item it, final boolean editing) {
        final Matrix m = drawing.importViewMatrix();
        if (m == null || overlay == null) {
            return;
        }
        float[] o = {it.x, it.y};
        m.mapPoints(o);
        float[] v = {1f, 0f};
        m.mapVectors(v);
        final float scale = Math.max(0.0001f, (float) Math.hypot(v[0], v[1]));
        final int vw = drawing.getWidth();
        final int vh = drawing.getHeight();
        final int maxW = Math.max(dp(110), vw - dp(8));
        final int maxH = Math.max(dp(90), vh - dp(120));
        int w = it.boxW > 0f ? Math.round(it.boxW * scale) + dp(16) : dp(170);
        int h = editing ? Math.round(it.h * scale) + dp(40) : dp(170);
        w = Math.max(dp(110), Math.min(w, maxW));
        h = Math.max(dp(90), Math.min(h, maxH));
        int left = Math.max(dp(4), Math.min(Math.round(o[0]) - dp(8), vw - w - dp(4)));
        int top = Math.max(dp(52), Math.min(Math.round(o[1]) - dp(6), vh - h - dp(70)));
        final int[] pos = {left, top};

        final LinearLayout wr = new LinearLayout(activity);
        wr.setOrientation(LinearLayout.VERTICAL);
        wrapper = wr;

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView bCancel = pill("\u2715", false);
        TextView bDel = pill("Supprimer", false);
        TextView bNext = pill("Suivant \u203A", true);
        row.addView(bCancel, chipLp());
        if (editing) {
            row.addView(bDel, chipLp());
        }
        row.addView(bNext, chipLp());
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.gravity = Gravity.END;
        wr.addView(row, rl);

        final FrameLayout bx = new FrameLayout(activity);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(10));
        g.setColor(0xF2FFFFFF);
        g.setStroke(dp(2), 0xFF000000, dp(6), dp(4));
        bx.setBackground(g);

        final EditText ed = new EditText(activity);
        ed.setBackground(null);
        ed.setHint("Écris ici");
        ed.setHintTextColor(0xFF888888);
        ed.setTextColor(0xFF000000);
        ed.setTextSize(16f);
        ed.setGravity(Gravity.TOP | Gravity.START);
        ed.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        ed.setPadding(dp(8), dp(6), dp(8), dp(26));
        ed.setText(it.text);
        ed.setSelection(ed.getText().length());
        bx.addView(ed, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View handle = new View(activity);
        GradientDrawable hg = new GradientDrawable();
        hg.setShape(GradientDrawable.OVAL);
        hg.setColor(0xFF000000);
        hg.setStroke(dp(2), 0xFF3B82F6);
        handle.setBackground(hg);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(dp(28), dp(28),
                Gravity.END | Gravity.BOTTOM);
        hl.setMargins(0, 0, dp(2), dp(2));
        bx.addView(handle, hl);
        final float[] start = new float[4];
        handle.setOnTouchListener((view, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                start[0] = e.getRawX();
                start[1] = e.getRawY();
                start[2] = bx.getWidth();
                start[3] = bx.getHeight();
            } else if (a == MotionEvent.ACTION_MOVE) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) bx.getLayoutParams();
                lp.width = Math.max(dp(110), Math.min(maxW, Math.round(start[2] + e.getRawX() - start[0])));
                lp.height = Math.max(dp(90), Math.min(maxH, Math.round(start[3] + e.getRawY() - start[1])));
                bx.setLayoutParams(lp);
            }
            return true;
        });
        wr.addView(bx, new LinearLayout.LayoutParams(w, h));

        FrameLayout.LayoutParams wl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.TOP);
        wl.leftMargin = left;
        wl.topMargin = Math.max(0, top - dp(44));
        overlay.addView(wr, wl);
        final boolean[] movedBox = {false};
        TextView mh = new TextView(activity);
        mh.setText("+");
        mh.setTextColor(0xFFFFFFFF);
        mh.setTypeface(Typeface.DEFAULT_BOLD);
        mh.setGravity(Gravity.CENTER);
        GradientDrawable mhg = new GradientDrawable();
        mhg.setShape(GradientDrawable.OVAL);
        mhg.setColor(0xFF000000);
        mhg.setStroke(dp(2), 0xFF3B82F6);
        mh.setBackground(mhg);
        FrameLayout.LayoutParams mhl = new FrameLayout.LayoutParams(dp(28), dp(28),
                Gravity.START | Gravity.TOP);
        mhl.setMargins(dp(2), dp(2), 0, 0);
        bx.addView(mh, mhl);
        final float[] mst = new float[4];
        mh.setOnTouchListener((mv, ev) -> {
            int ma = ev.getActionMasked();
            if (ma == MotionEvent.ACTION_DOWN) {
                mst[0] = ev.getRawX();
                mst[1] = ev.getRawY();
                mst[2] = wl.leftMargin;
                mst[3] = wl.topMargin;
            } else if (ma == MotionEvent.ACTION_MOVE) {
                wl.leftMargin = Math.max(0, Math.min(vw - dp(60),
                        Math.round(mst[2] + ev.getRawX() - mst[0])));
                wl.topMargin = Math.max(0, Math.min(vh - dp(120),
                        Math.round(mst[3] + ev.getRawY() - mst[1])));
                wr.setLayoutParams(wl);
                pos[0] = wl.leftMargin;
                pos[1] = wl.topMargin + dp(44);
                movedBox[0] = true;
            }
            return true;
        });

        bCancel.setOnClickListener(x -> {
            closeBox();
            restoreHidden();
        });
        bDel.setOnClickListener(x -> {
            closeBox();
            deleteText(it);
        });
        bNext.setOnClickListener(x -> {
            String t = ed.getText().toString();
            if (t.trim().isEmpty()) {
                toast("Écris du texte d'abord");
                return;
            }
            it.text = t;
            it.boxW = Math.max(10f, (bx.getWidth() - dp(16)) / scale);
            if (!editing || movedBox[0]) {
                Matrix inv = toPage();
                if (inv != null) {
                    float[] q = {pos[0] + dp(8), pos[1] + dp(6)};
                    inv.mapPoints(q);
                    it.x = q[0];
                    it.y = q[1];
                }
            }
            closeBox();
            showSettings(it, editing);
        });

        ed.requestFocus();
        ed.postDelayed(() -> {
            InputMethodManager imm =
                    (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(ed, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 150L);
    }

    // ------------------------------------------------------------------
    // Réglages : police, style, taille, couleur, bordure, espacement
    // ------------------------------------------------------------------

    private void addSlider(LinearLayout root, String title, final int min, int max, int val,
                           final String suffix, final IntCb cb) {
        root.addView(label(title));
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        SeekBar sb = new SeekBar(activity);
        sb.setMax(max - min);
        sb.setProgress(val - min);
        final TextView tv = new TextView(activity);
        tv.setTextColor(0xFFFFFFFF);
        tv.setText(val + suffix);
        tv.setGravity(Gravity.END);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int p, boolean fromUser) {
                int v = p + min;
                tv.setText(v + suffix);
                cb.on(v);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tv, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(row);
    }

    private void addPalette(LinearLayout root, String title, int current, final IntCb cb) {
        root.addView(label(title));
        HorizontalScrollView hs = new HorizontalScrollView(activity);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(row);
        final int[] sel = {current};
        final List<View> dots = new ArrayList<>();
        for (int i = 0; i < COLORS.length; i++) {
            final int col = COLORS[i];
            View dot = new View(activity);
            dots.add(dot);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(dot, lp);
            dot.setOnClickListener(v -> {
                sel[0] = col;
                cb.on(col);
                paintDots(dots, sel[0]);
            });
        }
        paintDots(dots, sel[0]);
        root.addView(hs);
    }

    private void paintDots(List<View> dots, int selected) {
        for (int i = 0; i < dots.size(); i++) {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(COLORS[i]);
            boolean on = COLORS[i] == selected;
            g.setStroke(on ? dp(3) : dp(1), on ? 0xFF3B82F6 : 0xFF888888);
            dots.get(i).setBackground(g);
        }
    }

    private void showSettings(final Item it, final boolean editing) {
        reloadFaces();
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(8));

        final ImageView prev = new ImageView(activity);
        prev.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(prev, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(110)));

        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            Bitmap b = Bitmap.createBitmap(dp(300), dp(110), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.drawColor(0xFF9E9E9E);
            Item pv = it.copy();
            if (pv.text.length() > 40) {
                pv.text = pv.text.substring(0, 40);
            }
            drawText(c, pv, face(it.font), dp(30), dp(10), dp(8), dp(280));
            prev.setImageBitmap(b);
        };

        // Police (avec aperçu de chaque police)
        root.addView(label("Police"));
        HorizontalScrollView fs = new HorizontalScrollView(activity);
        fs.setHorizontalScrollBarEnabled(false);
        final LinearLayout fontRow = new LinearLayout(activity);
        fontRow.setOrientation(LinearLayout.HORIZONTAL);
        fontRow.setGravity(Gravity.CENTER_VERTICAL);
        fs.addView(fontRow);
        root.addView(fs);
        final Runnable[] rebuildFonts = new Runnable[1];
        rebuildFonts[0] = () -> {
            fontRow.removeAllViews();
            for (int i = 0; i < names.size() && i < faces.size(); i++) {
                final String nm = names.get(i);
                TextView ch = new TextView(activity);
                ch.setText(nm);
                ch.setTypeface(faces.get(i));
                ch.setTextSize(16f);
                ch.setPadding(dp(12), dp(8), dp(12), dp(8));
                chip(ch, nm.equals(it.font));
                ch.setOnClickListener(v -> {
                    it.font = nm;
                    rebuildFonts[0].run();
                    refresh[0].run();
                });
                fontRow.addView(ch, chipLp());
            }
            TextView plus = pill("+ Importer", false);
            plus.setOnClickListener(v -> textTool.openFontImport());
            fontRow.addView(plus, chipLp());
        };
        rebuildFonts[0].run();

        // Style
        root.addView(label("Style"));
        LinearLayout styleRow = new LinearLayout(activity);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView bBold = pill("Gras", it.bold);
        final TextView bItalic = pill("Italique", it.italic);
        bBold.setOnClickListener(v -> {
            it.bold = !it.bold;
            chip(bBold, it.bold);
            refresh[0].run();
        });
        bItalic.setOnClickListener(v -> {
            it.italic = !it.italic;
            chip(bItalic, it.italic);
            refresh[0].run();
        });
        styleRow.addView(bBold, chipLp());
        styleRow.addView(bItalic, chipLp());
        root.addView(styleRow);
        root.addView(label("Alignement"));
        LinearLayout alRow = new LinearLayout(activity);
        alRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] alB = new TextView[3];
        String[] alN = {"Gauche", "Centré", "Droite"};
        for (int ai = 0; ai < 3; ai++) {
            final int av = ai;
            alB[ai] = pill(alN[ai], it.align == ai);
            alB[ai].setOnClickListener(v -> {
                it.align = av;
                for (int k = 0; k < 3; k++) {
                    chip(alB[k], it.align == k);
                }
                refresh[0].run();
            });
            alRow.addView(alB[ai], chipLp());
        }
        root.addView(alRow);

        addSlider(root, "Taille", 1, 40, it.sizePct, " %", v -> {
            it.sizePct = v;
        });
        addPalette(root, "Couleur", it.color, v -> {
            it.color = v;
            refresh[0].run();
        });
        addSlider(root, "Bordure (épaisseur)", 0, 30, it.border, "", v -> {
            it.border = v;
            refresh[0].run();
        });
        addPalette(root, "Couleur de la bordure", it.borderColor, v -> {
            it.borderColor = v;
            refresh[0].run();
        });
        addSlider(root, "Espacement des lettres", -10, 50, it.spacing, "", v -> {
            it.spacing = v;
            refresh[0].run();
        });

        ScrollView sv = new ScrollView(activity);
        sv.addView(root);
        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle("Réglages du texte")
                .setView(sv)
                .setPositiveButton("Terminer", (d, w) -> commit(it, editing))
                .setNegativeButton("Annuler", (d, w) -> restoreHidden());
        if (editing) {
            b.setNeutralButton("Supprimer", (d, w) -> deleteText(it));
        }
        b.setOnCancelListener(d -> restoreHidden());
        b.setOnDismissListener(d -> textTool.setFontsChanged(null));
        textTool.setFontsChanged(() -> {
            reloadFaces();
            rebuildFonts[0].run();
            refresh[0].run();
        });
        b.show();
        refresh[0].run();
    }

    // ------------------------------------------------------------------
    // Dessin du texte et création du calque
    // ------------------------------------------------------------------

    private static List<String> wrap(String text, Paint p, float w) {
        List<String> out = new ArrayList<>();
        for (String para : text.split("\n", -1)) {
            if (w <= 0f || p.measureText(para) <= w) {
                out.add(para);
                continue;
            }
            StringBuilder cur = new StringBuilder();
            for (String word : para.split(" ", -1)) {
                String test = cur.length() == 0 ? word : cur.toString() + " " + word;
                if (cur.length() == 0 || p.measureText(test) <= w) {
                    cur.setLength(0);
                    cur.append(test);
                } else {
                    out.add(cur.toString());
                    cur.setLength(0);
                    cur.append(word);
                }
            }
            out.add(cur.toString());
        }
        return out;
    }

    /** Dessine le texte avec son origine en (x, y). Retourne {largeur, hauteur}. */
    private static float alignX(Item t, Paint p, String line, float x, float wrapW) {
        if (t.align == 0 || wrapW <= 0f) {
            return x;
        }
        float free = wrapW - p.measureText(line);
        if (free <= 0f) {
            return x;
        }
        return t.align == 1 ? x + free / 2f : x + free;
    }

    private float[] drawText(Canvas c, Item t, Typeface tf, float px, float x, float y, float wrapW) {
        int style = (t.bold ? Typeface.BOLD : 0) | (t.italic ? Typeface.ITALIC : 0);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        fill.setTypeface(Typeface.create(tf, style));
        fill.setTextSize(px);
        fill.setColor(t.color);
        fill.setLetterSpacing(t.spacing / 100f);
        Paint edge = null;
        if (t.border > 0) {
            edge = new Paint(fill);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(px * t.border / 50f);
            edge.setStrokeJoin(Paint.Join.ROUND);
            edge.setColor(t.borderColor);
        }
        List<String> lines = wrap(t.text, fill, wrapW);
        Paint.FontMetrics fm = fill.getFontMetrics();
        float lineH = (fm.descent - fm.ascent) * 1.05f;
        float yy = y - fm.ascent;
        if (t.bulle == 9) return dessinerSon(c, t, tf, px, x, y);
        dessinerBulle(c, t, lines, fill, px, x, y, wrapW, lineH);
        float maxW = 0f;
        for (String l : lines) {
            if (edge != null) {
                c.drawText(l, alignX(t, fill, l, x, wrapW), yy, edge);
            }
            c.drawText(l, alignX(t, fill, l, x, wrapW), yy, fill);
            maxW = Math.max(maxW, fill.measureText(l));
            yy += lineH;
        }
        return new float[]{maxW, lineH * lines.size()};
    }

    private String shorten(String t) {
        String s = t.replace("\n", " ").trim();
        return s.length() > 14 ? s.substring(0, 14) + "…" : s;
    }

    private void commit(Item it, boolean editing) {
        int pw = drawing.importPageW();
        int ph = drawing.importPageH();
        Bitmap bmp;
        try {
            bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            toast("Mémoire insuffisante");
            restoreHidden();
            return;
        }
        float px = Math.max(12f, pw * Math.max(1, it.sizePct) / 100f);
        float[] sz = drawText(new Canvas(bmp), it, face(it.font), px, it.x, it.y, it.boxW);
        it.w = it.align != 0 ? Math.max(sz[0], it.boxW) : sz[0];
        it.h = sz[1];
        final String oldId = it.layerId;
        int oldIdx = (editing && oldId != null) ? indexOf(oldId) : -1;
        hiddenId = null;
        drawing.beginGroup();
        if (!drawing.addImageLayer("Texte : " + shorten(it.text), bmp)) {
            drawing.endGroup(); toast("Impossible d'ajouter le texte pour l'instant");
            if (oldId != null) {
                int i0 = indexOf(oldId);
                if (i0 >= 0) {
                    drawing.setLayerVisibilitySilent(i0, true);
                }
            }
            return;
        }
        DrawingLayer nl = drawing.getSelectedLayer();
        if (nl == null) { drawing.endGroup(); return; }
        if (nl == null) {
            return;
        }
        if (oldIdx >= 0) {
            int o2 = indexOf(oldId);
            if (o2 >= 0) {
                drawing.setLayerVisibilitySilent(o2, true);
                drawing.deleteLayer(o2);
            }
            int ni = indexOf(nl.id);
            int target = Math.min(oldIdx, drawing.getLayers().size() - 1);
            if (ni >= 0 && ni != target) {
                drawing.moveLayer(ni, target);
            }
        }
        drawing.endGroup();
        it.layerId = nl.id;
        items.put(nl.id, it);
        last = it.copy();
        save();
    }

    private void deleteText(Item it) {
        hiddenId = null;
        if (it.layerId != null) {
            int idx = indexOf(it.layerId);
            if (idx >= 0) {
                drawing.deleteLayer(idx);
            }
            save();
        }
    }

    private android.view.View rangeeManga(final Item it, final EditText ed) {
        LinearLayout r = new LinearLayout(activity);
        String[] noms = {"Sans bulle", "Ovale", "Cri", "Pensée", "Narration", "Chuchoté", "BAM!", "BOOM", "CRAC", "SWOOSH", "ドドド", "ゴゴゴ", "Double", "Anguleuse", "Voix forte", "ギギギ", "ダダ!", "チッ"};
        for (int i = 0; i < noms.length; i++) {
            final int n = i;
            final String nom = noms[i];
            android.widget.Button b = new android.widget.Button(activity);
            b.setText(nom);
            b.setAllCaps(false);
            b.setOnClickListener(v -> {
                if (n < 6 || n == 12 || n == 13) {
                    it.bulle = n < 6 ? n : n - 6;
                } else {
                    it.bulle = n == 14 ? 0 : 9;
                    it.bold = true;
                    it.italic = true;
                    it.color = Color.BLACK;
                    it.border = n == 14 ? 14 : 10;
                    it.borderColor = Color.WHITE;
                    if (n != 14) it.sizePct = 18;
                    if (n != 14) ed.setText(nom);
                }
                if (live != null) live.invalidate();
            });
            r.addView(b);
        }
        android.widget.HorizontalScrollView s = new android.widget.HorizontalScrollView(activity);
        s.addView(r);
        return s;
    }

    private void dessinerBulle(Canvas c, Item t, List<String> lines, Paint p, float px, float x, float y, float wrapW, float lineH) {
        if (t.bulle == 0 || lines.isEmpty()) return;
        float g = Float.MAX_VALUE, d = -Float.MAX_VALUE;
        for (String l : lines) {
            float a = alignX(t, p, l, x, wrapW);
            g = Math.min(g, a);
            d = Math.max(d, a + p.measureText(l));
        }
        float cx = (g + d) / 2f, cy = y + lineH * lines.size() / 2f;
        float rx = (d - g) * 0.72f + px * 0.6f, ry = lineH * lines.size() * 0.72f + px * 0.5f;
        android.graphics.Path f = new android.graphics.Path();
        android.graphics.RectF o = new android.graphics.RectF(cx - rx, cy - ry, cx + rx, cy + ry);
        if (t.bulle == 2) {
            for (int i = 0; i < 32; i++) {
                double a = Math.PI * i / 16;
                float k = i % 2 == 0 ? 1.35f : 1.0f;
                float qx = cx + (float) Math.cos(a) * rx * k, qy = cy + (float) Math.sin(a) * ry * k;
                if (i == 0) f.moveTo(qx, qy); else f.lineTo(qx, qy);
            }
            f.close();
        } else if (t.bulle == 4) {
            f.addRect(cx - (d - g) / 2f - px * 0.6f, y - px * 0.4f, cx + (d - g) / 2f + px * 0.6f, y + lineH * lines.size() + px * 0.4f, android.graphics.Path.Direction.CW);
        } else {
            f.addOval(o, android.graphics.Path.Direction.CW);
            if (t.bulle == 3) {
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * i / 6;
                    android.graphics.Path q = new android.graphics.Path();
                    q.addCircle(cx + (float) Math.cos(a) * rx * 0.9f, cy + (float) Math.sin(a) * ry * 0.9f, Math.min(rx, ry) * 0.35f, android.graphics.Path.Direction.CW);
                    f.op(q, android.graphics.Path.Op.UNION);
                }
                f.addCircle(cx - rx * 0.6f, cy + ry * 1.55f, px * 0.3f, android.graphics.Path.Direction.CW);
                f.addCircle(cx - rx * 0.75f, cy + ry * 1.95f, px * 0.18f, android.graphics.Path.Direction.CW);
            }
            if (t.bulle == 1) {
                android.graphics.Path q = new android.graphics.Path();
                q.moveTo(cx - rx * 0.5f, cy + ry * 0.7f);
                q.lineTo(cx - rx * 0.75f, cy + ry * 1.6f);
                q.lineTo(cx - rx * 0.15f, cy + ry * 0.9f);
                q.close();
                f.op(q, android.graphics.Path.Op.UNION);
            }
        }
        if (t.bulle == 6) {
            f.reset();
            f.addOval(new android.graphics.RectF(cx - rx * 1.1f, cy - ry * 1.3f, cx + rx * 0.7f, cy + ry * 0.6f), android.graphics.Path.Direction.CW);
            android.graphics.Path q = new android.graphics.Path();
            q.addOval(new android.graphics.RectF(cx - rx * 0.7f, cy - ry * 0.6f, cx + rx * 1.1f, cy + ry * 1.3f), android.graphics.Path.Direction.CW);
            f.op(q, android.graphics.Path.Op.UNION);
        } else if (t.bulle == 7) {
            f.reset();
            float[] k = {-1.2f, -0.7f, -0.4f, -1.25f, 0.7f, -1.1f, 1.25f, -0.3f, 1.05f, 0.9f, 0.1f, 1.25f, -0.9f, 1.05f};
            f.moveTo(cx + k[0] * rx, cy + k[1] * ry);
            for (int i = 2; i < k.length; i += 2) f.lineTo(cx + k[i] * rx, cy + k[i + 1] * ry);
            f.close();
        }
        Paint b = new Paint(Paint.ANTI_ALIAS_FLAG);
        b.setColor(Color.WHITE);
        c.drawPath(f, b);
        b.setColor(Color.BLACK);
        b.setStyle(Paint.Style.STROKE);
        b.setStrokeWidth(Math.max(2f, px * 0.08f));
        if (t.bulle == 5) b.setPathEffect(new android.graphics.DashPathEffect(new float[]{px * 0.4f, px * 0.3f}, 0));
        c.drawPath(f, b);
    }

    private float[] dessinerSon(Canvas c, Item t, Typeface tf, float px, float x, float y) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create(tf, Typeface.BOLD));
        p.setTextSize(px);
        java.util.Random h = new java.util.Random(t.text.hashCode());
        android.graphics.Path tout = new android.graphics.Path();
        float a = x;
        for (int i = 0; i < t.text.length(); i++) {
            String s = t.text.substring(i, i + 1);
            android.graphics.Path g = new android.graphics.Path();
            p.getTextPath(s, 0, 1, 0, 0, g);
            android.graphics.Matrix m = new android.graphics.Matrix();
            float k = 0.85f + h.nextFloat() * 0.5f;
            m.setScale(k * 0.9f, k * 1.2f);
            m.postSkew(-0.25f, 0);
            m.postRotate(h.nextFloat() * 24 - 12);
            m.postTranslate(a, y + px + (h.nextFloat() - 0.5f) * px * 0.4f);
            g.transform(m);
            tout.addPath(g);
            a += p.measureText(s) * k;
        }
        p.setPathEffect(new android.graphics.DiscretePathEffect(px * 0.08f, px * 0.025f));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.MITER);
        p.setStrokeWidth(px * 0.18f);
        p.setColor(Color.WHITE);
        c.drawPath(tout, p);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeWidth(px * 0.035f);
        p.setColor(t.color);
        c.drawPath(tout, p);
        return new float[]{a - x, px * 1.5f};
    }
}
