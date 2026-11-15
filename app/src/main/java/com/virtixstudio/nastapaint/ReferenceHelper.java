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
        new AlertDialog.Builder(activity)
                .setTitle("Image de référence")
                .setItems(new CharSequence[]{"Changer l'image", "Supprimer la référence"},
                        (d, which) -> {
                            if (which == 0) {
                                pick();
                            } else {
                                remove();
                            }
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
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
                        return true;
                    }
                });

        iv.setOnTouchListener((v, e) -> {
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
