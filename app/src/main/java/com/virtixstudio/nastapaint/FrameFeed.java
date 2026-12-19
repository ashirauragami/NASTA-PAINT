package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.nio.ByteBuffer;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Fournit les images d'une vidéo dans l'ordre, décodées d'une traite (MediaCodec),
 *  avec repli image par image si le décodeur échoue. */
final class FrameFeed {

    interface Cancel {
        boolean isCancelled();
    }

    static final class Item {
        final int index;
        final Bitmap bitmap;

        Item(int index, Bitmap bitmap) {
            this.index = index;
            this.bitmap = bitmap;
        }
    }

    private final Context ctx;
    private final Uri uri;
    private final long startMs;
    private final double stepMs;
    private final int n;
    private final int maxW;
    private final int maxH;
    private final Cancel cancel;
    private final LinkedBlockingQueue<Item> queue = new LinkedBlockingQueue<>(6);
    private final AtomicInteger fallbackNext = new AtomicInteger();
    private final ConcurrentLinkedQueue<MediaMetadataRetriever> retrievers = new ConcurrentLinkedQueue<>();
    private final ThreadLocal<MediaMetadataRetriever> local;
    private volatile boolean decoderDone;
    private volatile boolean stopped;
    private volatile int delivered;
    private Thread thread;

    FrameFeed(Context ctx, Uri uri, long startMs, double stepMs, int n, int maxW, int maxH, Cancel cancel) {
        this.ctx = ctx;
        this.uri = uri;
        this.startMs = startMs;
        this.stepMs = stepMs;
        this.n = n;
        this.maxW = maxW;
        this.maxH = maxH;
        this.cancel = cancel;
        this.local = new ThreadLocal<MediaMetadataRetriever>() {
            @Override
            protected MediaMetadataRetriever initialValue() {
                MediaMetadataRetriever r = new MediaMetadataRetriever();
                try {
                    r.setDataSource(FrameFeed.this.ctx, FrameFeed.this.uri);
                } catch (Throwable ignored) {
                    // le repli renverra des images vides
                }
                retrievers.add(r);
                return r;
            }
        };
    }

    void start() {
        thread = new Thread(() -> {
            try {
                decode();
            } catch (Throwable ignored) {
                // repli image par image pour la suite
            }
            fallbackNext.set(delivered);
            decoderDone = true;
        }, "frame-decoder");
        thread.setDaemon(true);
        thread.start();
    }

    /** Image suivante (dans n'importe quel ordre d'appel), ou null quand tout est servi. */
    Item next() throws InterruptedException {
        while (true) {
            Item it = queue.poll(50, TimeUnit.MILLISECONDS);
            if (it != null) {
                return it;
            }
            if (cancel.isCancelled() || stopped) {
                return null;
            }
            if (decoderDone && queue.isEmpty()) {
                break;
            }
        }
        int i = fallbackNext.getAndIncrement();
        if (i >= n) {
            return null;
        }
        Bitmap b = null;
        try {
            b = local.get().getScaledFrameAtTime((long) ((startMs + i * stepMs) * 1000.0),
                    MediaMetadataRetriever.OPTION_CLOSEST, maxW, maxH);
        } catch (Throwable ignored) {
            // image vide
        }
        return new Item(i, b);
    }

    void close() {
        stopped = true;
        Thread t = thread;
        if (t != null) {
            try {
                t.join(2000);
            } catch (InterruptedException ignored) {
                // on continue
            }
        }
        Item it;
        while ((it = queue.poll()) != null) {
            if (it.bitmap != null) {
                it.bitmap.recycle();
            }
        }
        MediaMetadataRetriever r;
        while ((r = retrievers.poll()) != null) {
            try {
                r.release();
            } catch (Throwable ignored) {
                // déjà libéré
            }
        }
    }

    private long targetUs(int i) {
        return (long) ((startMs + i * stepMs) * 1000.0);
    }

    private boolean put(Item it) throws InterruptedException {
        while (!stopped && !cancel.isCancelled()) {
            if (queue.offer(it, 100, TimeUnit.MILLISECONDS)) {
                return true;
            }
        }
        if (it.bitmap != null) {
            it.bitmap.recycle();
        }
        return false;
    }

    private void decode() throws Exception {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(ctx, uri, null);
            int track = -1;
            MediaFormat fmt = null;
            for (int t = 0; t < ex.getTrackCount(); t++) {
                MediaFormat f = ex.getTrackFormat(t);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/")) {
                    track = t;
                    fmt = f;
                    break;
                }
            }
            if (track < 0) {
                throw new IllegalStateException("pas de piste vidéo");
            }
            ex.selectTrack(track);
            int rot = fmt.containsKey("rotation-degrees") ? fmt.getInteger("rotation-degrees") : 0;
            rot = ((rot % 360) + 360) % 360;
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt, null, null, 0);
            codec.start();
            ex.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            boolean outputDone = false;
            while (!outputDone && delivered < n && !stopped && !cancel.isCancelled()) {
                if (!inputDone) {
                    int ii = codec.dequeueInputBuffer(10000);
                    if (ii >= 0) {
                        ByteBuffer ib = codec.getInputBuffer(ii);
                        int size = ib == null ? -1 : ex.readSampleData(ib, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(ii, 0, size, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int oi = codec.dequeueOutputBuffer(info, 10000);
                if (oi < 0) {
                    continue;
                }
                boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                long pts = info.presentationTimeUs;
                if (info.size > 0 && delivered < n && pts >= targetUs(delivered)) {
                    Image img = codec.getOutputImage(oi);
                    if (img == null || img.getFormat() != ImageFormat.YUV_420_888) {
                        throw new IllegalStateException("format de sortie inattendu");
                    }
                    Bitmap first = toBitmap(img, rot);
                    int cnt = 0;
                    while (delivered < n && pts >= targetUs(delivered)) {
                        Bitmap b = cnt == 0 ? first : first.copy(Bitmap.Config.ARGB_8888, false);
                        cnt++;
                        if (!put(new Item(delivered, b))) {
                            break;
                        }
                        delivered++;
                    }
                }
                codec.releaseOutputBuffer(oi, false);
                if (eos) {
                    outputDone = true;
                }
            }
        } finally {
            if (codec != null) {
                try {
                    codec.stop();
                } catch (Throwable ignored) {
                    // déjà arrêté
                }
                try {
                    codec.release();
                } catch (Throwable ignored) {
                    // déjà libéré
                }
            }
            ex.release();
        }
    }

    /** YUV 4:2:0 vers bitmap réduit (max maxW x maxH), avec la rotation de la vidéo. */
    private Bitmap toBitmap(Image img, int rot) {
        Rect crop = img.getCropRect();
        int cw = crop.width();
        int ch = crop.height();
        Image.Plane[] p = img.getPlanes();
        ByteBuffer yb = p[0].getBuffer();
        ByteBuffer ub = p[1].getBuffer();
        ByteBuffer vb = p[2].getBuffer();
        int ys = p[0].getRowStride();
        int us = p[1].getRowStride();
        int vs = p[2].getRowStride();
        int up = p[1].getPixelStride();
        int vp = p[2].getPixelStride();
        boolean swap = rot == 90 || rot == 270;
        int sw = swap ? ch : cw;
        int sh = swap ? cw : ch;
        float k = Math.min(1f, Math.min((float) maxW / sw, (float) maxH / sh));
        int ow = Math.max(1, Math.round(sw * k));
        int oh = Math.max(1, Math.round(sh * k));
        boolean hd = sw >= 1280 || sh >= 720;
        int[] out = new int[ow * oh];
        for (int oy = 0; oy < oh; oy++) {
            int dy = Math.min(sh - 1, oy * sh / oh);
            for (int ox = 0; ox < ow; ox++) {
                int dx = Math.min(sw - 1, ox * sw / ow);
                int x;
                int y;
                if (rot == 90) {
                    x = dy;
                    y = ch - 1 - dx;
                } else if (rot == 180) {
                    x = cw - 1 - dx;
                    y = ch - 1 - dy;
                } else if (rot == 270) {
                    x = cw - 1 - dy;
                    y = dx;
                } else {
                    x = dx;
                    y = dy;
                }
                int sx = x + crop.left;
                int sy = y + crop.top;
                int yy = (yb.get(sy * ys + sx) & 0xFF) - 16;
                int u = (ub.get((sy >> 1) * us + (sx >> 1) * up) & 0xFF) - 128;
                int v = (vb.get((sy >> 1) * vs + (sx >> 1) * vp) & 0xFF) - 128;
                if (yy < 0) {
                    yy = 0;
                }
                int base = 298 * yy + 128;
                int r;
                int g;
                int b;
                if (hd) {
                    r = (base + 459 * v) >> 8;
                    g = (base - 55 * u - 136 * v) >> 8;
                    b = (base + 541 * u) >> 8;
                } else {
                    r = (base + 409 * v) >> 8;
                    g = (base - 100 * u - 208 * v) >> 8;
                    b = (base + 516 * u) >> 8;
                }
                r = r < 0 ? 0 : (r > 255 ? 255 : r);
                g = g < 0 ? 0 : (g > 255 ? 255 : g);
                b = b < 0 ? 0 : (b > 255 ? 255 : b);
                out[oy * ow + ox] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        return Bitmap.createBitmap(out, ow, oh, Bitmap.Config.ARGB_8888);
    }
}
