package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;

/** Import d'image comme nouveau calque, avec cadre de transformation. */
public class ImageImporter {

    public static final int REQ = 4002;

    private final Activity activity;
    private final DrawingView drawing;
    private FrameLayout overlay;
    private TransformView transformView;
    private String pendingName;

    public ImageImporter(Activity activity, DrawingView drawing) {
        this.activity = activity;
        this.drawing = drawing;
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    private void toast(String msg) {
        Toast.makeText(activity, msg, Toast.LENGTH_LONG).show();
    }

    public boolean isActive() {
        return overlay != null;
    }

    public void cancel() {
        close();
    }

    public void start() {
        pendingName = null;
        if (drawing.importPageW() <= 0 || drawing.importPageH() <= 0) {
            return;
        }
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            activity.startActivityForResult(
                    Intent.createChooser(i, "Choisir une image"), REQ);
        } catch (ActivityNotFoundException e) {
            toast("Aucune application pour choisir une image");
        }
    }

    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ || resultCode != Activity.RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        final Uri uri = data.getData();
        new Thread(() -> {
            final Bitmap bmp = decode(uri);
            activity.runOnUiThread(() -> {
                if (activity.isFinishing()) {
                    return;
                }
                if (bmp == null) {
                    toast("Impossible de lire cette image");
                } else {
                    show(bmp);
                }
            });
        }).start();
    }

    // ------------------------------------------------------------------
    // Lecture de l'image
    // ------------------------------------------------------------------

    private Bitmap decode(Uri uri) {
        int pageMax = Math.max(drawing.importPageW(), drawing.importPageH());
        int max = Math.max(1024, Math.min(3072, pageMax * 2));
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
            if (o.outWidth <= 0 || o.outHeight <= 0) {
                return null;
            }
            int sample = 1;
            while (o.outWidth / sample > max || o.outHeight / sample > max) {
                sample *= 2;
            }
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            in = activity.getContentResolver().openInputStream(uri);
            if (in == null) {
                return null;
            }
            Bitmap bmp;
            try {
                bmp = BitmapFactory.decodeStream(in, null, o);
            } finally {
                in.close();
            }
            if (bmp == null) {
                return null;
            }
            return applyExif(uri, bmp);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    private Bitmap applyExif(Uri uri, Bitmap bmp) {
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try {
            InputStream in = activity.getContentResolver().openInputStream(uri);
            if (in != null) {
                try {
                    orientation = new ExifInterface(in).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL);
                } finally {
                    in.close();
                }
            }
        } catch (IOException | RuntimeException e) {
            return bmp;
        }
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                m.postRotate(90f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                m.postRotate(180f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                m.postRotate(270f);
                break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                m.postScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                m.postRotate(90f);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                m.postRotate(270f);
                m.postScale(-1f, 1f);
                break;
            default:
                return bmp;
        }
        try {
            Bitmap out = Bitmap.createBitmap(
                    bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (out != bmp) {
                bmp.recycle();
            }
            return out;
        } catch (OutOfMemoryError e) {
            return bmp;
        }
    }

    // ------------------------------------------------------------------
    // Écran de transformation
    // ------------------------------------------------------------------

    private Button barButton(String text, boolean primary) {
        Button b = new Button(activity);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15f);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(14));
        if (primary) {
            g.setColor(Color.WHITE);
            b.setTextColor(Color.BLACK);
        } else {
            g.setColor(0xFF000000); g.setStroke(dp(2), 0xFFFFFFFF);
            b.setTextColor(Color.WHITE);
        }
        b.setBackground(g);
        return b;
    }

    private void show(Bitmap bmp) {
        close();

        final FrameLayout root = new FrameLayout(activity);
        transformView = new TransformView(activity, drawing, bmp);
        root.addView(transformView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        final TextView hint = new TextView(activity);
        hint.setText("Glisse pour déplacer · coins : taille · rond du haut : rotation · 2 doigts : zoom");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(12f);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable hg = new GradientDrawable();
        hg.setCornerRadius(dp(10));
        hg.setColor(0xAA000000);
        hint.setBackground(hg);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hlp.topMargin = dp(64);
        hlp.leftMargin = dp(16);
        hlp.rightMargin = dp(16);
        root.addView(hint, hlp);
        hint.postDelayed(() -> hint.setVisibility(View.GONE), 4500L);

        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setBackgroundColor(0xF2000000);
        bar.setPadding(dp(8), dp(8), dp(8), dp(8));

        Button cancel = barButton("✕  Annuler", false);
        Button ok = barButton("✓  Valider", true);
        cancel.setOnClickListener(v -> close());
        ok.setOnClickListener(v -> confirm());

        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        l1.setMargins(dp(4), 0, dp(4), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        l2.setMargins(dp(4), 0, dp(4), 0);
        bar.addView(cancel, l1);
        bar.addView(ok, l2);

        root.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        activity.addContentView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        overlay = root;
    }

    private void confirm() {
        if (transformView == null) {
            return;
        }
        Bitmap result = null;
        boolean added = false;
        try {
            result = transformView.render();
            added = drawing.addImageLayer(
                    (pendingName != null ? pendingName : "Image ") + (drawing.getLayers().size() + 1), result);
        } catch (OutOfMemoryError e) {
            added = false;
        }
        if (!added) {
            if (result != null && !result.isRecycled()) {
                result.recycle();
            }
            toast("Impossible d'ajouter l'image (mémoire insuffisante ?)");
        }
        close();
    }

    private void close() {
        if (overlay != null) {
            ViewGroup parent = (ViewGroup) overlay.getParent();
            if (parent != null) {
                parent.removeView(overlay);
            }
            overlay = null;
        }
        transformView = null;
    }

    // ------------------------------------------------------------------
    // Vue de transformation : cadre bleu, poignées, gestes
    // ------------------------------------------------------------------

    private static class TransformView extends View {

        private static final int NONE = 0;
        private static final int MOVE = 1;
        private static final int SCALE = 2;
        private static final int ROTATE = 3;
        private static final int PINCH = 4;

        private final DrawingView drawing;
        private final Bitmap bmp;
        private final float bw;
        private final float bh;
        private final float density;

        private final Matrix pageToScreen = new Matrix();
        private final Matrix screenToPage = new Matrix();
        private final Matrix imgToScreen = new Matrix();
        private final Matrix inv = new Matrix();
        private final Matrix tmp = new Matrix();
        private final float[] corner = new float[8];
        private final float[] one = new float[2];
        private final float[] vals = new float[9];
        private final int[] locA = new int[2];
        private final int[] locB = new int[2];

        private final Paint bmpPaint =
                new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // État de l'image, en coordonnées de la page
        private float cx;
        private float cy;
        private float scale;
        private float angle;
        private final float minScale;
        private final float maxScale;

        private int mode = NONE;
        private float lastX;
        private float lastY;
        private float lastFx;
        private float lastFy;
        private float lastDist;
        private float lastAng;
        private float startScale;
        private float startDist;
        private float startTouchAng;
        private float startAngle;
        private float rotX;
        private float rotY;
        private float centerX;
        private float centerY;
        private boolean pagePan;
        private float panX;
        private float panY;

        TransformView(Context ctx, DrawingView d, Bitmap b) {
            super(ctx);
            drawing = d;
            bmp = b;
            bw = b.getWidth();
            bh = b.getHeight();
            density = ctx.getResources().getDisplayMetrics().density;

            float pw = d.importPageW();
            float ph = d.importPageH();
            float fit = Math.min(pw / bw, ph / bh);
            scale = Math.min(fit * 0.9f, 1f);
            minScale = Math.min(fit, 1f) * 0.1f;
            maxScale = Math.max(fit, 1f) * 8f;
            cx = pw / 2f;
            cy = ph / 2f;
            angle = 0f;

            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setColor(0xFF2196F3);
            linePaint.setStrokeWidth(2f * density);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(Color.WHITE);
        }

        private static float dist(float x1, float y1, float x2, float y2) {
            return (float) Math.hypot(x2 - x1, y2 - y1);
        }

        private float clamp(float s) {
            return Math.max(minScale, Math.min(maxScale, s));
        }

        private void updateMatrices() {
            drawing.getLocationInWindow(locA);
            getLocationInWindow(locB);
            pageToScreen.set(drawing.importViewMatrix());
            pageToScreen.postTranslate(locA[0] - locB[0], locA[1] - locB[1]);
            pageToScreen.invert(screenToPage);
        }

        private float pageScale() {
            pageToScreen.getValues(vals);
            float s = vals[Matrix.MSCALE_X];
            return s > 0f ? s : 1f;
        }

        private void imageToPage(Matrix m) {
            m.reset();
            m.postTranslate(-bw / 2f, -bh / 2f);
            m.postScale(scale, scale);
            m.postRotate(angle);
            m.postTranslate(cx, cy);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            updateMatrices();
            imageToPage(tmp);

            // Partie hors page : affichée en transparence
            canvas.save();
            canvas.concat(pageToScreen);
            canvas.concat(tmp);
            bmpPaint.setAlpha(70);
            canvas.drawBitmap(bmp, 0f, 0f, bmpPaint);
            canvas.restore();

            // Partie dans la page : pleine opacité
            canvas.save();
            canvas.concat(pageToScreen);
            canvas.clipRect(0f, 0f, drawing.importPageW(), drawing.importPageH());
            canvas.concat(tmp);
            bmpPaint.setAlpha(255);
            canvas.drawBitmap(bmp, 0f, 0f, bmpPaint);
            canvas.restore();

            // Cadre et poignées
            imgToScreen.set(tmp);
            imgToScreen.postConcat(pageToScreen);
            corner[0] = 0f;
            corner[1] = 0f;
            corner[2] = bw;
            corner[3] = 0f;
            corner[4] = bw;
            corner[5] = bh;
            corner[6] = 0f;
            corner[7] = bh;
            imgToScreen.mapPoints(corner);

            for (int i = 0; i < 4; i++) {
                int j = (i + 1) % 4;
                canvas.drawLine(corner[2 * i], corner[2 * i + 1],
                        corner[2 * j], corner[2 * j + 1], linePaint);
            }

            centerX = (corner[0] + corner[4]) / 2f;
            centerY = (corner[1] + corner[5]) / 2f;
            float mx = (corner[0] + corner[2]) / 2f;
            float my = (corner[1] + corner[3]) / 2f;
            float dx = mx - centerX;
            float dy = my - centerY;
            float len = (float) Math.hypot(dx, dy);
            if (len < 1f) {
                len = 1f;
            }
            rotX = mx + dx / len * 36f * density;
            rotY = my + dy / len * 36f * density;
            canvas.drawLine(mx, my, rotX, rotY, linePaint);

            float hr = 9f * density;
            for (int i = 0; i < 4; i++) {
                drawHandle(canvas, corner[2 * i], corner[2 * i + 1], hr);
            }
            drawHandle(canvas, rotX, rotY, hr);
        }

        private void drawHandle(Canvas c, float x, float y, float r) {
            c.drawCircle(x, y, r, fillPaint);
            c.drawCircle(x, y, r, linePaint);
        }

        private float ang(float x, float y) {
            return (float) Math.toDegrees(Math.atan2(y - centerY, x - centerX));
        }

        private float snap(float a) {
            float r = Math.round(a / 90f) * 90f;
            return Math.abs(a - r) < 4f ? r : a;
        }

        private boolean nearCorner(float x, float y, float r) {
            for (int i = 0; i < 4; i++) {
                if (dist(x, y, corner[2 * i], corner[2 * i + 1]) <= r) {
                    return true;
                }
            }
            return false;
        }

        private boolean inside(float x, float y) {
            if (!imgToScreen.invert(inv)) {
                return false;
            }
            one[0] = x;
            one[1] = y;
            inv.mapPoints(one);
            return one[0] >= 0f && one[0] <= bw && one[1] >= 0f && one[1] <= bh;
        }

        private void startPinch(MotionEvent e) {
            mode = PINCH;
            lastFx = (e.getX(0) + e.getX(1)) / 2f;
            lastFy = (e.getY(0) + e.getY(1)) / 2f;
            lastDist = Math.max(1f,
                    dist(e.getX(0), e.getY(0), e.getX(1), e.getY(1)));
            lastAng = (float) Math.toDegrees(Math.atan2(
                    e.getY(1) - e.getY(0), e.getX(1) - e.getX(0)));
        }

        private void pinch(MotionEvent e) {
            float fx = (e.getX(0) + e.getX(1)) / 2f;
            float fy = (e.getY(0) + e.getY(1)) / 2f;
            float d = Math.max(1f,
                    dist(e.getX(0), e.getY(0), e.getX(1), e.getY(1)));
            float a = (float) Math.toDegrees(Math.atan2(
                    e.getY(1) - e.getY(0), e.getX(1) - e.getX(0)));

            float sp = pageScale();
            cx += (fx - lastFx) / sp;
            cy += (fy - lastFy) / sp;

            one[0] = fx;
            one[1] = fy;
            screenToPage.mapPoints(one);
            float px = one[0];
            float py = one[1];

            float ns = clamp(scale * (d / lastDist));
            float f = ns / scale;

            float da = a - lastAng;
            while (da > 180f) {
                da -= 360f;
            }
            while (da < -180f) {
                da += 360f;
            }
            double rad = Math.toRadians(da);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);

            float vx = (cx - px) * f;
            float vy = (cy - py) * f;
            cx = px + vx * cos - vy * sin;
            cy = py + vx * sin + vy * cos;

            scale = ns;
            angle += da;

            lastFx = fx;
            lastFy = fy;
            lastDist = d;
            lastAng = a;
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int pc9 = e.getPointerCount();
            int am9 = e.getActionMasked();
            if (pc9 >= 3) {
                float fx9 = 0f;
                float fy9 = 0f;
                for (int i9 = 0; i9 < pc9; i9++) {
                    fx9 += e.getX(i9);
                    fy9 += e.getY(i9);
                }
                fx9 /= pc9;
                fy9 /= pc9;
                if (!pagePan || am9 == MotionEvent.ACTION_POINTER_DOWN
                        || am9 == MotionEvent.ACTION_POINTER_UP) {
                    pagePan = true;
                    mode = NONE;
                } else {
                    drawing.panBy(fx9 - panX, fy9 - panY);
                    invalidate();
                }
                panX = fx9;
                panY = fy9;
                return true;
            }
            if (pagePan) {
                if (am9 == MotionEvent.ACTION_UP || am9 == MotionEvent.ACTION_CANCEL) {
                    pagePan = false;
                }
                return true;
            }
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    float x = e.getX();
                    float y = e.getY();
                    float r = 30f * density;
                    if (dist(x, y, rotX, rotY) <= r) {
                        mode = ROTATE;
                        startTouchAng = ang(x, y);
                        startAngle = angle;
                    } else if (nearCorner(x, y, r)) {
                        mode = SCALE;
                        startScale = scale;
                        startDist = Math.max(1f, dist(x, y, centerX, centerY));
                    } else if (inside(x, y)) {
                        mode = MOVE;
                        lastX = x;
                        lastY = y;
                    } else {
                        mode = NONE;
                    }
                    break;
                }
                case MotionEvent.ACTION_POINTER_DOWN:
                    if (e.getPointerCount() == 2) {
                        startPinch(e);
                    }
                    break;
                case MotionEvent.ACTION_MOVE: {
                    float x = e.getX();
                    float y = e.getY();
                    if (mode == PINCH && e.getPointerCount() >= 2) {
                        pinch(e);
                    } else if (mode == MOVE) {
                        float sp = pageScale();
                        cx += (x - lastX) / sp;
                        cy += (y - lastY) / sp;
                        lastX = x;
                        lastY = y;
                        invalidate();
                    } else if (mode == SCALE) {
                        float d = dist(x, y, centerX, centerY);
                        scale = clamp(startScale * d / startDist);
                        invalidate();
                    } else if (mode == ROTATE) {
                        angle = snap(startAngle + ang(x, y) - startTouchAng);
                        invalidate();
                    }
                    break;
                }
                case MotionEvent.ACTION_POINTER_UP:
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    mode = NONE;
                    break;
                default:
                    break;
            }
            return true;
        }

        /** Dessine l'image à sa position finale dans un bitmap de la taille de la page. */
        Bitmap render() {
            int pw = drawing.importPageW();
            int ph = drawing.importPageH();
            Bitmap out = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);

            // Réduction par paliers pour garder une image nette quand on la rétrécit
            Bitmap src = bmp;
            boolean own = false;
            while (scale * bw / src.getWidth() < 0.5f
                    && src.getWidth() > 2 && src.getHeight() > 2) {
                Bitmap next = Bitmap.createScaledBitmap(src,
                        Math.max(1, src.getWidth() / 2),
                        Math.max(1, src.getHeight() / 2), true);
                if (own) {
                    src.recycle();
                }
                src = next;
                own = true;
            }

            float sx = scale * bw / src.getWidth();
            float sy = scale * bh / src.getHeight();
            Matrix m = new Matrix();
            m.postTranslate(-src.getWidth() / 2f, -src.getHeight() / 2f);
            m.postScale(sx, sy);
            m.postRotate(angle);
            m.postTranslate(cx, cy);

            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            new Canvas(out).drawBitmap(src, m, p);
            if (own) {
                src.recycle();
            }
            return out;
        }
    }

    /** Affiche directement une image déjà prête (ex. un texte) avec le cadre de transformation. */
    public void startWithBitmap(Bitmap bmp, String name) {
        if (bmp == null) {
            return;
        }
        pendingName = name;
        show(bmp);
    }
}
