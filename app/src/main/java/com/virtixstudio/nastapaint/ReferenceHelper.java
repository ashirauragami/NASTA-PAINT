package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;

/** Image de référence flottante : déplaçable, redimensionnable, jamais enregistrée. */
public class ReferenceHelper {

    public static final int REQ = 4001;

    private final Activity activity;
    private ImageView view;
    private ScaleGestureDetector scale;
    private float downX, downY, startX, startY;
    private boolean resync = false;

    public ReferenceHelper(Activity activity) {
        this.activity = activity;
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    public void onClick() {
        if (view == null) {
            pick();
            return;
        }
        panel();
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            activity.startActivityForResult(Intent.createChooser(i, "Choisir une image"), REQ);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, "Aucune application pour choisir une image",
                    Toast.LENGTH_LONG).show();
        }
    }

    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ && resultCode == Activity.RESULT_OK
                && data != null && data.getData() != null) {
            load(data.getData());
        }
    }

    private void load(final Uri uri) {
        new Thread(() -> {
            final Bitmap bmp = decode(uri, 1600);
            activity.runOnUiThread(() -> {
                if (activity.isFinishing()) {
                    return;
                }
                if (bmp == null) {
                    Toast.makeText(activity, "Impossible de lire cette image",
                            Toast.LENGTH_LONG).show();
                } else {
                    show(bmp);
                }
            });
        }).start();
    }

    private Bitmap decode(Uri uri, int max) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream in = activity.getContentResolver().openInputStream(uri);
            if (in == null) {
                return null;
            }
            try {
                BitmapFactory.decodeStream(in, null, o);
            } finally {
                in.close();
            }
            int sample = 1;
            while (o.outWidth / sample > max || o.outHeight / sample > max) {
                sample *= 2;
            }
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            in = activity.getContentResolver().openInputStream(uri);
            if (in == null) {
                return null;
            }
            try {
                return BitmapFactory.decodeStream(in, null, o);
            } finally {
                in.close();
            }
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    private void show(Bitmap bmp) {
        remove();
        ImageView iv = new ImageView(activity);
        iv.setImageBitmap(bmp);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setBackgroundColor(Color.WHITE);
        iv.setPadding(dp(2), dp(2), dp(2), dp(2));
        iv.setAlpha(0.9f);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(160), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.leftMargin = dp(8);
        lp.topMargin = dp(60);

        scale = new ScaleGestureDetector(activity,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector det) {
                        if (view == null) {
                            return true;
                        }
                        ViewGroup.LayoutParams p = view.getLayoutParams();
                        int maxW = activity.getResources().getDisplayMetrics().widthPixels;
                        p.width = Math.max(dp(80),
                                Math.min(maxW, Math.round(p.width * det.getScaleFactor())));
                        view.setLayoutParams(p);
                        sizePct = Math.max(1, Math.min(100, p.width * 100 / maxW));
                        return true;
                    }
                });

        iv.setOnTouchListener((v, e) -> {
            if (locked) {
                return false;
            }
            scale.onTouchEvent(e);
            if (scale.isInProgress()) {
                resync = true;
                return true;
            }
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX();
                    downY = e.getRawY();
                    startX = v.getTranslationX();
                    startY = v.getTranslationY();
                    resync = false;
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    resync = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (e.getPointerCount() == 1) {
                        if (resync) {
                            downX = e.getRawX();
                            downY = e.getRawY();
                            startX = v.getTranslationX();
                            startY = v.getTranslationY();
                            resync = false;
                        } else {
                            v.setTranslationX(startX + e.getRawX() - downX);
                            v.setTranslationY(startY + e.getRawY() - downY);
                        }
                    }
                    break;
                default:
                    break;
            }
            return true;
        });

        activity.addContentView(iv, lp);
        view = iv;
        apply();
    }

    private interface IntSet {
        void on(int v);
    }

    private interface BoolSet {
        void on(boolean b);
    }

    private float opac = 0.9f;
    private int sizePct = 40;
    private int rotDeg = 0;
    private boolean flipped = false, locked = false, gray = false, whiteBg = true, hidden = false;

    private void apply() {
        if (view == null) {
            return;
        }
        view.setAlpha(opac);
        ViewGroup.LayoutParams p = view.getLayoutParams();
        int maxW = activity.getResources().getDisplayMetrics().widthPixels;
        p.width = Math.max(dp(80), maxW * sizePct / 100);
        view.setLayoutParams(p);
        view.setRotation(rotDeg);
        view.setScaleX(flipped ? -1f : 1f);
        view.setBackgroundColor(whiteBg ? Color.WHITE : Color.TRANSPARENT);
        if (gray) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0f);
            view.setColorFilter(new ColorMatrixColorFilter(cm));
        } else {
            view.clearColorFilter();
        }
        view.setVisibility(hidden ? View.INVISIBLE : View.VISIBLE);
    }

    private TextView tv(String s, int sp, int color) {
        TextView t = new TextView(activity);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView chip(String label) {
        TextView t = tv(label, 13, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(42));
        t.setPadding(dp(6), 0, dp(6), 0);
        return t;
    }

    private void paint(TextView t, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? Ui.TEXT : 0);
        g.setCornerRadius(dp(4));
        if (!on) {
            g.setStroke(dp(1), Ui.BORDER_BTN);
        }
        t.setBackground(g);
        t.setTextColor(on ? Ui.BG : Ui.TEXT);
        t.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
    }

    private View toggle(String label, boolean init, final BoolSet set) {
        final boolean[] st = {init};
        final TextView t = chip(label);
        paint(t, st[0]);
        t.setOnClickListener(x -> {
            st[0] = !st[0];
            paint(t, st[0]);
            set.on(st[0]);
        });
        return t;
    }

    private View action(String label, int color, final Runnable r) {
        TextView t = chip(label);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0);
        g.setCornerRadius(dp(4));
        g.setStroke(dp(1), Ui.BORDER_BTN);
        t.setBackground(g);
        t.setTextColor(color);
        t.setOnClickListener(x -> r.run());
        return t;
    }

    private View rangee(View... items) {
        LinearLayout r = new LinearLayout(activity);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(10), 0, 0);
        for (int i = 0; i < items.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.leftMargin = dp(6);
            }
            r.addView(items[i], lp);
        }
        return r;
    }

    private View slider(String name, final int min, int max, int val, final IntSet set, final String unit) {
        LinearLayout c = new LinearLayout(activity);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(0, dp(10), 0, 0);
        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL);
        final TextView vt = tv(val + unit, 13, Ui.DIM);
        top.addView(tv(name, 13, Ui.TEXT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(vt);
        SeekBar sb = new SeekBar(activity);
        sb.setMax(max - min);
        sb.setProgress(val - min);
        sb.getProgressDrawable().setColorFilter(Ui.TEXT, PorterDuff.Mode.SRC_IN);
        sb.getThumb().setColorFilter(Ui.TEXT, PorterDuff.Mode.SRC_IN);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                int v = p + min;
                vt.setText(v + unit);
                if (user) {
                    set.on(v);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        c.addView(top);
        c.addView(sb);
        return c;
    }

    private void panel() {
        final android.app.Dialog dl = new android.app.Dialog(activity);
        dl.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(16), dp(20), dp(16));
        box.setBackgroundColor(0xF2111113);
        TextView title = tv("Image de référence", 17, Ui.TEXT);
        title.setTypeface(null, Typeface.BOLD);
        box.addView(title);
        box.addView(slider("Opacité", 10, 100, Math.round(opac * 100), v -> {
            opac = v / 100f;
            apply();
        }, " %"));
        box.addView(slider("Taille", 10, 100, sizePct, v -> {
            sizePct = v;
            apply();
        }, " %"));
        box.addView(slider("Rotation", 0, 359, rotDeg, v -> {
            rotDeg = v;
            apply();
        }, "°"));
        box.addView(rangee(
                toggle("Miroir", flipped, on -> {
                    flipped = on;
                    apply();
                }),
                toggle("Verrouiller", locked, on -> locked = on)));
        box.addView(rangee(
                toggle("Niveaux de gris", gray, on -> {
                    gray = on;
                    apply();
                }),
                toggle("Fond blanc", whiteBg, on -> {
                    whiteBg = on;
                    apply();
                })));
        box.addView(rangee(
                action("Changer l'image", Ui.TEXT, () -> {
                    dl.dismiss();
                    pick();
                }),
                action(hidden ? "Afficher" : "Masquer", Ui.TEXT, () -> {
                    hidden = !hidden;
                    apply();
                    dl.dismiss();
                }),
                action("Supprimer", Ui.DANGER, () -> {
                    dl.dismiss();
                    remove();
                })));
        dl.setContentView(box);
        Window w = dl.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dl.show();
    }

    private void remove() {
        if (view != null) {
            ViewGroup parent = (ViewGroup) view.getParent();
            if (parent != null) {
                parent.removeView(view);
            }
            view.setImageDrawable(null);
            view = null;
        }
    }
}
