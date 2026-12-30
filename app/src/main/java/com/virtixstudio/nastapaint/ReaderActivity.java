package com.virtixstudio.nastapaint;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lecteur plein écran : tourne les pages d'un projet avec une animation fluide (style Sidebook). */
public class ReaderActivity extends Activity {
    static final String EXTRA_KEY = "reader_project_key";

    private ProjectStore store;
    private Project project;
    private FlipView flip;
    private TextView counter, dirBtn;
    private boolean rtl;

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new ProjectStore(this);
        project = store.load(getIntent().getStringExtra(EXTRA_KEY));
        if (project == null) { finish(); return; }
        final SharedPreferences sp = getSharedPreferences("nasta_tools", MODE_PRIVATE);
        rtl = sp.getBoolean("reader_rtl", false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        goMaxRefresh();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        flip = new FlipView(this);
        root.addView(flip, new FrameLayout.LayoutParams(-1, -1));

        counter = new TextView(this);
        counter.setTextColor(0xFFFFFFFF);
        counter.setTextSize(14);
        counter.setBackgroundColor(0x99000000);
        counter.setPadding(dp(12), dp(6), dp(12), dp(6));
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2);
        cl.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        cl.bottomMargin = dp(16);
        root.addView(counter, cl);

        dirBtn = new TextView(this);
        dirBtn.setTextColor(0xFFFFFFFF);
        dirBtn.setTextSize(13);
        dirBtn.setBackgroundColor(0x99000000);
        dirBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(-2, -2);
        dl.gravity = Gravity.TOP | Gravity.END;
        dl.topMargin = dp(16);
        dl.rightMargin = dp(12);
        root.addView(dirBtn, dl);
        dirBtn.setOnClickListener(v -> {
            rtl = !rtl;
            sp.edit().putBoolean("reader_rtl", rtl).apply();
            updateLabels();
            flip.invalidate();
        });

        setContentView(root);
        updateLabels();
    }

    private void updateLabels() {
        if (flip == null) return;
        counter.setText((flip.index + 1) + " / " + flip.count);
        dirBtn.setText(rtl ? "Manga  ←" : "Livre  →");
    }

    /** Demande à l'écran son taux de rafraîchissement le plus élevé (à résolution égale). */
    private void goMaxRefresh() {
        try {
            android.view.Display d = getWindowManager().getDefaultDisplay();
            android.view.Display.Mode cur = d.getMode();
            android.view.Display.Mode best = cur;
            for (android.view.Display.Mode m : d.getSupportedModes()) {
                if (m.getPhysicalWidth() == cur.getPhysicalWidth()
                        && m.getPhysicalHeight() == cur.getPhysicalHeight()
                        && m.getRefreshRate() > best.getRefreshRate()) {
                    best = m;
                }
            }
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.preferredDisplayModeId = best.getModeId();
            getWindow().setAttributes(lp);
        } catch (Exception e) {
            // on garde le taux par défaut
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    @Override
    protected void onDestroy() {
        if (flip != null) flip.pool.shutdownNow();
        super.onDestroy();
    }

    private class FlipView extends View {
        final int count = Math.max(1, project.pageCount);
        int index = Math.max(0, Math.min(project.currentPage, count - 1));
        final Bitmap[] cache = new Bitmap[count];
        final boolean[] loading = new boolean[count];
        final ExecutorService pool = Executors.newSingleThreadExecutor();
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final Paint shade = new Paint();
        private final Matrix mat = new Matrix();
        private final Rect dst = new Rect();
        private final float[] src = new float[8];
        private final float[] pts = new float[8];
        private boolean flipping, dragging, animCommit;
        private int dir;
        private float progress, downX;
        private int slop;
        private ValueAnimator anim;
        private VelocityTracker vt;

        FlipView(Context c) {
            super(c);
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            ensure(index);
            ensure(index + 1);
            ensure(index - 1);
        }

        void ensure(final int i) {
            if (i < 0 || i >= count || cache[i] != null || loading[i]) return;
            loading[i] = true;
            pool.execute(() -> {
                Bitmap out = null;
                try {
                    Bitmap s0 = store.readPage(project, i);
                    if (s0 != null) {
                        int big = Math.max(s0.getWidth(), s0.getHeight());
                        if (big > 2200) {
                            float k = 2200f / big;
                            out = Bitmap.createScaledBitmap(s0, Math.max(1, Math.round(s0.getWidth() * k)),
                                    Math.max(1, Math.round(s0.getHeight() * k)), true);
                            if (out != s0) s0.recycle();
                        } else {
                            out = s0;
                        }
                    }
                } catch (Exception e) {
                    out = null;
                }
                final Bitmap res = out;
                post(() -> {
                    cache[i] = res;
                    loading[i] = false;
                    invalidate();
                });
            });
        }

        private Bitmap bmp(int i) {
            return (i < 0 || i >= count) ? null : cache[i];
        }

        private boolean canFlip(int d) {
            int t = index + d;
            return t >= 0 && t < count;
        }

        private void fit(Bitmap b) {
            int w = getWidth(), h = getHeight();
            if (b == null) { dst.set(0, 0, w, h); return; }
            float s = Math.min((float) w / b.getWidth(), (float) h / b.getHeight());
            int pw = Math.round(b.getWidth() * s), ph = Math.round(b.getHeight() * s);
            int l = (w - pw) / 2, t = (h - ph) / 2;
            dst.set(l, t, l + pw, t + ph);
        }

        private void drawPage(Canvas c, Bitmap b) {
            fit(b);
            if (b == null) {
                paint.setColor(0xFF2A2A2A);
                c.drawRect(dst, paint);
                return;
            }
            paint.setColor(0xFFFFFFFF);
            c.drawRect(dst, paint);
            c.drawBitmap(b, null, dst, paint);
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (!flipping) {
                drawPage(c, bmp(index));
                return;
            }
            int topIdx = dir > 0 ? index : index - 1;
            int underIdx = dir > 0 ? index + 1 : index;
            float angle = (dir > 0 ? progress : 1f - progress) * 90f;
            drawPage(c, bmp(underIdx));
            shade.setColor(Color.BLACK);
            shade.setAlpha(Math.round((1f - angle / 90f) * 120));
            c.drawRect(dst, shade);
            if (angle >= 89f) return;
            double th = Math.toRadians(angle);
            float x2 = (float) (w * Math.cos(th));
            float s = (float) (h * 0.08 * Math.sin(th));
            src[0] = 0; src[1] = 0; src[2] = w; src[3] = 0;
            src[4] = w; src[5] = h; src[6] = 0; src[7] = h;
            if (!rtl) {
                pts[0] = 0; pts[1] = 0; pts[2] = x2; pts[3] = s;
                pts[4] = x2; pts[5] = h - s; pts[6] = 0; pts[7] = h;
            } else {
                float xl = w - x2;
                pts[0] = xl; pts[1] = s; pts[2] = w; pts[3] = 0;
                pts[4] = w; pts[5] = h; pts[6] = xl; pts[7] = h - s;
            }
            mat.setPolyToPoly(src, 0, pts, 0, 4);
            c.save();
            c.concat(mat);
            drawPage(c, bmp(topIdx));
            shade.setColor(Color.BLACK);
            shade.setAlpha(Math.round(angle / 90f * 150));
            c.drawRect(dst, shade);
            c.restore();
        }

        private void beginFlip(int d) {
            flipping = true;
            dir = d;
            progress = 0f;
            ensure(index + d);
            ensure(index + 2 * d);
        }

        private void settle(boolean commit) {
            flipping = false;
            if (commit) {
                index += dir;
                for (int i = 0; i < count; i++) {
                    if (Math.abs(i - index) > 2) cache[i] = null;
                }
                ensure(index + 1);
                ensure(index - 1);
                ensure(index + 2);
                updateLabels();
            }
            invalidate();
        }

        private void endFlip(final boolean commit) {
            float from = progress, to = commit ? 1f : 0f;
            animCommit = commit;
            anim = ValueAnimator.ofFloat(from, to);
            anim.setDuration(Math.max(80L, Math.round(Math.abs(to - from) * 320)));
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(va -> {
                progress = (Float) va.getAnimatedValue();
                invalidate();
            });
            anim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator an) {
                    settle(commit);
                }
            });
            anim.start();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    if (anim != null && anim.isRunning()) {
                        anim.removeAllListeners();
                        anim.cancel();
                        settle(animCommit);
                    }
                    downX = e.getX();
                    dragging = false;
                    if (vt != null) vt.recycle();
                    vt = VelocityTracker.obtain();
                    vt.addMovement(e);
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    if (vt == null) return true;
                    vt.addMovement(e);
                    float dx = e.getX() - downX;
                    if (!dragging && !flipping && Math.abs(dx) > slop) {
                        int d = ((dx < 0) != rtl) ? 1 : -1;
                        if (canFlip(d)) {
                            beginFlip(d);
                            dragging = true;
                        }
                    }
                    if (dragging) {
                        progress = Math.min(1f, Math.abs(dx) / (getWidth() * 0.85f));
                        invalidate();
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (vt == null) return true;
                    vt.addMovement(e);
                    vt.computeCurrentVelocity(1000);
                    float vx = vt.getXVelocity();
                    vt.recycle();
                    vt = null;
                    if (dragging) {
                        boolean fwdVel = (vx < 0) != rtl;
                        boolean fast = Math.abs(vx) > 1200f && (fwdVel == (dir > 0));
                        dragging = false;
                        endFlip(progress > 0.35f || fast);
                    } else if (e.getActionMasked() == MotionEvent.ACTION_UP
                            && Math.abs(e.getX() - downX) <= slop && !flipping) {
                        boolean rightSide = e.getX() > getWidth() * 0.5f;
                        int d = (rightSide != rtl) ? 1 : -1;
                        if (canFlip(d)) {
                            beginFlip(d);
                            endFlip(true);
                        }
                    }
                    return true;
                }
                default:
                    return true;
            }
        }
    }
}
