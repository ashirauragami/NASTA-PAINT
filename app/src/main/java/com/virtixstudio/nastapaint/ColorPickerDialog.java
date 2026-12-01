package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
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
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

    static void show(final Activity a, int initial, final OnColor done) {
        final WheelView wheel = new WheelView(a);
        wheel.setColor(initial);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 16), dp(a, 8), dp(a, 16), dp(a, 8));

        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wl.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(wheel, wl);

        LinearLayout boxes = new LinearLayout(a);
        boxes.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.topMargin = dp(a, 10);

        final View oldBox = new View(a);
        final View newBox = new View(a);
        oldBox.setBackgroundColor(initial | 0xFF000000);
        newBox.setBackgroundColor(initial | 0xFF000000);
        boxes.addView(oldBox, new LinearLayout.LayoutParams(0, dp(a, 40), 1f));
        boxes.addView(newBox, new LinearLayout.LayoutParams(0, dp(a, 40), 1f));
        oldBox.setOnLongClickListener(v -> {
            copyColor(a, v, initial);
            return true;
        });
        newBox.setOnLongClickListener(v -> {
            copyColor(a, v, wheel.getColor());
            return true;
        });
        root.addView(boxes, bl);

        final EditText hexField = new EditText(a);
        hexField.setSingleLine(true);
        hexField.setGravity(Gravity.CENTER);
        hexField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        hexField.setText(hex(initial));
        root.addView(hexField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final boolean[] updating = {false};

        wheel.setListener(c -> {
            newBox.setBackgroundColor(c | 0xFF000000);
            updating[0] = true;
            hexField.setText(hex(c));
            updating[0] = false;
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
                if (updating[0]) {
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
                    wheel.setColor(c);
                    newBox.setBackgroundColor(c | 0xFF000000);
                } catch (IllegalArgumentException ignored) {
                    // Code incomplet ou invalide : on attend.
                }
            }
        });

        ScrollView scroll = new ScrollView(a);
        scroll.addView(root);

        new AlertDialog.Builder(a)
                .setTitle("Couleur")
                .setView(scroll)
                .setPositiveButton("OK", (d, w) -> done.onColor(wheel.getColor()))
                .setNegativeButton("Annuler", null)
                .show();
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
