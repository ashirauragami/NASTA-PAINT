package com.virtixstudio.nastapaint;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Convertit un audio (mp3, wav, ogg, flac…) en AAC dans audio.m4a. */
final class AudioConvert {
    private static final long WAIT = 10000;

    private AudioConvert() {
    }

    static String ensureM4a(File src) throws IOException {
        File tmp = new File(src.getParentFile(), "audio_conv.tmp");
        try {
            convert(src, tmp);
            src.delete();
            if (!tmp.renameTo(new File(src.getParentFile(), "audio.m4a"))) {
                throw new IOException("renommage impossible");
            }
        } finally {
            tmp.delete();
        }
        return "audio.m4a";
    }

    static void fromPcm(short[] pcm, int rate, File out) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(pcm.length * 2).order(ByteOrder.nativeOrder());
        b.asShortBuffer().put(pcm);
        Writer w = new Writer(out, rate, 1);
        try {
            w.write(b);
            w.finish();
        } finally {
            w.release();
        }
    }

    private static void convert(File in, File out) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec dec = null;
        Writer w = null;
        try {
            ex.setDataSource(in.getPath());
            MediaFormat f = null;
            for (int i = 0; i < ex.getTrackCount() && f == null; i++) {
                MediaFormat t = ex.getTrackFormat(i);
                if (t.getString(MediaFormat.KEY_MIME).startsWith("audio/")) {
                    f = t;
                    ex.selectTrack(i);
                }
            }
            if (f == null) {
                throw new IOException("pas de piste audio");
            }
            dec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            dec.configure(f, null, null, 0);
            dec.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            while (true) {
                if (!inputDone) {
                    int i = dec.dequeueInputBuffer(WAIT);
                    if (i >= 0) {
                        int n = ex.readSampleData(dec.getInputBuffer(i), 0);
                        if (n < 0) {
                            dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            dec.queueInputBuffer(i, 0, n, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int o = dec.dequeueOutputBuffer(info, WAIT);
                if (o >= 0) {
                    if (info.size > 0) {
                        if (w == null) {
                            MediaFormat of = dec.getOutputFormat();
                            w = new Writer(out, of.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                                    of.getInteger(MediaFormat.KEY_CHANNEL_COUNT));
                        }
                        ByteBuffer b = dec.getOutputBuffer(o);
                        b.limit(info.offset + info.size);
                        b.position(info.offset);
                        w.write(b);
                    }
                    boolean end = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    dec.releaseOutputBuffer(o, false);
                    if (end) {
                        break;
                    }
                }
            }
            if (w == null) {
                throw new IOException("audio vide");
            }
            w.finish();
        } finally {
            if (w != null) {
                w.release();
            }
            if (dec != null) {
                dec.release();
            }
            ex.release();
        }
    }

    private static final class Writer {
        private final MediaCodec enc;
        private final MediaMuxer mux;
        private final int frame;
        private final int bytesPerSec;
        private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        private long sent;
        private int track = -1;
        private boolean ended;

        Writer(File out, int rate, int channels) throws IOException {
            frame = 2 * channels;
            bytesPerSec = rate * frame;
            MediaFormat f = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, channels);
            f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            f.setInteger(MediaFormat.KEY_BIT_RATE, 64000 * channels);
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
            enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            enc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            enc.start();
            mux = new MediaMuxer(out.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        }

        void write(ByteBuffer pcm) {
            while (pcm.hasRemaining()) {
                int i = enc.dequeueInputBuffer(WAIT);
                if (i >= 0) {
                    ByteBuffer in = enc.getInputBuffer(i);
                    int n = Math.min(in.remaining() - in.remaining() % frame, pcm.remaining());
                    ByteBuffer part = pcm.duplicate();
                    part.limit(part.position() + n);
                    in.put(part);
                    pcm.position(pcm.position() + n);
                    enc.queueInputBuffer(i, 0, n, sent * 1000000L / bytesPerSec, 0);
                    sent += n;
                }
                drain(0);
            }
        }

        void finish() {
            int i;
            while ((i = enc.dequeueInputBuffer(WAIT)) < 0) {
                drain(0);
            }
            enc.queueInputBuffer(i, 0, 0, sent * 1000000L / bytesPerSec,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            while (!ended) {
                drain(WAIT);
            }
            mux.stop();
        }

        private void drain(long wait) {
            int o;
            while ((o = enc.dequeueOutputBuffer(info, wait)) != MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = mux.addTrack(enc.getOutputFormat());
                    mux.start();
                } else if (o >= 0) {
                    if (info.size > 0 && track >= 0
                            && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        mux.writeSampleData(track, enc.getOutputBuffer(o), info);
                    }
                    ended = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    enc.releaseOutputBuffer(o, false);
                    if (ended) {
                        return;
                    }
                }
            }
        }

        void release() {
            enc.release();
            mux.release();
        }
    }
}
