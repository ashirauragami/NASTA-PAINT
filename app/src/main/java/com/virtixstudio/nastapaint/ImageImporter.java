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
    private DrawingLayer replaceTarget;
    private final java.util.List<View> hiddenChrome = new java.util.ArrayList<>();

    private void hideChrome() {
        restoreChrome();
        ViewGroup content = (ViewGroup) activity.findViewById(android.R.id.content);
        View[] keep = {activity.findViewById(R.id.drawingView),
                activity.findViewById(R.id.btnUndo), activity.findViewById(R.id.btnRedo)};
        for (int i = 0; i < content.getChildCount(); i++) {
            View c = content.getChildAt(i);
            if (c == overlay) {
                continue;
            }
            if (i == 0 && c instanceof ViewGroup) {
                hideIn((ViewGroup) c, keep);
            } else {
                hideOne(c);
            }
        }
    }

    private void hideIn(ViewGroup g, View[] keep) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            boolean isKeep = false;
            for (View k : keep) {
                if (k == c) {
                    isKeep = true;
                }
            }
            if (isKeep) {
                continue;
            }
            if (c instanceof ViewGroup && hasKeep(c, keep)) {
                hideIn((ViewGroup) c, keep);
            } else {
                hideOne(c);
            }
        }
    }

    private boolean hasKeep(View c, View[] keep) {
        for (View k : keep) {
            View v = k;
            while (v != null) {
                if (v == c) {
                    return true;
                }
                android.view.ViewParent vp = v.getParent();
                v = vp instanceof View ? (View) vp : null;
            }
        }
        return false;
    }

    private void hideOne(View c) {
        if (c.getVisibility() == View.VISIBLE) {
            hiddenChrome.add(c);
            c.setVisibility(View.INVISIBLE);
        }
    }

    private void restoreChrome() {
        for (View v : hiddenChrome) {
            v.setVisibility(View.VISIBLE);
        }
        hiddenChrome.clear();
    }

    private FrameLayout makeGrip(FrameLayout root, final View panel, final boolean[] collapsed) {
        final FrameLayout gh = new FrameLayout(activity);
        View grip = new View(activity);
        GradientDrawable gg = new GradientDrawable();
        gg.setCornerRadius(dp(3));
        gg.setColor(0xFFBBBBBB);
        grip.setBackground(gg);
        gh.addView(grip, new FrameLayout.LayoutParams(dp(56), dp(5), Gravity.CENTER));
        gh.setBackgroundColor(0xE6000000);
        final float[] y0 = new float[1];
        gh.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                y0[0] = e.getRawY();
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                float dy = e.getRawY() - y0[0];
                collapsed[0] = Math.abs(dy) < dp(14) ? !collapsed[0] : dy > 0;
                panel.setVisibility(collapsed[0] ? View.GONE : View.VISIBLE);
            }
            return true;
        });
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(16), Gravity.BOTTOM);
        glp.bottomMargin = dp(112);
        root.addView(gh, glp);
        return gh;
    }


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

    public void transformLayer() {
        DrawingLayer l = drawing.getSelectedLayer();
        if (l == null || l.bitmap == null || l.bitmap.isRecycled()) { toast("Aucun calque à transformer"); return; }
        try {
            Bitmap src = l.bitmap.copy(Bitmap.Config.ARGB_8888, true);
            show(src);
            pendingName = "Transformé ";
            replaceTarget = l;
        } catch (OutOfMemoryError e) {
            toast("Mémoire insuffisante");
        }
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

    private final java.util.ArrayList<android.widget.SeekBar> sbs = new java.util.ArrayList<>();
    private boolean syncing;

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
            g.setColor(0xFF000000); g.setStroke(dp(2), 0xFF3B82F6);
            b.setTextColor(Color.WHITE);
        }
        b.setBackground(g);
        return b;
    }

    private Bitmap curBmp;
    private static Bitmap stripBlack(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] p = new int[w * h];
        b.getPixels(p, 0, w, 0, 0, w, h);
        for (int i = 0; i < p.length; i++) {
            int c = p[i], m = Math.max((c >> 16) & 255, Math.max((c >> 8) & 255, c & 255));
            if (m < 80) {
                int a = m < 40 ? 0 : (c >>> 24) * (m - 40) / 40;
                p[i] = (a << 24) | (c & 0xFFFFFF);
            }
        }
        Bitmap o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        o.setPixels(p, 0, w, 0, 0, w, h);
        return o;
    }

    private void show(Bitmap bmp) {
        close(); curBmp = bmp;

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
        Button nb = barButton("Sans fond noir", false);
        nb.setOnClickListener(v -> show(stripBlack(curBmp)));
        LinearLayout.LayoutParams l3 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        l3.setMargins(dp(4), 0, dp(4), 0);
        bar.addView(nb, l3);
        bar.addView(ok, l2);

        root.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        activity.addContentView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        overlay = root;
        hideChrome();

        final LinearLayout panel = new LinearLayout(activity); panel.setOrientation(LinearLayout.VERTICAL); panel.setBackgroundColor(0xE6000000); panel.setPadding(dp(10), dp(4), dp(10), dp(4)); sbs.clear(); int spw = drawing.importPageW(); int sph = drawing.importPageH(); sliderRow(panel, 0, "Mouvement X", -spw, spw, 0, "px"); sliderRow(panel, 1, "Mouvement Y", -sph, sph, 0, "px"); sliderRow(panel, 2, "Zoom", 10, 500, 100, "%"); sliderRow(panel, 3, "Angle", -180, 180, 0, "°"); LinearLayout orow = new LinearLayout(activity); optRow(orow, 0, "Répéter", false); optRow(orow, 1, "Lissé", true); optRow(orow, 2, "Cadre", true); panel.addView(orow); FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM); plp.bottomMargin = dp(128); root.addView(panel, plp); final boolean[] collapsed = {false}; final FrameLayout gh = makeGrip(root, panel, collapsed); transformView.onUp = () -> syncSliders();

        final Button[] mb = new Button[4];
        final String[] mn = {"Vue", "Perspective", "Étirer", "Maillage"};
        final String[] mh = {"Glisse pour déplacer · coins : taille · rond du haut : rotation",
                "Perspective : glisse chacun des 4 coins", "Étirer : glisse un milieu de côté", "Maillage : glisse chaque point de la grille"};
        LinearLayout modes = new LinearLayout(activity);
        modes.setOrientation(LinearLayout.HORIZONTAL);
        modes.setGravity(Gravity.CENTER);
        modes.setPadding(dp(8), dp(4), dp(8), dp(4));
        for (int i = 0; i < 4; i++) {
            final int mi = i;
            mb[i] = barButton(mn[i], true);
            mb[i].setTextSize(13f);
            mb[i].setAlpha(i == 0 ? 1f : 0.5f);
            mb[i].setOnClickListener(v -> {
                transformView.setMode(mi); panel.setVisibility(mi == 0 && !collapsed[0] ? View.VISIBLE : View.GONE); gh.setVisibility(mi == 0 ? View.VISIBLE : View.GONE);
                for (int k = 0; k < 4; k++) {
                    mb[k].setAlpha(k == mi ? 1f : 0.5f);
                }
                hint.setText(mh[mi]);
                hint.setVisibility(View.VISIBLE);
                hint.postDelayed(() -> hint.setVisibility(View.GONE), 3500L);
            });
            LinearLayout.LayoutParams lm = new LinearLayout.LayoutParams(0, dp(40), 1f);
            lm.setMargins(dp(4), 0, dp(4), 0);
            modes.addView(mb[i], lm);
        }
        Button rs = barButton("↺", true);
        rs.setTextSize(13f);
        rs.setOnClickListener(v -> {
            transformView.resetAll(); collapsed[0] = false; panel.setVisibility(View.VISIBLE); gh.setVisibility(View.VISIBLE); syncSliders();
            for (int k = 0; k < 4; k++) {
                mb[k].setAlpha(k == 0 ? 1f : 0.5f);
            }
        });
        LinearLayout.LayoutParams lr = new LinearLayout.LayoutParams(dp(56), dp(40));
        lr.setMargins(dp(4), 0, dp(4), 0);
        modes.addView(rs, lr);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        mlp.bottomMargin = dp(66);
        root.addView(modes, mlp);
    }

    private void sliderRow(LinearLayout p, final int w, final String label, final int min, int max, int init, final String u) { final TextView t = new TextView(activity); t.setTextColor(Color.WHITE); t.setTextSize(12f); t.setText(label + "  " + init + u); p.addView(t); LinearLayout r = new LinearLayout(activity); r.setGravity(Gravity.CENTER_VERTICAL); final android.widget.SeekBar sb = new android.widget.SeekBar(activity); sb.setMax(max - min); sbs.add(sb); sb.setProgress(init - min); Button m = barButton("-", true); Button pl = barButton("+", true); m.setOnClickListener(v -> sb.setProgress(sb.getProgress() - 1)); pl.setOnClickListener(v -> sb.setProgress(sb.getProgress() + 1)); sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() { public void onProgressChanged(android.widget.SeekBar s, int pr, boolean user) { t.setText(label + "  " + (pr + min) + u); if (!syncing) { applySlider(w, pr + min); } } public void onStartTrackingTouch(android.widget.SeekBar s) { } public void onStopTrackingTouch(android.widget.SeekBar s) { } }); r.addView(m, new LinearLayout.LayoutParams(dp(36), dp(32))); r.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)); r.addView(pl, new LinearLayout.LayoutParams(dp(36), dp(32))); p.addView(r); }
    private void applySlider(int w, int v) { if (transformView == null) { return; } float[] s = transformView.getState(); if (w == 0) { s[0] = s[4] + v; } else if (w == 1) { s[1] = s[5] + v; } else if (w == 2) { s[2] = s[6] * v / 100f; } else { s[3] = s[7] + v; } transformView.setState(s[0], s[1], s[2], s[3]); }

    private void optRow(LinearLayout p, final int k, String label, boolean on) { android.widget.CheckBox c = new android.widget.CheckBox(activity); c.setText(label); c.setTextColor(Color.WHITE); c.setTextSize(12f); c.setChecked(on); c.setOnCheckedChangeListener((b, ch) -> { if (transformView != null) { transformView.setOpt(k, ch); } }); p.addView(c, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)); }
    private void syncSliders() { if (transformView == null || sbs.size() < 4) { return; } float[] s = transformView.getState(); int pw = drawing.importPageW(); int ph = drawing.importPageH(); int[] v = {Math.round(s[0] - s[4]) + pw, Math.round(s[1] - s[5]) + ph, Math.round(s[2] / s[6] * 100f) - 10, Math.round(s[3] - s[7]) + 180}; syncing = true; for (int i = 0; i < 4; i++) { sbs.get(i).setProgress(Math.max(0, Math.min(sbs.get(i).getMax(), v[i]))); } syncing = false; }

    private void confirm() {
        if (transformView == null) {
            return;
        }
        Bitmap result = null;
        boolean added = false;
        boolean imported = pendingName == null && replaceTarget == null;
        try {
            result = transformView.render();
            if (replaceTarget != null && drawing.replaceLayerContent(replaceTarget, result)) { added = true; } else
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
        if (added && imported) new ImageEffects(activity, drawing, drawing.getSelectedLayer()).ask();
    }

    private void close() {
        replaceTarget = null;
        restoreChrome();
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
        int xmode = 0; float sw = 1f, sh = 1f; float[] pq = null; int dragQ = -1, dragE = -1; float[] mp = null; int dragM = -1; boolean repeat = false, smooth = true, showFrame = true; Runnable onUp;
        boolean pageG, init0; float pgX, pgY, pgD, icx, icy, isc, ian;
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
        private float pgA;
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
            linePaint.setColor(0xFF3B82F6);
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
            m.postScale(scale * sw, scale * sh);
            m.postRotate(angle);
            m.postTranslate(cx, cy);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!init0) { init0 = true; icx = cx; icy = cy; isc = scale; ian = angle; }
            updateMatrices();
            imageToPage(tmp);

            if (pq != null) { drawPerspective(canvas); return; }
            if (mp != null) { drawMeshMode(canvas); return; }
            // Partie hors page : affichée en transparence
            canvas.save();
            canvas.concat(pageToScreen);
            canvas.concat(tmp);
            bmpPaint.setAlpha(70); bmpPaint.setFilterBitmap(smooth);
            if (repeat) { drawRepeat(canvas, bmp, new Matrix(), bmpPaint, 6, scale); } else { canvas.drawBitmap(bmp, 0f, 0f, bmpPaint); }
            canvas.restore();

            // Partie dans la page : pleine opacité
            canvas.save();
            canvas.concat(pageToScreen);
            canvas.clipRect(0f, 0f, drawing.importPageW(), drawing.importPageH());
            canvas.concat(tmp);
            bmpPaint.setAlpha(255);
            if (repeat) { drawRepeat(canvas, bmp, new Matrix(), bmpPaint, 6, scale); } else { canvas.drawBitmap(bmp, 0f, 0f, bmpPaint); }
            canvas.restore();

            int la = linePaint.getAlpha(); int fa = fillPaint.getAlpha(); if (!showFrame) { linePaint.setAlpha(0); fillPaint.setAlpha(0); }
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
            if (xmode == 2) { for (int i = 0; i < 4; i++) { int j = (i + 1) % 4; drawHandle(canvas, (corner[2 * i] + corner[2 * j]) / 2f, (corner[2 * i + 1] + corner[2 * j + 1]) / 2f, hr); } }
            drawHandle(canvas, rotX, rotY, hr); linePaint.setAlpha(la); fillPaint.setAlpha(fa);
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
            if (e.getActionMasked() == MotionEvent.ACTION_UP && onUp != null) { post(onUp); }
            if (touchPage(e)) { return true; }
            if (pq != null) { return touchPerspective(e); }
            if (mp != null) { return touchMesh(e); }
            if (xmode == 2 && touchStretch(e)) { return true; }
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
        void setMode(int m) {
            if (m == xmode) {
                return;
            }
            if (m == 1) {
                imageToPage(tmp);
                pq = new float[]{0f, 0f, bw, 0f, bw, bh, 0f, bh};
                tmp.mapPoints(pq);
            } else {
                pq = null;
            }
            dragQ = -1;
            dragE = -1;
            mp = (m == 3) ? initMesh() : null;
            xmode = m;
            invalidate();
        }

        private float[] initMesh() { imageToPage(tmp); float[] v = new float[32]; int k = 0; for (int iy = 0; iy < 4; iy++) { for (int ix = 0; ix < 4; ix++) { v[k++] = bw * ix / 3f; v[k++] = bh * iy / 3f; } } tmp.mapPoints(v); return v; }
        private float[] fineMesh(float[] cp, int n) {
            float[] v = new float[(n + 1) * (n + 1) * 2];
            float[] wu = new float[4];
            float[] wv = new float[4];
            int k = 0;
            for (int iy = 0; iy <= n; iy++) {
                lagr(iy / (float) n, wv);
                for (int ix = 0; ix <= n; ix++) {
                    lagr(ix / (float) n, wu);
                    float x = 0f, y = 0f;
                    for (int j = 0; j < 4; j++) {
                        for (int i = 0; i < 4; i++) {
                            float w = wu[i] * wv[j];
                            x += w * cp[2 * (j * 4 + i)];
                            y += w * cp[2 * (j * 4 + i) + 1];
                        }
                    }
                    v[k++] = x;
                    v[k++] = y;
                }
            }
            return v;
        }

        private static void lagr(float t, float[] w) {
            float[] nd = {0f, 1f / 3f, 2f / 3f, 1f};
            for (int i = 0; i < 4; i++) {
                float r = 1f;
                for (int j = 0; j < 4; j++) {
                    if (j != i) {
                        r *= (t - nd[j]) / (nd[i] - nd[j]);
                    }
                }
                w[i] = r;
            }
        }

        private void drawCurves(Canvas c) {
            int n = 24;
            float[] fm = fineMesh(mp, n);
            pageToScreen.mapPoints(fm);
            for (int r = 0; r <= 3; r++) {
                for (int i = 0; i < n; i++) {
                    int a = (r * 8 * (n + 1) + i) * 2;
                    c.drawLine(fm[a], fm[a + 1], fm[a + 2], fm[a + 3], linePaint);
                }
            }
            for (int q = 0; q <= 3; q++) {
                for (int i = 0; i < n; i++) {
                    int a = (i * (n + 1) + q * 8) * 2;
                    int b = ((i + 1) * (n + 1) + q * 8) * 2;
                    c.drawLine(fm[a], fm[a + 1], fm[b], fm[b + 1], linePaint);
                }
            }
        }
        private void drawMeshMode(Canvas c) { c.save(); c.concat(pageToScreen); c.clipRect(0f, 0f, drawing.importPageW(), drawing.importPageH()); bmpPaint.setAlpha(255); c.drawBitmapMesh(bmp, 24, 24, fineMesh(mp, 24), 0, null, 0, bmpPaint); c.restore(); float[] s = mp.clone(); pageToScreen.mapPoints(s); for (int iy = 0; iy < 4; iy++) { for (int ix = 0; ix < 3; ix++) { int a = iy * 4 + ix;  } } for (int ix = 0; ix < 4; ix++) { for (int iy = 0; iy < 3; iy++) { int a = iy * 4 + ix;  } } drawCurves(c); float hr = 9f * density; for (int i = 0; i < 16; i++) { drawHandle(c, s[2*i], s[2*i+1], hr); } }
        private boolean touchMesh(MotionEvent e) { float x = e.getX(); float y = e.getY(); int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { updateMatrices(); float[] s = mp.clone(); pageToScreen.mapPoints(s); float best = 28f * density; dragM = -1; for (int i = 0; i < 16; i++) { float d = dist(x, y, s[2*i], s[2*i+1]); if (d <= best) { best = d; dragM = i; } } return true; } if (a == MotionEvent.ACTION_MOVE && dragM >= 0) { one[0] = x; one[1] = y; screenToPage.mapPoints(one); mp[2*dragM] = one[0]; mp[2*dragM+1] = one[1]; invalidate(); return true; } if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { dragM = -1; } return true; }

        private Matrix quadMatrix() {
            Matrix pm = new Matrix();
            pm.setPolyToPoly(new float[]{0f, 0f, bw, 0f, bw, bh, 0f, bh}, 0, pq, 0, 4);
            return pm;
        }

        private void drawMesh(Canvas c, Matrix pm, int alpha) {
            final int n = 16;
            float[] v = new float[(n + 1) * (n + 1) * 2];
            int k = 0;
            for (int iy = 0; iy <= n; iy++) {
                for (int ix = 0; ix <= n; ix++) {
                    v[k++] = bw * ix / n;
                    v[k++] = bh * iy / n;
                }
            }
            pm.mapPoints(v);
            bmpPaint.setAlpha(alpha);
            c.drawBitmapMesh(bmp, n, n, v, 0, null, 0, bmpPaint);
        }

        private void drawPerspective(Canvas c) {
            Matrix pm = quadMatrix();
            c.save();
            c.concat(pageToScreen);
            drawMesh(c, pm, 70);
            c.restore();
            c.save();
            c.concat(pageToScreen);
            c.clipRect(0f, 0f, drawing.importPageW(), drawing.importPageH());
            drawMesh(c, pm, 255);
            c.restore();
            float[] s = pq.clone();
            pageToScreen.mapPoints(s);
            for (int i = 0; i < 4; i++) {
                int j = (i + 1) % 4;
                c.drawLine(s[2 * i], s[2 * i + 1], s[2 * j], s[2 * j + 1], linePaint);
            }
            float hr = 9f * density;
            for (int i = 0; i < 4; i++) {
                drawHandle(c, s[2 * i], s[2 * i + 1], hr);
            }
        }

        private boolean touchPerspective(MotionEvent e) {
            float x = e.getX();
            float y = e.getY();
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                updateMatrices();
                float[] s = pq.clone();
                pageToScreen.mapPoints(s);
                float best = 28f * density;
                dragQ = -1;
                for (int i = 0; i < 4; i++) {
                    float d = dist(x, y, s[2 * i], s[2 * i + 1]);
                    if (d <= best) {
                        best = d;
                        dragQ = i;
                    }
                }
                return true;
            }
            if (a == MotionEvent.ACTION_MOVE && dragQ >= 0) {
                one[0] = x;
                one[1] = y;
                screenToPage.mapPoints(one);
                pq[2 * dragQ] = one[0];
                pq[2 * dragQ + 1] = one[1];
                invalidate();
                return true;
            }
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                dragQ = -1;
            }
            return true;
        }

        private boolean touchStretch(MotionEvent e) {
            float x = e.getX();
            float y = e.getY();
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                dragE = -1;
                float best = 26f * density;
                for (int i = 0; i < 4; i++) {
                    int j = (i + 1) % 4;
                    float d = dist(x, y, (corner[2 * i] + corner[2 * j]) / 2f,
                            (corner[2 * i + 1] + corner[2 * j + 1]) / 2f);
                    if (d <= best) {
                        best = d;
                        dragE = i;
                    }
                }
                return dragE >= 0;
            }
            if (dragE < 0) {
                return false;
            }
            if (a == MotionEvent.ACTION_MOVE) {
                if (!imgToScreen.invert(inv)) {
                    return true;
                }
                one[0] = x;
                one[1] = y;
                inv.mapPoints(one);
                float r;
                if (dragE == 0) {
                    r = (bh / 2f - one[1]) / (bh / 2f);
                } else if (dragE == 1) {
                    r = (one[0] - bw / 2f) / (bw / 2f);
                } else if (dragE == 2) {
                    r = (one[1] - bh / 2f) / (bh / 2f);
                } else {
                    r = (bw / 2f - one[0]) / (bw / 2f);
                }
                if (dragE == 1 || dragE == 3) {
                    sw = Math.max(0.1f, Math.min(10f, sw * r));
                } else {
                    sh = Math.max(0.1f, Math.min(10f, sh * r));
                }
                invalidate();
                return true;
            }
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                dragE = -1;
            }
            return true;
        }

        private boolean touchPage(MotionEvent e) {
            int a = e.getActionMasked();
            int pc = e.getPointerCount();
            if (pageG) {
                if (pc != 2 || a == MotionEvent.ACTION_POINTER_UP
                        || a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    pageG = false;
                    return pc == 2 && a == MotionEvent.ACTION_POINTER_UP;
                }
                if (a == MotionEvent.ACTION_MOVE) {
                    float fx = (e.getX(0) + e.getX(1)) / 2f;
                    float fy = (e.getY(0) + e.getY(1)) / 2f;
                    float d = Math.max(1f, dist(e.getX(0), e.getY(0), e.getX(1), e.getY(1)));
                    updateMatrices();
                    drawing.panBy(fx - pgX, fy - pgY);
                    drawing.zoomPage(d / pgD, fx - (locA[0] - locB[0]), fy - (locA[1] - locB[1]));
                    float na = (float) Math.toDegrees(Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0)));
                    float da = na - pgA;
                    if (da > 180f) { da -= 360f; }
                    if (da < -180f) { da += 360f; }
                    drawing.rotatePage(da, fx - (locA[0] - locB[0]), fy - (locA[1] - locB[1]));
                    pgA = na;
                    pgX = fx;
                    pgY = fy;
                    pgD = d;
                    invalidate();
                }
                return true;
            }
            if (a == MotionEvent.ACTION_POINTER_DOWN && pc == 2) {
                boolean out = pq != null
                        || (!inside(e.getX(0), e.getY(0)) && !inside(e.getX(1), e.getY(1)));
                if (out) {
                    pageG = true;
                    mode = NONE;
                    dragQ = -1;
                    dragE = -1;
                    pgX = (e.getX(0) + e.getX(1)) / 2f;
                    pgY = (e.getY(0) + e.getY(1)) / 2f;
                    pgA = (float) Math.toDegrees(Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0)));
                    pgD = Math.max(1f, dist(e.getX(0), e.getY(0), e.getX(1), e.getY(1)));
                    return true;
                }
            }
            return false;
        }

        float[] getState() { return new float[]{cx, cy, scale, angle, icx, icy, isc, ian}; }
        void setState(float x, float y, float s, float a) { cx = x; cy = y; scale = s; angle = a; invalidate(); }

        void setOpt(int k, boolean v) { if (k == 0) { repeat = v; } else if (k == 1) { smooth = v; } else { showFrame = v; } invalidate(); }
        private void drawRepeat(Canvas c, Bitmap b, Matrix m, Paint p, int cap, float unit) { float[] v = {0f, 0f, b.getWidth(), 0f, 0f, b.getHeight()}; m.mapPoints(v); float ax = v[2] - v[0], ay = v[3] - v[1], bx = v[4] - v[0], by = v[5] - v[1]; float la = (float) Math.hypot(ax, ay) * unit, lb = (float) Math.hypot(bx, by) * unit; if (la < 2f || lb < 2f) { c.drawBitmap(b, m, p); return; } int n = (int) Math.min(cap, Math.ceil(Math.max(drawing.importPageW(), drawing.importPageH()) / Math.min(la, lb)) + 1); for (int i = -n; i <= n; i++) { for (int j = -n; j <= n; j++) { Matrix t = new Matrix(m); t.postTranslate(i * ax + j * bx, i * ay + j * by); c.drawBitmap(b, t, p); } } }

        void resetAll() {
            cx = icx;
            cy = icy;
            scale = isc;
            angle = ian;
            sw = 1f;
            sh = 1f;
            pq = null;
            xmode = 0; mp = null; dragM = -1;
            dragQ = -1;
            dragE = -1;
            invalidate();
        }

        Bitmap render() {
            int pw = drawing.importPageW();
            int ph = drawing.importPageH();
            Bitmap out = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
            if (mp != null) { bmpPaint.setAlpha(255); new Canvas(out).drawBitmapMesh(bmp, 24, 24, fineMesh(mp, 24), 0, null, 0, bmpPaint); return out; }
            if (pq != null) { new Canvas(out).drawBitmap(bmp, quadMatrix(), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG)); return out; }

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

            float sx = scale * sw * bw / src.getWidth();
            float sy = scale * sh * bh / src.getHeight();
            Matrix m = new Matrix();
            m.postTranslate(-src.getWidth() / 2f, -src.getHeight() / 2f);
            m.postScale(sx, sy);
            m.postRotate(angle);
            m.postTranslate(cx, cy);

            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setFilterBitmap(smooth);
            if (repeat) { drawRepeat(new Canvas(out), src, m, p, 20, 1f); } else { new Canvas(out).drawBitmap(src, m, p); }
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
