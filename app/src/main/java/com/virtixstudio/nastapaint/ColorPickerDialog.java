package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/** Un seul rond de couleur en bas. Un appui ouvre la roue de couleurs. */
final class ColorPickerDialog {

    interface OnColor {
        void onColor(int color);
    }

    private ColorPickerDialog() {
    }

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static String hex(int c) {
        return String.format("#%06X", 0xFFFFFF & c);
    }

    /** Appui long (0,5 s) : copie le code de la couleur dans le presse-papiers. */
    private static void copyColor(Context c, View v, int color) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("couleur", hex(color)));
        }
        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        Toast.makeText(c, "Couleur copiée : " + hex(color), Toast.LENGTH_SHORT).show();
    }

    private static void paintDot(View v, int color, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setStroke(dp(c, 3), Color.WHITE);
        v.setBackground(g);
    }

    /** Remplace toutes les pastilles de la barre par un seul rond. */
    static void setup(final Activity a, LinearLayout row, final DrawingView view,
                      int initial, final Runnable onChosen) {
        final int[] cur = {initial};
        row.removeAllViews();

        final View dot = new View(a);
        int size = dp(a, 44);
        int m = dp(a, 6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMargins(m, m, m, m);
        dot.setLayoutParams(lp);
        paintDot(dot, cur[0], a);

        dot.setOnClickListener(v -> show(a, cur[0], color -> {
            cur[0] = color;
            view.setColor(color);
            paintDot(dot, color, a);
            if (onChosen != null) {
                onChosen.run();
            }
        }));

        dot.setOnLongClickListener(v -> {
            copyColor(a, v, cur[0]);
            return true;
        });

        row.addView(dot);
        view.setColor(cur[0]);
    }

    private interface IntChange {
        void on(int v);
    }

    private static TextView roundBtn(Activity a, String t, View.OnClickListener l) {
        TextView b = new TextView(a);
        b.setText(t);
        b.setTextColor(Color.WHITE);
        b.setTextSize(18);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFF000000);
        b.setBackground(g);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(a, 32), dp(a, 32));
        lp.leftMargin = dp(a, 4);
        lp.rightMargin = dp(a, 4);
        b.setLayoutParams(lp);
        return b;
    }

    private static SeekBar slider(Activity a, LinearLayout parent, int max, final String suffix,
                                  final boolean[] busy, final IntChange l) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final TextView val = new TextView(a);
        val.setTextColor(Color.WHITE);
        val.setTextSize(15);
        val.setGravity(Gravity.CENTER);
        row.addView(val, new LinearLayout.LayoutParams(dp(a, 52), ViewGroup.LayoutParams.WRAP_CONTENT));
        final SeekBar sb = new SeekBar(a);
        sb.setMax(max);
        sb.setProgressTintList(ColorStateList.valueOf(Color.WHITE));
        sb.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        row.addView(roundBtn(a, "\u2212", v -> sb.setProgress(sb.getProgress() - 1)));
        row.addView(sb, new LinearLayout.LayoutParams(0, dp(a, 44), 1f));
        row.addView(roundBtn(a, "+", v -> sb.setProgress(sb.getProgress() + 1)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                val.setText(p + suffix);
                if (!busy[0]) {
                    l.on(p);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        val.setText("0" + suffix);
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sb;
    }

    private static final int[] PALETTE = {
            0xFF000000, 0xFF404040, 0xFF808080, 0xFFC0C0C0, 0xFFFFFFFF, 0xFFFFE5DB,
            0xFF7F0000, 0xFFE00000, 0xFFFF6A00, 0xFFFFB000, 0xFFFFE600, 0xFFB5E61D,
            0xFF00A651, 0xFF00C9A7, 0xFF00B7EB, 0xFF0066CC, 0xFF1A1AA6, 0xFF5B2A86,
            0xFF9B30D9, 0xFFFF2FA0, 0xFFFF8FB1, 0xFF8B5A2B, 0xFFD2A679, 0xFFF5D0B0
    };

    static void show(final Activity a, final int initial, final OnColor done) {
        final float[] hsv = new float[3];
        Color.colorToHSV(initial, hsv);
        final int[] alpha = {Color.alpha(initial) == 0 ? 255 : Color.alpha(initial)};
        final boolean[] busy = {false};
        final boolean[] typing = {false};
        final int oldColor = initial | 0xFF000000;

        final WheelView wheel = new WheelView(a);
        wheel.setColor(initial);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF0505050);
        bg.setCornerRadius(dp(a, 18));
        root.setBackground(bg);
        root.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), 0);

        // En-tête : titre + aperçu ancien / nouveau
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(a);
        title.setText("Couleur");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final View oldBox = new View(a);
        final View newBox = new View(a);
        oldBox.setBackgroundColor(oldColor);
        head.addView(oldBox, new LinearLayout.LayoutParams(dp(a, 50), dp(a, 38)));
        head.addView(newBox, new LinearLayout.LayoutParams(dp(a, 50), dp(a, 38)));
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wl.gravity = Gravity.CENTER_HORIZONTAL;
        wl.topMargin = dp(a, 8);
        root.addView(wheel, wl);

        final EditText hexField = new EditText(a);
        hexField.setSingleLine(true);
        hexField.setTextColor(Color.WHITE);
        hexField.setBackground(null);
        hexField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        root.addView(hexField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Panneau Palette
        final LinearLayout palette = new LinearLayout(a);
        palette.setOrientation(LinearLayout.VERTICAL);
        final int cols = 6;
        LinearLayout prow = null;
        for (int i = 0; i < PALETTE.length; i++) {
            if (i % cols == 0) {
                prow = new LinearLayout(a);
                palette.addView(prow, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 42)));
            }
            final int pc = PALETTE[i];
            View sw = new View(a);
            GradientDrawable g = new GradientDrawable();
            g.setColor(pc);
            g.setCornerRadius(dp(a, 6));
            g.setStroke(dp(a, 1), 0x66FFFFFF);
            sw.setBackground(g);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            sp.setMargins(dp(a, 3), dp(a, 3), dp(a, 3), dp(a, 3));
            sw.setOnClickListener(v -> {
                Color.colorToHSV(pc, hsv);
                wheel.setColor(pc);
                syncAll(a, hsv, alpha, newBox, hexField, typing);
            });
            prow.addView(sw, sp);
        }

        // Panneaux RVB et HSB
        final LinearLayout rvb = new LinearLayout(a);
        rvb.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout hsbP = new LinearLayout(a);
        hsbP.setOrientation(LinearLayout.VERTICAL);

        final SeekBar[] rgb = new SeekBar[3];
        for (int k = 0; k < 3; k++) {
            final int ch = k;
            rgb[k] = slider(a, rvb, 255, "", busy, v -> {
                int c = Color.HSVToColor(hsv);
                int r = Color.red(c);
                int gg = Color.green(c);
                int b = Color.blue(c);
                if (ch == 0) r = v; else if (ch == 1) gg = v; else b = v;
                setHsvKeepHue(hsv, Color.rgb(r, gg, b));
                wheel.setColor(Color.HSVToColor(hsv));
                syncAll(a, hsv, alpha, newBox, hexField, typing);
            });
        }
        final SeekBar[] hs = new SeekBar[3];
        final int[] maxes = {360, 100, 100};
        for (int k = 0; k < 3; k++) {
            final int ch = k;
            hs[k] = slider(a, hsbP, maxes[k], "", busy, v -> {
                hsv[ch] = ch == 0 ? v : v / 100f;
                wheel.setColor(Color.HSVToColor(hsv));
                syncAll(a, hsv, alpha, newBox, hexField, typing);
            });
        }

        final FrameLayout panels = new FrameLayout(a);
        panels.addView(palette);
        panels.addView(rvb);
        panels.addView(hsbP);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pl.topMargin = dp(a, 6);
        root.addView(panels, pl);

        // Opacité
        final SeekBar opa = slider(a, root, 100, "%", busy, v -> {
            alpha[0] = Math.round(v * 2.55f);
            syncAll(a, hsv, alpha, newBox, hexField, typing);
        });

        // Onglets
        final String[] names = {"Palette", "RVB", "HSB"};
        final View[] views = {palette, rvb, hsbP};
        final TextView[] tabs = new TextView[3];
        LinearLayout tabBar = new LinearLayout(a);
        tabBar.setBackgroundColor(0xFF000000);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            tabs[i] = new TextView(a);
            tabs[i].setText(names[i]);
            tabs[i].setGravity(Gravity.CENTER);
            tabs[i].setTextSize(14);
            tabs[i].setPadding(0, dp(a, 14), 0, dp(a, 14));
            tabs[i].setOnClickListener(v -> {
                for (int j = 0; j < 3; j++) {
                    views[j].setVisibility(j == idx ? View.VISIBLE : View.GONE);
                    tabs[j].setTextColor(j == idx ? 0xFF5B9BF0 : Color.WHITE);
                }
            });
            tabBar.addView(tabs[i], new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = dp(a, 6);
        root.addView(tabBar, tl);
        tabs[1].performClick();

        // Liaisons
        oldBox.setOnLongClickListener(v -> {
            copyColor(a, v, oldColor);
            return true;
        });
        newBox.setOnLongClickListener(v -> {
            copyColor(a, v, Color.HSVToColor(hsv));
            return true;
        });
        wheel.setListener(c -> {
            Color.colorToHSV(c, hsv);
            syncAll(a, hsv, alpha, newBox, hexField, typing);
        });
        hexField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                if (typing[0]) {
                    return;
                }
                String t = e.toString().trim();
                if (t.startsWith("#")) {
                    t = t.substring(1);
                }
                if (t.length() != 6) {
                    return;
                }
                try {
                    int c = Color.parseColor("#" + t);
                    setHsvKeepHue(hsv, c);
                    wheel.setColor(c);
                    typing[0] = true;
                    syncAll(a, hsv, alpha, newBox, hexField, typing);
                    typing[0] = false;
                } catch (IllegalArgumentException ignored) {
                    // Code incomplet ou invalide : on attend.
                }
            }
        });

        // Les curseurs lisent l'état à chaque synchro
        syncSliders = () -> {
            busy[0] = true;
            int c = Color.HSVToColor(hsv);
            rgb[0].setProgress(Color.red(c));
            rgb[1].setProgress(Color.green(c));
            rgb[2].setProgress(Color.blue(c));
            hs[0].setProgress(Math.round(hsv[0]));
            hs[1].setProgress(Math.round(hsv[1] * 100));
            hs[2].setProgress(Math.round(hsv[2] * 100));
            opa.setProgress(Math.round(alpha[0] / 2.55f));
            busy[0] = false;
        };
        syncAll(a, hsv, alpha, newBox, hexField, typing);

        final AlertDialog dlg = new AlertDialog.Builder(a)
                .setView(root)
                .setPositiveButton("OK", (d, w) ->
                        done.onColor((alpha[0] << 24) | (Color.HSVToColor(hsv) & 0xFFFFFF)))
                .setNegativeButton("Annuler", null)
                .create();
        dlg.setOnDismissListener(d -> syncSliders = null);
        dlg.show();
        dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.WHITE);
        dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.WHITE);
    }

    private static Runnable syncSliders;

    private static void setHsvKeepHue(float[] hsv, int c) {
        float[] t = new float[3];
        Color.colorToHSV(c, t);
        if (t[1] > 0.001f && t[2] > 0.001f) {
            hsv[0] = t[0];
        }
        hsv[1] = t[1];
        hsv[2] = t[2];
    }

    private static void syncAll(Context c, float[] hsv, int[] alpha, View newBox,
                                EditText hexField, boolean[] typing) {
        int rgb = Color.HSVToColor(hsv);
        newBox.setBackgroundColor((alpha[0] << 24) | (rgb & 0xFFFFFF));
        if (!typing[0]) {
            typing[0] = true;
            hexField.setText(hex(rgb));
            typing[0] = false;
        }
        if (syncSliders != null) {
            syncSliders.run();
        }
    }

    /** Anneau des teintes + carré saturation/luminosité. */
    static class WheelView extends View {

        private float hue = 0f;
        private float sat = 1f;
        private float val = 1f;

        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sqPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF sq = new RectF();
        private final int[] hueColors = new int[13];

        private float cx;
        private float cy;
        private float outerR;
        private float ringW;
        private float sqHalf;
        private int mode = 0;
        private OnColor listener;

        WheelView(Context c) {
            super(c);
            for (int i = 0; i < hueColors.length; i++) {
                hueColors[i] = Color.HSVToColor(new float[]{i * 30f, 1f, 1f});
            }
            ringPaint.setStyle(Paint.Style.STROKE);
            fill.setStyle(Paint.Style.FILL);
            white.setStyle(Paint.Style.STROKE);
            white.setColor(Color.WHITE);
            white.setStrokeWidth(dp(c, 3));
            dark.setStyle(Paint.Style.STROKE);
            dark.setColor(0x88000000);
            dark.setStrokeWidth(dp(c, 1));
        }

        void setListener(OnColor l) {
            listener = l;
        }

        int getColor() {
            return Color.HSVToColor(new float[]{hue, sat, val});
        }

        void setColor(int c) {
            float[] hsv = new float[3];
            Color.colorToHSV(c, hsv);
            if (hsv[1] > 0.001f && hsv[2] > 0.001f) {
                hue = hsv[0];
            }
            sat = hsv[1];
            val = hsv[2];
            rebuildSquare();
            invalidate();
        }

        private void notifyColor() {
            if (listener != null) {
                listener.onColor(getColor());
            }
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            if (w <= 0) {
                w = dp(getContext(), 280);
            }
            int s = Math.min(w, dp(getContext(), 280));
            setMeasuredDimension(s, s);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            float size = Math.min(w, h);
            cx = w / 2f;
            cy = h / 2f;
            outerR = size / 2f - dp(getContext(), 8);
            ringW = outerR * 0.22f;
            float inner = outerR - ringW;
            sqHalf = inner * 0.68f;
            sq.set(cx - sqHalf, cy - sqHalf, cx + sqHalf, cy + sqHalf);
            ringPaint.setStrokeWidth(ringW);
            ringPaint.setShader(new SweepGradient(cx, cy, hueColors, null));
            rebuildSquare();
        }

        private void rebuildSquare() {
            if (sq.isEmpty()) {
                return;
            }
            int hc = Color.HSVToColor(new float[]{hue, 1f, 1f});
            Shader v = new LinearGradient(sq.left, sq.top, sq.left, sq.bottom,
                    Color.WHITE, Color.BLACK, Shader.TileMode.CLAMP);
            Shader s = new LinearGradient(sq.left, sq.top, sq.right, sq.top,
                    Color.WHITE, hc, Shader.TileMode.CLAMP);
            sqPaint.setShader(new ComposeShader(v, s, PorterDuff.Mode.MULTIPLY));
        }

        private void marker(Canvas c, float x, float y, int color) {
            float r = dp(getContext(), 11);
            fill.setColor(color | 0xFF000000);
            c.drawCircle(x, y, r, fill);
            c.drawCircle(x, y, r, white);
            c.drawCircle(x, y, r + dp(getContext(), 2), dark);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float ringR = outerR - ringW / 2f;
            canvas.drawCircle(cx, cy, ringR, ringPaint);
            canvas.drawRect(sq, sqPaint);

            double ang = Math.toRadians(hue);
            marker(canvas,
                    cx + (float) Math.cos(ang) * ringR,
                    cy + (float) Math.sin(ang) * ringR,
                    Color.HSVToColor(new float[]{hue, 1f, 1f}));

            marker(canvas,
                    sq.left + sat * 2f * sqHalf,
                    sq.top + (1f - val) * 2f * sqHalf,
                    getColor());
        }

        private static float clamp(float v) {
            return Math.max(0f, Math.min(1f, v));
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX();
            float y = e.getY();
            float dx = x - cx;
            float dy = y - cy;

            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    float d = (float) Math.hypot(dx, dy);
                    float pad = dp(getContext(), 8);
                    if (d >= outerR - ringW - pad && d <= outerR + pad * 1.5f) {
                        mode = 1;
                    } else if (x >= sq.left - pad && x <= sq.right + pad
                            && y >= sq.top - pad && y <= sq.bottom + pad) {
                        mode = 2;
                    } else {
                        mode = 0;
                        return true;
                    }
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    mode = 0;
                    return true;
                default:
                    break;
            }

            if (mode == 1) {
                float h = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (h < 0f) {
                    h += 360f;
                }
                hue = h;
                rebuildSquare();
                notifyColor();
                invalidate();
            } else if (mode == 2) {
                sat = clamp((x - sq.left) / (2f * sqHalf));
                val = 1f - clamp((y - sq.top) / (2f * sqHalf));
                notifyColor();
                invalidate();
            }
            return true;
        }
    }
}
