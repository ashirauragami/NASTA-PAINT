package com.virtixstudio.nastapaint;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

/** Écrit un GIF animé en boucle (palette fixe de 252 couleurs, sans dépendance Android). */
public class GifEncoder {

    private static final int HSIZE = 9973;
    private final OutputStream out;
    private final int w;
    private final int h;
    private final byte[] blk = new byte[255];
    private int blkLen;
    private int cur;
    private int curBits;

    public GifEncoder(OutputStream out, int w, int h) throws IOException {
        this.out = out;
        this.w = w;
        this.h = h;
        writeAscii("GIF89a");
        writeShort(w);
        writeShort(h);
        out.write(0xF7);
        out.write(0);
        out.write(0);
        for (int i = 0; i < 256; i++) {
            int r = 0, g = 0, b = 0;
            if (i < 252) {
                r = (i / 42) * 255 / 5;
                g = ((i / 6) % 7) * 255 / 6;
                b = (i % 6) * 255 / 5;
            }
            out.write(r);
            out.write(g);
            out.write(b);
        }
        out.write(0x21);
        out.write(0xFF);
        out.write(11);
        writeAscii("NETSCAPE2.0");
        out.write(3);
        out.write(1);
        writeShort(0);
        out.write(0);
    }

    /** Délai en centièmes de seconde pour une image tenue hold tops à fps images/s. */
    public static int delayCs(int hold, int fps) {
        return Math.max(2, Math.round(100f * Math.max(1, hold) / Math.max(1, fps)));
    }

    /** Ajoute une image (pixels ARGB, taille w x h du constructeur). */
    public void addFrame(int[] argb, int delayCs) throws IOException {
        out.write(0x21);
        out.write(0xF9);
        out.write(4);
        out.write(0x04);
        writeShort(Math.max(2, delayCs));
        out.write(0);
        out.write(0);
        out.write(0x2C);
        writeShort(0);
        writeShort(0);
        writeShort(w);
        writeShort(h);
        out.write(0);
        byte[] idx = new byte[w * h];
        for (int i = 0; i < idx.length; i++) {
            int p = argb[i];
            int ri = (((p >> 16) & 255) * 5 + 127) / 255;
            int gi = (((p >> 8) & 255) * 6 + 127) / 255;
            int bi = ((p & 255) * 5 + 127) / 255;
            idx[i] = (byte) (ri * 42 + gi * 6 + bi);
        }
        lzw(idx);
    }

    public void finish() throws IOException {
        out.write(0x3B);
        out.flush();
    }

    private void lzw(byte[] px) throws IOException {
        out.write(8);
        int[] hk = new int[HSIZE];
        int[] hv = new int[HSIZE];
        Arrays.fill(hk, -1);
        int size = 9;
        int next = 258;
        blkLen = 0;
        cur = 0;
        curBits = 0;
        put(256, size);
        int prefix = px[0] & 0xFF;
        for (int i = 1; i < px.length; i++) {
            int c = px[i] & 0xFF;
            int key = (prefix << 8) | c;
            int slot = key % HSIZE;
            while (hk[slot] != -1 && hk[slot] != key) {
                slot = (slot + 1) % HSIZE;
            }
            if (hk[slot] == key) {
                prefix = hv[slot];
                continue;
            }
            put(prefix, size);
            if (next < 4096) {
                hk[slot] = key;
                hv[slot] = next++;
                if (next - 1 == (1 << size) && size < 12) {
                    size++;
                }
            } else {
                put(256, size);
                Arrays.fill(hk, -1);
                size = 9;
                next = 258;
            }
            prefix = c;
        }
        put(prefix, size);
        if (next < 4096) {
            next++;
            if (next - 1 == (1 << size) && size < 12) {
                size++;
            }
        }
        put(257, size);
        if (curBits > 0) {
            blk[blkLen++] = (byte) cur;
            cur = 0;
            curBits = 0;
        }
        flushBlock();
        out.write(0);
    }

    private void put(int code, int size) throws IOException {
        cur |= code << curBits;
        curBits += size;
        while (curBits >= 8) {
            blk[blkLen++] = (byte) cur;
            cur >>>= 8;
            curBits -= 8;
            if (blkLen == 255) {
                flushBlock();
            }
        }
    }

    private void flushBlock() throws IOException {
        if (blkLen > 0) {
            out.write(blkLen);
            out.write(blk, 0, blkLen);
            blkLen = 0;
        }
    }

    private void writeShort(int v) throws IOException {
        out.write(v & 255);
        out.write((v >> 8) & 255);
    }

    private void writeAscii(String s) throws IOException {
        for (int i = 0; i < s.length(); i++) {
            out.write(s.charAt(i));
        }
    }
}
