package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;

/** Encodeur MP4 (H.264) : une image par page, durée libre, mémoire réduite (conversion par bandes). */
final class Mp4Encoder {

    private static final String MIME = "video/avc";
    private static final int BAND = 32;

    final int vw;
    final int vh;
    private final MediaCodec codec;
    private final MediaMuxer muxer;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    private final int[] px;
    private int track = -1;
    private boolean started;

    static int align16(int v) {
        return ((v + 15) / 16) * 16;
    }

    /** Taille de contenu pour un côté court donné, en gardant le ratio de la page. */
    static int[] contentSize(int pw, int ph, int shortSide) {
        float s = (float) shortSide / Math.max(1, Math.min(pw, ph));
        int w = Math.max(2, Math.round(pw * s) & ~1);
        int h = Math.max(2, Math.round(ph * s) & ~1);
        return new int[]{w, h};
    }

    /** Vrai si un encodeur H.264 de ce téléphone gère cette taille. */
    static boolean supported(int w, int h) {
        try {
            MediaFormat f = MediaFormat.createVideoFormat(MIME, align16(w), align16(h));
            return new MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(f) != null;
        } catch (Exception e) {
            return false;
        }
    }

    Mp4Encoder(File out, int w, int h) throws IOException {
        vw = align16(w);
        vh = align16(h);
        px = new int[vw * BAND];
        MediaFormat probe = MediaFormat.createVideoFormat(MIME, vw, vh);
        String name = new MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(probe);
        codec = name != null ? MediaCodec.createByCodecName(name) : MediaCodec.createEncoderByType(MIME);
        MediaMuxer m;
        try {
            long want = (long) vw * vh * 3L;
            int bitrate = codec.getCodecInfo().getCapabilitiesForType(MIME)
                    .getVideoCapabilities().getBitrateRange()
                    .clamp((int) Math.max(2000000L, Math.min(want, 200000000L)));
            MediaFormat fmt = MediaFormat.createVideoFormat(MIME, vw, vh);
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            fmt.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
            fmt.setInteger(MediaFormat.KEY_FRAME_RATE, 30);
            fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            m = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        } catch (IOException | RuntimeException e) {
            codec.release();
            throw e;
        }
        muxer = m;
    }

    /** Ajoute une image (bitmap de taille vw x vh) à l'instant ptsUs. */
    void addFrame(Bitmap bmp, long ptsUs) {
        int ii;
        while ((ii = codec.dequeueInputBuffer(10000)) < 0) {
            drain(false);
        }
        Image img = codec.getInputImage(ii);
        fill(img, bmp);
        codec.queueInputBuffer(ii, 0, vw * vh * 3 / 2, ptsUs, 0);
        drain(false);
    }

    void finish(long ptsUs) {
        while (true) {
            drain(false);
            int ii = codec.dequeueInputBuffer(10000);
            if (ii < 0) {
                continue;
            }
            codec.queueInputBuffer(ii, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            break;
        }
        drain(true);
    }

    void release() {
        try {
            codec.stop();
        } catch (Exception ignore) {
        }
        codec.release();
        try {
            if (started) {
                muxer.stop();
            }
        } catch (Exception ignore) {
        }
        muxer.release();
    }

    private void fill(Image img, Bitmap bmp) {
        Image.Plane[] pl = img.getPlanes();
        ByteBuffer yb = pl[0].getBuffer();
        int ys = pl[0].getRowStride();
        ByteBuffer ub = pl[1].getBuffer();
        int us = pl[1].getRowStride();
        int up = pl[1].getPixelStride();
        ByteBuffer vb = pl[2].getBuffer();
        int vs = pl[2].getRowStride();
        int vp = pl[2].getPixelStride();

        for (int y0 = 0; y0 < vh; y0 += BAND) {
            int hh = Math.min(BAND, vh - y0);
            bmp.getPixels(px, 0, vw, 0, y0, vw, hh);
            for (int r = 0; r < hh; r++) {
                int yo = (y0 + r) * ys;
                int base = r * vw;
                for (int x = 0; x < vw; x++) {
                    int c = px[base + x];
                    int rr = (c >> 16) & 255;
                    int g = (c >> 8) & 255;
                    int b = c & 255;
                    yb.put(yo + x, (byte) (((66 * rr + 129 * g + 25 * b + 128) >> 8) + 16));
                }
            }
            for (int r = 0; r + 1 < hh; r += 2) {
                int cy = (y0 + r) >> 1;
                for (int x = 0; x < vw; x += 2) {
                    int c0 = px[r * vw + x];
                    int c1 = px[r * vw + x + 1];
                    int c2 = px[(r + 1) * vw + x];
                    int c3 = px[(r + 1) * vw + x + 1];
                    int rr = (((c0 >> 16) & 255) + ((c1 >> 16) & 255)
                            + ((c2 >> 16) & 255) + ((c3 >> 16) & 255)) >> 2;
                    int g = (((c0 >> 8) & 255) + ((c1 >> 8) & 255)
                            + ((c2 >> 8) & 255) + ((c3 >> 8) & 255)) >> 2;
                    int b = ((c0 & 255) + (c1 & 255) + (c2 & 255) + (c3 & 255)) >> 2;
                    int cx = x >> 1;
                    ub.put(cy * us + cx * up, (byte) (((-38 * rr - 74 * g + 112 * b + 128) >> 8) + 128));
                    vb.put(cy * vs + cx * vp, (byte) (((112 * rr - 94 * g - 18 * b + 128) >> 8) + 128));
                }
            }
        }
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
}
