package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/** Affiche une animation : image courante, pelure d'oignon, timeline et lecture. */
public class AnimationView extends View {

    public interface Listener {
        void onFrameChanged(int index);
    }

    private AnimationClip clip = new AnimationClip();
    private File dir;
    private int current = 0;
    private boolean playing = false;
    private boolean scrubbing = false;
    private long startMs;
    private Listener listener;
    private float dp = 1f;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint onionBack = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint onionFront = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Map<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
            return size() > 6;
        }
    };

    public AnimationView(Context c) {
        super(c);
        init();
    }

    public AnimationView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        dp = getResources().getDisplayMetrics().density;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(14 * dp);
        text.setColor(0xFF202020);
        onionBack.setColorFilter(new PorterDuffColorFilter(0xFFE05050, PorterDuff.Mode.MULTIPLY));
        onionBack.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DARKEN));
        onionFront.setColorFilter(new PorterDuffColorFilter(0xFF4080E0, PorterDuff.Mode.MULTIPLY));
        onionFront.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DARKEN));
    }

    public void setClip(AnimationClip c, File framesDir) {
        clip = c;
        dir = framesDir;
        current = 0;
        playing = false;
        cache.clear();
        invalidate();
    }

    public AnimationClip getClip() {
        return clip;
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public int getCurrent() {
        return current;
    }

    public boolean isPlaying() {
        return playing;
    }

    /** À appeler après avoir réécrit un fichier d'image. */
    public void reloadFrames() {
        cache.clear();
        invalidate();
    }

    public void setCurrent(int i) {
        if (clip.frames.isEmpty()) {
            return;
        }
        int n = Math.max(0, Math.min(i, clip.frames.size() - 1));
        playing = false;
        if (n != current) {
            current = n;
            if (listener != null) {
                listener.onFrameChanged(n);
            }
        }
        invalidate();
    }

    public void play() {
        if (clip.frames.isEmpty()) {
            return;
        }
        playing = true;
        startMs = SystemClock.uptimeMillis() - startTick(current) * 1000L / Math.max(1, clip.fps);
        postInvalidateOnAnimation();
    }

    public void stop() {
        playing = false;
        invalidate();
    }

    private int startTick(int idx) {
        int t = 0;
        for (int i = 0; i < idx && i < clip.frames.size(); i++) {
            t += Math.max(1, clip.frames.get(i).hold);
        }
        return t;
    }

    private Bitmap bmp(int i) {
        if (dir == null || i < 0 || i >= clip.frames.size()) {
            return null;
        }
        String name = clip.frames.get(i).file;
        Bitmap b = cache.get(name);
        if (b == null) {
            b = FrameStore.load(new File(dir, name));
            if (b != null) {
                cache.put(name, b);
            }
        }
        return b;
    }

    private RectF fit(Bitmap b, int w, int h) {
        float m = 12 * dp;
        float s = Math.min((w - 2 * m) / b.getWidth(), (h - 2 * m) / b.getHeight());
        float bw = b.getWidth() * s;
        float bh = b.getHeight() * s;
        float x = (w - bw) / 2f;
        float y = (h - bh) / 2f;
        return new RectF(x, y, x + bw, y + bh);
    }

    private void onion(Canvas c, int i, RectF r, Paint p, int alpha) {
        Bitmap b = bmp(i);
        if (b != null) {
            p.setAlpha(alpha);
            c.drawBitmap(b, null, r, p);
        }
    }

    private float timelineOffset(float bw) {
        int hold = Math.max(1, clip.frames.get(current).hold);
        return getWidth() / 2f - (startTick(current) + hold / 2f) * bw;
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xFFCDD0D6);
        int tl = (int) (64 * dp);
        int ah = getHeight() - tl;
        if (playing) {
            int idx = clip.frameAt(SystemClock.uptimeMillis() - startMs, true);
            if (idx >= 0 && idx != current) {
                current = idx;
                if (listener != null) {
                    listener.onFrameChanged(idx);
                }
            }
        }
        Bitmap cur = bmp(current);
        if (cur != null) {
            RectF r = fit(cur, getWidth(), ah);
            c.drawBitmap(cur, null, r, paint);
            if (!playing) {
                for (int k = 1; k <= clip.onionBefore; k++) {
                    onion(c, current - k, r, onionBack, 110 / k);
                }
                for (int k = 1; k <= clip.onionAfter; k++) {
                    onion(c, current + k, r, onionFront, 110 / k);
                }
            }
        }
        fill.setColor(0xFF3A3D44);
        c.drawRect(0, ah, getWidth(), getHeight(), fill);
        if (!clip.frames.isEmpty()) {
            float bw = 48 * dp;
            float off = timelineOffset(bw);
            int t = 0;
            for (int i = 0; i < clip.frames.size(); i++) {
                int hold = Math.max(1, clip.frames.get(i).hold);
                float x0 = off + t * bw;
                float x1 = x0 + hold * bw;
                t += hold;
                if (x1 < 0 || x0 > getWidth()) {
                    continue;
                }
                fill.setColor(i == current ? 0xFF6AAEF0 : 0xFFE8E8E8);
                c.drawRoundRect(x0 + 2 * dp, ah + 8 * dp, x1 - 2 * dp, getHeight() - 8 * dp, 8 * dp, 8 * dp, fill);
                c.drawText(String.valueOf(i + 1), (x0 + x1) / 2f, ah + tl / 2f + 5 * dp, text);
            }
        }
        if (playing) {
            postInvalidateOnAnimation();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            scrubbing = e.getY() >= getHeight() - 64 * dp;
        }
        if ((a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) && scrubbing
                && !clip.frames.isEmpty()) {
            float bw = 48 * dp;
            float x = e.getX() - timelineOffset(bw);
            int t = 0;
            for (int i = 0; i < clip.frames.size(); i++) {
                t += Math.max(1, clip.frames.get(i).hold);
                if (x < t * bw) {
                    setCurrent(i);
                    return true;
                }
            }
            setCurrent(clip.frames.size() - 1);
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            scrubbing = false;
        }
        return true;
    }
}
