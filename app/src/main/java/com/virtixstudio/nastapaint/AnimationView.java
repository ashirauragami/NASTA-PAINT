package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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

/** Affiche une animation : scène, pelure d'oignon et timeline à vignettes (style Clip Studio / Krita). */
public class AnimationView extends View {
    public interface Listener {
        void onFrameChanged(int index);
    }

    private static final int COL_STAGE = 0xFF3A3D42;
    private static final int COL_TL_BG = 0xFF26282C;
    private static final int COL_RULER = 0xFF2F3136;
    private static final int COL_LINE = 0xFF45484F;
    private static final int COL_CELL = 0xFF383B41;
    private static final int COL_CELL_SEL = 0xFF454A53;
    private static final int COL_ACCENT = 0xFFF5F5F5;
    private static final int COL_ACCENT_TXT = 0xFFFFFFFF;
    private static final int COL_MUTED = 0xFF9AA0A8;

    private AnimationClip clip = new AnimationClip();
    private File dir;
    private AnimTimeline tl;
    private CellStore cs;
    private int tlW, tlH;
    private int current = 0;
    private boolean playing = false;
    private boolean scrubbing = false;
    private boolean onionOn = true;
    private boolean loop = true;
    private long startMs;
    private Listener listener;
    private float dp = 1f;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint onionBack = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint onionFront = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF stage = new RectF();
    private final RectF cell = new RectF();
    private final RectF inner = new RectF();
    private final RectF thumbR = new RectF();
    private final Map<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
            return size() > 6;
        }
    };
    private final Map<String, Bitmap> thumbs = new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
            return size() > 60;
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
        line.setStyle(Paint.Style.STROKE);
        label.setTextSize(10 * dp);
        label.setTextAlign(Paint.Align.LEFT);
        hint.setTextAlign(Paint.Align.CENTER);
        hint.setTextSize(14 * dp);
        hint.setColor(COL_MUTED);
        onionBack.setColorFilter(new PorterDuffColorFilter(0xFFE05050, PorterDuff.Mode.MULTIPLY));
        onionBack.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DARKEN));
        onionFront.setColorFilter(new PorterDuffColorFilter(0xFF3A74D6, PorterDuff.Mode.MULTIPLY));
        onionFront.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DARKEN));
    }

    public void setClip(AnimationClip c, File framesDir) {
        clip = c;
        tl = null;
        dir = framesDir;
        current = 0;
        playing = false;
        cache.clear();
        thumbs.clear();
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

    public boolean isOnion() {
        return onionOn;
    }

    public void setOnion(boolean on) {
        onionOn = on;
        invalidate();
    }

    public boolean isLoop() {
        return loop;
    }

    public void setLoop(boolean on) {
        loop = on;
    }

    /** À appeler après avoir réécrit un fichier d'image. */
    public void reloadFrames() {
        cache.clear();
        thumbs.clear();
        invalidate();
    }

    public void step(int delta) {
        setCurrent(current + delta);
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
        if (!loop && current >= clip.frames.size() - 1) {
            current = 0;
        }
        playing = true;
        if (audioHook != null) { audioHook.onPlay(startTick(current) * 1000L / Math.max(1, clip.fps)); }
        startMs = SystemClock.uptimeMillis() - startTick(current) * 1000L / Math.max(1, clip.fps);
        postInvalidateOnAnimation();
    }

    public void stop() {
        if (playing && audioHook != null) { audioHook.onStop(); }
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
        if (tl != null) { return tlBmp(i); }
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

    /** Petite vignette décodée à basse résolution pour la timeline. */
    private Bitmap thumb(int i) {
        if (tl != null) { return tlThumb(i); }
        if (dir == null || i < 0 || i >= clip.frames.size()) {
            return null;
        }
        String name = clip.frames.get(i).file;
        Bitmap t = thumbs.get(name);
        if (t == null) {
            File f = new File(dir, name);
            if (!f.exists()) {
                return null;
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int target = (int) (96 * dp);
            int s = 1;
            while (o.outWidth / (s * 2) >= target && o.outHeight / (s * 2) >= target) {
                s *= 2;
            }
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            t = BitmapFactory.decodeFile(f.getPath(), o2);
            if (t != null) {
                thumbs.put(name, t);
            }
        }
        return t;
    }

    private void fit(Bitmap b, int w, int h, RectF out) {
        float m = 16 * dp;
        float s = Math.min((w - 2 * m) / b.getWidth(), (h - 2 * m) / b.getHeight());
        float bw = b.getWidth() * s;
        float bh = b.getHeight() * s;
        float x = (w - bw) / 2f;
        float y = (h - bh) / 2f;
        out.set(x, y, x + bw, y + bh);
    }

    private void onion(Canvas c, int i, RectF r, Paint p, int alpha) {
        Bitmap b = bmp(i);
        if (b != null) {
            p.setAlpha(alpha);
            c.drawBitmap(b, null, r, p);
        }
    }

    private int timelineHeight() {
        return (int) (100 * dp);
    }

    private float cellW() {
        return 60 * dp;
    }

    private float timelineOffset(float bw) {
        int hold = Math.max(1, clip.frames.get(current).hold);
        return getWidth() / 2f - (startTick(current) + hold / 2f) * bw;
    }

    private void changeTo(int idx) {
        if (idx >= 0 && idx != current) {
            current = idx;
            if (listener != null) {
                listener.onFrameChanged(idx);
            }
        }
    }

    private void advance() {
        if (!playing || clip.frames.isEmpty()) {
            return;
        }
        long el = SystemClock.uptimeMillis() - startMs;
        if (!loop && el >= clip.durationMs()) {
            playing = false;
            changeTo(clip.frames.size() - 1);
            if (listener != null) {
                listener.onFrameChanged(current);
            }
            return;
        }
        changeTo(pingPong ? clip.frameAt(pingTime(el), false) : clip.frameAt(el, loop));
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        int ah = h - timelineHeight();
        c.drawColor(COL_STAGE);
        advance();
        drawStage(c, w, ah);
        drawTimeline(c, w, ah, h);
        if (playing) {
            postInvalidateOnAnimation();
        }
    }

    private void drawStage(Canvas c, int w, int ah) {
        Bitmap cur = bmp(current);
        if (cur == null) {
            c.drawText("Aucune image", w / 2f, ah / 2f, hint);
            return;
        }
        fit(cur, w, ah, stage);
        fill.setColor(0x66000000);
        c.drawRect(stage.left + 2 * dp, stage.top + 3 * dp,
                stage.right + 2 * dp, stage.bottom + 3 * dp, fill);
        fill.setColor(0xFFFFFFFF);
        c.drawRect(stage, fill);
        c.drawBitmap(cur, null, stage, paint);
        if (onionOn && !playing) {
            for (int k = 1; k <= onBefore; k++) {
                onion(c, current - k, stage, onionBack, onionAlpha(k, onBefore));
            }
            for (int k = 1; k <= onAfter; k++) {
                onion(c, current + k, stage, onionFront, onionAlpha(k, onAfter));
            }
        }
        line.setColor(0xFF1B1C1F);
        line.setStrokeWidth(dp);
        c.drawRect(stage, line);
    }

    private void drawTimeline(Canvas c, int w, int ah, int h) {
        float rh = 20 * dp;
        fill.setColor(COL_TL_BG);
        c.drawRect(0, ah, w, h, fill);
        fill.setColor(COL_RULER);
        c.drawRect(0, ah, w, ah + rh, fill);
        fill.setColor(COL_LINE);
        c.drawRect(0, ah, w, ah + dp, fill);
        if (clip.frames.isEmpty()) {
            return;
        }
        float bw = cellW();
        float off = timelineOffset(bw);
        int t = 0;
        for (int i = 0; i < clip.frames.size(); i++) {
            int hold = Math.max(1, clip.frames.get(i).hold);
            float x0 = off + t * bw;
            float x1 = x0 + hold * bw;
            t += hold;
            if (x1 < 0 || x0 > w) {
                continue;
            }
            label.setColor(i == current ? COL_ACCENT_TXT : COL_MUTED);
            c.drawText(String.valueOf(i + 1), x0 + 4 * dp, ah + rh - 6 * dp, label);
            fill.setColor(COL_LINE);
            c.drawRect(x0, ah + rh - 6 * dp, x0 + dp, ah + rh, fill);

            cell.set(x0 + 2 * dp, ah + rh + 6 * dp, x1 - 2 * dp, h - 6 * dp);
            fill.setColor(i == current ? COL_CELL_SEL : COL_CELL);
            c.drawRoundRect(cell, 5 * dp, 5 * dp, fill);

            Bitmap th = thumb(i);
            if (th != null) {
                float m = 4 * dp;
                inner.set(cell.left + m, cell.top + m, cell.right - m, cell.bottom - m);
                float s = Math.min(inner.width() / th.getWidth(), inner.height() / th.getHeight());
                float tw = th.getWidth() * s;
                float thh = th.getHeight() * s;
                thumbR.set(inner.centerX() - tw / 2f, inner.centerY() - thh / 2f,
                        inner.centerX() + tw / 2f, inner.centerY() + thh / 2f);
                fill.setColor(0xFFFFFFFF);
                c.drawRect(thumbR, fill);
                c.drawBitmap(th, null, thumbR, paint);
            }
            if (i == current) {
                line.setColor(COL_ACCENT);
                line.setStrokeWidth(2 * dp);
                c.drawRoundRect(cell, 5 * dp, 5 * dp, line);
            }
        }
        float cx = w / 2f;
        fill.setColor(COL_ACCENT);
        c.drawRect(cx - dp, ah, cx + dp, ah + rh, fill);
        path.reset();
        path.moveTo(cx - 6 * dp, ah);
        path.lineTo(cx + 6 * dp, ah);
        path.lineTo(cx, ah + 8 * dp);
        path.close();
        c.drawPath(path, fill);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            scrubbing = e.getY() >= getHeight() - timelineHeight();
        }
        if ((a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) && scrubbing
                && !clip.frames.isEmpty()) {
            float bw = cellW();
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

    /** Moteur branché : une cellule de la piste 1 = une image, l'affichage passe par compose(). */
    public void setTimeline(AnimTimeline t, CellStore store, File framesDir, int w, int h) {
        AnimationClip nc = new AnimationClip();
        nc.fps = t.fps;
        if (!t.tracks.isEmpty()) {
            for (AnimTimeline.Cell k : t.tracks.get(0).cells) {
                AnimationClip.Frame f = nc.add(k.file);
                f.hold = Math.max(1, k.length);
            }
        }
        tl = t;
        cs = store;
        tlW = w;
        tlH = h;
        clip = nc;
        dir = framesDir;
        current = 0;
        playing = false;
        cache.clear();
        thumbs.clear();
        invalidate();
    }

    private Bitmap tlBmp(int i) {
        if (i < 0 || i >= clip.frames.size()) {
            return null;
        }
        String key = "t" + i + ":" + clip.frames.get(i).file;
        Bitmap b = cache.get(key);
        if (b == null) {
            b = cs.compose(tl, startTick(i), tlW, tlH);
            cache.put(key, b);
        }
        return b;
    }

    private Bitmap tlThumb(int i) {
        if (i < 0 || i >= clip.frames.size()) {
            return null;
        }
        String key = "t" + i + ":" + clip.frames.get(i).file;
        Bitmap th = thumbs.get(key);
        if (th == null) {
            Bitmap full = tlBmp(i);
            if (full == null) {
                return null;
            }
            float s = Math.min(1f, 96 * dp / Math.max(full.getWidth(), full.getHeight()));
            th = Bitmap.createScaledBitmap(full, Math.max(1, Math.round(full.getWidth() * s)),
                    Math.max(1, Math.round(full.getHeight() * s)), true);
            if (th == full) {
                th = full.copy(Bitmap.Config.ARGB_8888, false);
            }
            thumbs.put(key, th);
        }
        return th;
    }

    public interface AudioHook {
        void onPlay(long posMs);

        void onStop();
    }

    public AudioHook audioHook;

    private int onBefore = 1;
    private int onAfter = 1;
    private int alphaFirst = 127;
    private int alphaLast = 127;
    private boolean pingPong = false;
    private int playMode = 0;

    private int onionAlpha(int k, int n) {
        if (n <= 1) {
            return alphaFirst;
        }
        return alphaFirst + (alphaLast - alphaFirst) * (k - 1) / (n - 1);
    }

    private long pingTime(long el) {
        long d = clip.durationMs();
        if (d <= 0) {
            return 0;
        }
        long m = el % (2 * d);
        return m < d ? m : Math.max(0, 2 * d - 1 - m);
    }

    public void setOnionConfig(int before, int after, int first, int last, int colPast, int colFuture) {
        onBefore = before;
        onAfter = after;
        alphaFirst = first;
        alphaLast = last;
        onionBack.setColorFilter(new PorterDuffColorFilter(colPast, PorterDuff.Mode.MULTIPLY));
        onionFront.setColorFilter(new PorterDuffColorFilter(colFuture, PorterDuff.Mode.MULTIPLY));
        invalidate();
    }

    /** 0 = boucle, 1 = aller-retour, 2 = une fois. */
    public void setPlayMode(int mode) {
        playMode = mode;
        pingPong = mode == 1;
        loop = mode != 2;
    }

    public int getPlayMode() {
        return playMode;
    }
}
