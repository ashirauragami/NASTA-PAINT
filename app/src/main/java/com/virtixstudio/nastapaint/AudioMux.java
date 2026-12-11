package com.virtixstudio.nastapaint;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.File;
import java.nio.ByteBuffer;

/** Ajoute une piste audio (AAC) à un MP4 fini, coupée à la durée de la vidéo. */
final class AudioMux {
    private AudioMux() {
    }

    static boolean mux(File video, File audio, File out) {
        MediaExtractor vx = new MediaExtractor();
        MediaExtractor ax = new MediaExtractor();
        MediaMuxer mm = null;
        boolean started = false;
        try {
            vx.setDataSource(video.getPath());
            ax.setDataSource(audio.getPath());
            int vt = pick(vx, "video/");
            int at = pick(ax, "audio/");
            if (vt < 0 || at < 0) {
                return false;
            }
            vx.selectTrack(vt);
            ax.selectTrack(at);
            MediaFormat vf = vx.getTrackFormat(vt);
            MediaFormat af = ax.getTrackFormat(at);
            long limit = vf.containsKey(MediaFormat.KEY_DURATION)
                    ? vf.getLong(MediaFormat.KEY_DURATION) : Long.MAX_VALUE;
            mm = new MediaMuxer(out.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int vi = mm.addTrack(vf);
            int ai = mm.addTrack(af);
            mm.start();
            started = true;
            copy(vx, mm, vi, Long.MAX_VALUE);
            copy(ax, mm, ai, limit);
            mm.stop();
            started = false;
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            vx.release();
            ax.release();
            if (mm != null) {
                try {
                    if (started) {
                        mm.stop();
                    }
                } catch (Exception ignore) {
                }
                mm.release();
            }
        }
    }

    private static int pick(MediaExtractor ex, String prefix) {
        for (int i = 0; i < ex.getTrackCount(); i++) {
            String m = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
            if (m != null && m.startsWith(prefix)) {
                return i;
            }
        }
        return -1;
    }

    private static void copy(MediaExtractor ex, MediaMuxer mm, int track, long limitUs) {
        ByteBuffer buf = ByteBuffer.allocate(1 << 21);
        MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
        while (true) {
            buf.clear();
            int n = ex.readSampleData(buf, 0);
            if (n < 0) {
                break;
            }
            long t = ex.getSampleTime();
            if (t > limitUs) {
                break;
            }
            int fl = (ex.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                    ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
            bi.set(0, n, t, fl);
            mm.writeSampleData(track, buf, bi);
            ex.advance();
        }
    }
}
