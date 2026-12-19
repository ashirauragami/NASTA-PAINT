package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;

public class PreviewActivity extends Activity {

    public static final String EXTRA_KEY = "key";
    public static final String EXTRA_MENU = "menu";

    private ProjectStore store;
    private String key;
    private Project project;
    private int page = 0;
    private ZoomView zoom;
    private TextView titleText;
    private TextView pageText;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        key = getIntent().getStringExtra(EXTRA_KEY);
        store = new ProjectStore(this);
        project = find();
        if (project == null) {
            finish();
            return;
        }
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (project == null) {
            return;
        }
        Project p = find();
        if (p != null) {
            project = p;
        }
        if (page >= project.pageCount) {
            page = 0;
        }
        refreshHeader();
        loadPage();
    }

    private Project find() {
        if (key == null) {
            return null;
        }
        for (Project p : store.list()) {
            if (key.equals(p.key())) {
                return p;
            }
        }
        return null;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF000000);
        root.setFitsSystemWindows(true);

        titleText = new TextView(this);
        titleText.setTextColor(Color.WHITE);
        titleText.setTextSize(16);
        titleText.setTypeface(Typeface.DEFAULT_BOLD);
        titleText.setSingleLine(true);
        titleText.setGravity(Gravity.CENTER_VERTICAL);
        titleText.setPadding(dp(16), 0, dp(16), 0);
        root.addView(titleText, new LinearLayout.LayoutParams(-1, dp(48)));

        zoom = new ZoomView(this);
        root.addView(zoom, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setBackgroundColor(0xFF000000);
        bar.setPadding(dp(8), dp(4), dp(8), dp(4));

        if (project.pageCount > 1) {
            bar.addView(textButton("\u2039", v -> gotoPage(-1)));
            pageText = new TextView(this);
            pageText.setTextColor(0xFFFFFFFF);
            pageText.setTextSize(13);
            pageText.setGravity(Gravity.CENTER);
            bar.addView(pageText, new LinearLayout.LayoutParams(dp(56), dp(40)));
            bar.addView(textButton("\u203A", v -> gotoPage(1)));
        }

        bar.addView(iconButton(R.drawable.ic_art_edit, true, v -> {
            Intent i = new Intent(PreviewActivity.this, WorkspaceActivity.class);
            i.putExtra(WorkspaceActivity.EXTRA_KEY, project.key());
            startActivity(i);
        }));
        bar.addView(iconButton(R.drawable.ic_art_play, false, v -> startTimelapse()));
        bar.addView(iconButton(R.drawable.ic_art_menu, false, v -> {
            Intent r = new Intent();
            r.putExtra(EXTRA_MENU, project.key());
            setResult(RESULT_OK, r);
            finish();
        }));

        root.addView(bar, new LinearLayout.LayoutParams(-1, dp(52)));
        setContentView(root);
    }

    private ImageButton iconButton(int res, boolean accent, View.OnClickListener l) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(12));
        g.setColor(0xFF000000); if (accent) g.setStroke(dp(2), 0xFFFF0000);
        b.setBackground(g);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(56), dp(40));
        lp.setMargins(dp(6), 0, dp(6), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private TextView textButton(String s, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(26);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        return t;
    }

    private void refreshHeader() {
        titleText.setText(project.title);
        if (pageText != null) {
            pageText.setText((page + 1) + " / " + project.pageCount);
        }
    }

    private void gotoPage(int d) {
        int n = project.pageCount;
        page = (page + d + n) % n;
        refreshHeader();
        loadPage();
    }

    private void startTimelapse() {
        if (project.pageCount <= 1) {
            openTimelapse(0);
            return;
        }
        String[] items = new String[project.pageCount];
        for (int i = 0; i < items.length; i++) {
            items[i] = "Page " + (i + 1);
        }
        new AlertDialog.Builder(this)
                .setTitle("Time-lapse : quelle page ?")
                .setItems(items, (d, which) -> openTimelapse(which))
                .show();
    }

    private void openTimelapse(int p) {
        Intent i = new Intent(this, TimelapseActivity.class);
        i.putExtra(TimelapseActivity.EXTRA_KEY, project.key());
        i.putExtra(TimelapseActivity.EXTRA_PAGE, p);
        startActivity(i);
    }

    private void loadPage() {
        final File f = store.pageFile(project, page);
        new Thread(() -> {
            final Bitmap bmp = decode(f);
            runOnUiThread(() -> {
                if (!isFinishing() && zoom != null) {
                    zoom.setBitmap(bmp);
                }
            });
        }).start();
    }

    private static Bitmap decode(File f) {
        if (f == null || !f.exists()) {
            return null;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int max = Math.max(o.outWidth, o.outHeight);
        int s = 1;
        while (max / s > 4096) {
            s *= 2;
        }
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
    }

    // ---------------------------------------------------------
    // Vue zoomable : pincer, glisser, double tap = taille réelle
    // ---------------------------------------------------------
    static class ZoomView extends View {
        private Bitmap bmp;
        private final Matrix m = new Matrix();
        private final float[] v = new float[9];
        private final Paint paint = new Paint();
        private final Paint bg = new Paint();
        private final RectF r = new RectF();
        private final ScaleGestureDetector sd;
        private final GestureDetector gd;
        private float fit = 1f;
        private float lx;
        private float ly;
        private float la;

        ZoomView(Context c) {
            super(c);
            bg.setColor(Color.WHITE);
            sd = new ScaleGestureDetector(c,
                    new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        @Override
                        public boolean onScale(ScaleGestureDetector d) {
                            if (bmp == null) {
                                return true;
                            }
                            float cur = scale();
                            float t = cur * d.getScaleFactor();
                            t = Math.max(fit * 0.9f, Math.min(64f, t));
                            float s = t / cur;
                            m.postScale(s, s, d.getFocusX(), d.getFocusY());
                            limit();
                            invalidate();
                            return true;
                        }
                    });
            sd.setQuickScaleEnabled(false);
            gd = new GestureDetector(c,
                    new GestureDetector.SimpleOnGestureListener() {
                        @Override
                        public boolean onDown(MotionEvent e) {
                            return true;
                        }

                        @Override
                        public boolean onDoubleTap(MotionEvent e) {
                            if (bmp == null) {
                                return true;
                            }
                            if (scale() > fit * 1.05f) {
                                fitNow();
                            } else {
                                float target = fit < 1f ? 1f : fit * 2f;
                                float s = target / scale();
                                m.postScale(s, s, e.getX(), e.getY());
                                limit();
                            }
                            invalidate();
                            return true;
                        }
                    });
        }

        void setBitmap(Bitmap b) {
            bmp = b;
            fitNow();
            invalidate();
        }

        private float scale() {
            m.getValues(v);
            return (float) Math.hypot(v[Matrix.MSCALE_X], v[Matrix.MSKEW_Y]);
        }

        private void fitNow() {
            if (bmp == null || getWidth() == 0 || getHeight() == 0) {
                return;
            }
            float w = getWidth();
            float h = getHeight();
            float s = Math.min(w / bmp.getWidth(), h / bmp.getHeight());
            m.reset();
            m.postScale(s, s);
            m.postTranslate((w - bmp.getWidth() * s) / 2f,
                    (h - bmp.getHeight() * s) / 2f);
            fit = s;
        }

        private void limit() {
            if (bmp == null) {
                return;
            }
            r.set(0, 0, bmp.getWidth(), bmp.getHeight());
            m.mapRect(r);
            float w = getWidth();
            float h = getHeight();
            float dx = 0f;
            float dy = 0f;
            if (r.width() <= w) {
                dx = (w - r.width()) / 2f - r.left;
            } else if (r.left > 0) {
                dx = -r.left;
            } else if (r.right < w) {
                dx = w - r.right;
            }
            if (r.height() <= h) {
                dy = (h - r.height()) / 2f - r.top;
            } else if (r.top > 0) {
                dy = -r.top;
            } else if (r.bottom < h) {
                dy = h - r.bottom;
            }
            m.postTranslate(dx, dy);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            fitNow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawColor(0xFF000000);
            if (bmp == null) {
                return;
            }
            r.set(0, 0, bmp.getWidth(), bmp.getHeight());
            m.mapRect(r);
            canvas.save();
            canvas.concat(m);
            canvas.drawRect(0, 0, bmp.getWidth(), bmp.getHeight(), bg);
            canvas.restore();
            paint.setFilterBitmap(scale() < 3f);
            canvas.drawBitmap(bmp, m, paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            sd.onTouchEvent(e);
            gd.onTouchEvent(e);
            int a = e.getActionMasked();
            int skip = (a == MotionEvent.ACTION_POINTER_UP) ? e.getActionIndex() : -1;
            float cx = 0f;
            float cy = 0f;
            int c = 0;
            for (int i = 0; i < e.getPointerCount(); i++) {
                if (i == skip) {
                    continue;
                }
                cx += e.getX(i);
                cy += e.getY(i);
                c++;
            }
            if (c == 0) {
                return true;
            }
            cx /= c;
            cy /= c;
            if (e.getPointerCount() == 2) {
                float na = (float) Math.toDegrees(Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0)));
                if (a == MotionEvent.ACTION_MOVE) {
                    if (bmp != null) {
                        float da = na - la;
                        if (da > 180f) da -= 360f;
                        if (da < -180f) da += 360f;
                        m.postRotate(da, cx, cy);
                    }
                }
                la = na;
            }
            if (a == MotionEvent.ACTION_DOWN
                    || a == MotionEvent.ACTION_POINTER_DOWN
                    || a == MotionEvent.ACTION_POINTER_UP) {
                lx = cx;
                ly = cy;
            } else if (a == MotionEvent.ACTION_MOVE && bmp != null) {
                m.postTranslate(cx - lx, cy - ly);
                lx = cx;
                ly = cy;
                limit();
                invalidate();
            }
            return true;
        }
    }
}
