package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Rejoue le journal de dessin sans écran et l'encode en vidéo MP4. */
final class TimelapseExporter {

    interface Progress {
        void on(int percent);
    }

    private static final int MAX_SIDE = 720;
    private static final int FPS = 30;
    private static final int TARGET_FRAMES = 900;
    private static final int HOLD_FRAMES = 45;

    private final List<TimelapseActivity.Ev> evs;
    private final int pw;
    private final int ph;
    private final int bw;
    private final int bh;
    private final int vw;
    private final int vh;
    private final float scale;

    private final LinkedHashMap<String, Bitmap> layers = new LinkedHashMap<>();
    private final ArrayList<TimelapseActivity.Ev> active = new ArrayList<>();
    private final ArrayList<TimelapseActivity.Ev> redo = new ArrayList<>();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paper = new Paint();
    private final PorterDuffXfermode clearMode =
            new PorterDuffXfermode(PorterDuff.Mode.CLEAR);

    private MediaCodec codec;
    private MediaMuxer muxer;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    private int track = -1;
    private boolean started = false;

    static void export(List<TimelapseActivity.Ev> evs, int w, int h,
                       File out, Progress prog) throws Exception {
        new TimelapseExporter(evs, w, h).run(out, prog);
    }

    private TimelapseExporter(List<TimelapseActivity.Ev> list, int w, int h) {
        evs = list;
        pw = Math.max(1, w);
        ph = Math.max(1, h);
        scale = Math.min(1f, (float) MAX_SIDE / Math.max(pw, ph));
        bw = Math.max(1, Math.round(pw * scale));
        bh = Math.max(1, Math.round(ph * scale));
        vw = ((bw + 15) / 16) * 16;
        vh = ((bh + 15) / 16) * 16;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        paper.setColor(Color.WHITE);
    }

    private void run(File out, Progress prog) throws Exception {
        long total = 0;
        for (TimelapseActivity.Ev e : evs) {
            if (e.kind == TimelapseActivity.KIND_STROKE) {
                total += e.pts.length / 2;
            }
        }
        int budget = (int) Math.max(2, total / TARGET_FRAMES);

        MediaFormat fmt = MediaFormat.createVideoFormat("video/avc", vw, vh);
        fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        fmt.setInteger(MediaFormat.KEY_BIT_RATE, Math.max(1000000, vw * vh * 4));
        fmt.setInteger(MediaFormat.KEY_FRAME_RATE, FPS);
        fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);

        codec = MediaCodec.createEncoderByType("video/avc");
        Bitmap frame = null;
        try {
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            muxer = new MediaMuxer(out.getAbsolutePath(),
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

            frame = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888);
            Canvas fc = new Canvas(frame);
            int[] px = new int[vw * vh];

            int evIndex = 0;
            int ptIndex = 0;
            int frames = 0;

            while (evIndex < evs.size()) {
                int left = budget;
                while (left > 0 && evIndex < evs.size()) {
                    TimelapseActivity.Ev e = evs.get(evIndex);
                    if (e.kind == TimelapseActivity.KIND_STROKE) {
                        int n = e.pts.length / 2;
                        int to = Math.min(n, ptIndex + left);
                        drawPart(e, ptIndex, to);
                        left -= Math.max(1, to - ptIndex);
                        ptIndex = to;
                        if (ptIndex >= n) {
                            active.add(e);
                            redo.clear();
                            evIndex++;
                            ptIndex = 0;
                        }
                    } else {
                        applyOp(e);
                        evIndex++;
                        left -= Math.max(1, budget / 2);
                    }
                }
                compose(fc);
                feed(frame, px, frames++);
                if (prog != null && frames % 10 == 0) {
                    prog.on(Math.min(99, evIndex * 100 / Math.max(1, evs.size())));
                }
            }
            for (int i = 0; i < HOLD_FRAMES; i++) {
                feed(frame, px, frames++);
            }
            finish(frames);
            if (prog != null) {
                prog.on(100);
            }
        } finally {
            try {
                codec.stop();
            } catch (Exception ignore) {
            }
            codec.release();
            if (muxer != null) {
                try {
                    if (started) {
                        muxer.stop();
                    }
                } catch (Exception ignore) {
                }
                muxer.release();
            }
            for (Bitmap b : layers.values()) {
                if (b != null && !b.isRecycled()) {
                    b.recycle();
                }
            }
            layers.clear();
            if (frame != null) {
                frame.recycle();
            }
        }
    }

    // ---------------- encodage ----------------

    private void feed(Bitmap frame, int[] px, int index) throws Exception {
        frame.getPixels(px, 0, vw, 0, 0, vw, vh);
        long pts = index * 1000000L / FPS;
        while (true) {
            drain(false);
            int ii = codec.dequeueInputBuffer(10000);
            if (ii < 0) {
                continue;
            }
            Image img = codec.getInputImage(ii);
            if (img == null) {
                throw new IllegalStateException("encodeur video non compatible");
            }
            fill(img, px);
            codec.queueInputBuffer(ii, 0, vw * vh * 3 / 2, pts, 0);
            return;
        }
    }

    private void fill(Image img, int[] px) {
        Image.Plane[] pl = img.getPlanes();
        ByteBuffer yb = pl[0].getBuffer();
        int ys = pl[0].getRowStride();
        ByteBuffer ub = pl[1].getBuffer();
        int us = pl[1].getRowStride();
        int up = pl[1].getPixelStride();
        ByteBuffer vb = pl[2].getBuffer();
        int vs = pl[2].getRowStride();
        int vp = pl[2].getPixelStride();

        for (int y = 0; y < vh; y++) {
            int base = y * vw;
            int yo = y * ys;
            for (int x = 0; x < vw; x++) {
                int c = px[base + x];
                int r = (c >> 16) & 255;
                int g = (c >> 8) & 255;
                int b = c & 255;
                yb.put(yo + x, (byte) (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16));
            }
        }
        for (int y = 0; y < vh; y += 2) {
            for (int x = 0; x < vw; x += 2) {
                int c0 = px[y * vw + x];
                int c1 = px[y * vw + x + 1];
                int c2 = px[(y + 1) * vw + x];
                int c3 = px[(y + 1) * vw + x + 1];
                int r = (((c0 >> 16) & 255) + ((c1 >> 16) & 255)
                        + ((c2 >> 16) & 255) + ((c3 >> 16) & 255)) >> 2;
                int g = (((c0 >> 8) & 255) + ((c1 >> 8) & 255)
                        + ((c2 >> 8) & 255) + ((c3 >> 8) & 255)) >> 2;
                int b = ((c0 & 255) + (c1 & 255) + (c2 & 255) + (c3 & 255)) >> 2;
                int cy = y >> 1;
                int cx = x >> 1;
                ub.put(cy * us + cx * up,
                        (byte) (((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128));
                vb.put(cy * vs + cx * vp,
                        (byte) (((112 * r - 94 * g - 18 * b + 128) >> 8) + 128));
            }
        }
    }

    private void finish(int frames) throws Exception {
        long pts = frames * 1000000L / FPS;
        while (true) {
            drain(false);
            int ii = codec.dequeueInputBuffer(10000);
            if (ii < 0) {
                continue;
            }
            codec.queueInputBuffer(ii, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            break;
        }
        drain(true);
    }

    private void drain(boolean end) {
        while (true) {
            int oi = codec.dequeueOutputBuffer(info, end ? 10000 : 0);
            if (oi == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!end) {
                    return;
                }
            } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = muxer.addTrack(codec.getOutputFormat());
                muxer.start();
                started = true;
            } else if (oi >= 0) {
                ByteBuffer ob = codec.getOutputBuffer(oi);
                if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                    info.size = 0;
                }
                if (info.size > 0 && started && ob != null) {
                    ob.position(info.offset);
                    ob.limit(info.offset + info.size);
                    muxer.writeSampleData(track, ob, info);
                }
                codec.releaseOutputBuffer(oi, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    return;
                }
            }
        }
    }

    // ---------------- rejeu du dessin ----------------

    private void compose(Canvas fc) {
        fc.drawColor(0xFF000000);
        int ox = (vw - bw) / 2;
        int oy = (vh - bh) / 2;
        fc.drawRect(ox, oy, ox + bw, oy + bh, paper);
        for (Bitmap b : layers.values()) {
            fc.drawBitmap(b, ox, oy, null);
        }
    }

    private void applyOp(TimelapseActivity.Ev e) {
        if (e.kind == TimelapseActivity.KIND_SNAP) { active.add(e); redo.clear(); applySnap(e); return; }
        switch (e.kind) {
            case TimelapseActivity.KIND_UNDO:
                if (!active.isEmpty()) {
                    redo.add(active.remove(active.size() - 1));
                    rebuild();
                }
                break;
            case TimelapseActivity.KIND_REDO:
                if (!redo.isEmpty()) {
                    active.add(redo.remove(redo.size() - 1));
                    rebuild();
                }
                break;
            case TimelapseActivity.KIND_CLEAR:
                active.add(e);
                redo.clear();
                eraseAll();
                break;
            default:
                break;
        }
    }

    private void eraseAll() {
        for (Bitmap b : layers.values()) {
            b.eraseColor(Color.TRANSPARENT);
        }
    }

    private void applySnap(TimelapseActivity.Ev e) {
        Bitmap b = layerBitmap(e.layer);
        if (b == null) {
            return;
        }
        b.eraseColor(Color.TRANSPARENT);
        if (e.file == null || e.file.isEmpty()) {
            return;
        }
        Bitmap s = android.graphics.BitmapFactory.decodeFile(e.file);
        if (s == null) {
            return;
        }
        new Canvas(b).drawBitmap(s, null,
                new android.graphics.Rect(0, 0, b.getWidth(), b.getHeight()), null);
        s.recycle();
    }

    private void rebuild() {
        eraseAll();
        for (TimelapseActivity.Ev e : active) {
            if (e.kind == TimelapseActivity.KIND_CLEAR) {
                eraseAll();
            } else {
                if (e.kind == TimelapseActivity.KIND_SNAP) { applySnap(e); } else { drawPart(e, 0, e.pts.length / 2); }
            }
        }
    }

    private Bitmap layerBitmap(String id) {
        Bitmap b = layers.get(id);
        if (b == null) {
            try {
                b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            } catch (OutOfMemoryError err) {
                return null;
            }
            layers.put(id, b);
        }
        return b;
    }

    private void drawPart(TimelapseActivity.Ev e, int from, int to) {
        Bitmap b = layerBitmap(e.layer);
        if (b == null) {
            return;
        }
        Canvas c = new Canvas(b);
        c.scale(scale, scale);

        line.setStrokeWidth(Math.max(1f, e.width));
        if (e.eraser) {
            line.setXfermode(clearMode);
            line.setColor(Color.TRANSPARENT);
        } else {
            line.setXfermode(null);
            line.setColor(e.color);
        }

        if (from == 0) {
            c.drawPoint(e.pts[0], e.pts[1], line);
        }
        for (int i = Math.max(from, 1); i < to; i++) {
            c.drawLine(e.pts[2 * (i - 1)], e.pts[2 * (i - 1) + 1],
                    e.pts[2 * i], e.pts[2 * i + 1], line);
        }
        line.setXfermode(null);
    }
}
