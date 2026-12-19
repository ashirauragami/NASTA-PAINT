package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** Import d'un PSD exporté par ibisPaint (8 bits RGB, calques bruts ou RLE) vers un projet Nasta. */
public class PsdImporter {
    static final int REQ = 7303;
    private static final long MAX_BYTES = 600L * 1024 * 1024;

    static void addRow(Activity a, LinearLayout list, int color) {
        TextView t = new TextView(a);
        t.setText("Importer depuis ibisPaint (.psd)  ›");
        t.setTextSize(16);
        t.setTextColor(color);
        int p = (int) (14 * a.getResources().getDisplayMetrics().density);
        t.setPadding(0, p, 0, p);
        t.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            a.startActivityForResult(i, REQ);
        });
        list.addView(t);
    }

    static boolean onResult(Activity a, int req, int res, Intent data) {
        if (req != REQ) {
            return false;
        }
        if (res != Activity.RESULT_OK || data == null || data.getData() == null) {
            return true;
        }
        Uri u = data.getData();
        Toast.makeText(a, "Import PSD en cours…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String msg;
            try {
                String name = "ibisPaint";
                try (Cursor c = a.getContentResolver().query(u, null, null, null, null)) {
                    if (c != null && c.moveToFirst()) {
                        int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (i >= 0 && c.getString(i) != null) {
                            name = c.getString(i);
                        }
                    }
                }
                name = name.replaceFirst("\\.[^.]*$", "");
                Project p = importPsd(a, a.getContentResolver().openInputStream(u), name);
                msg = "Importé : " + p.title;
            } catch (OutOfMemoryError e) {
                msg = "Échec : mémoire insuffisante (trop de calques ou image trop grande)";
            } catch (Exception e) {
                msg = "Échec : " + e.getMessage();
            }
            final String m = msg;
            a.runOnUiThread(() -> Toast.makeText(a, m, Toast.LENGTH_LONG).show());
        }).start();
        return true;
    }

    private static final class Rec {
        int top, left, bottom, right, opacity, flags, sect = -1;
        String key = "norm", name = "";
        int[] chId, chLen;
    }

    static Project importPsd(Activity a, InputStream raw, String title) throws Exception {
        if (raw == null) {
            throw new IOException("fichier illisible");
        }
        DataInputStream d = new DataInputStream(new BufferedInputStream(raw, 1 << 16));
        byte[] sig = new byte[4];
        d.readFully(sig);
        if (!"8BPS".equals(new String(sig, "ISO-8859-1"))) {
            throw new IOException("ce n'est pas un PSD");
        }
        int ver = d.readUnsignedShort();
        if (ver != 1) {
            throw new IOException("PSB (grand PSD) non pris en charge");
        }
        skip(d, 6);
        d.readUnsignedShort();
        int H = d.readInt();
        int W = d.readInt();
        int depth = d.readUnsignedShort();
        int mode = d.readUnsignedShort();
        if (depth != 8 || mode != 3) {
            throw new IOException("PSD 8 bits RGB seulement");
        }
        if (W <= 0 || H <= 0 || (long) W * H > 40_000_000L) {
            throw new IOException("image trop grande");
        }
        skip(d, d.readInt());
        skip(d, d.readInt());
        d.readInt();
        int liLen = d.readInt();
        if (liLen <= 0) {
            throw new IOException("PSD sans calques : exporte en PSD avec calques depuis ibisPaint");
        }
        int count = Math.abs(d.readShort());
        if (count == 0) {
            throw new IOException("PSD sans calques");
        }
        if ((long) W * H * 4L * count > MAX_BYTES) {
            throw new IOException("trop de calques pour la mémoire (" + count + ")");
        }
        List<Rec> recs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            recs.add(readRec(d));
        }
        ProjectStore st = new ProjectStore(a);
        String t = title;
        int n = 2;
        while (st.nameExists(Project.TYPE_ILLUSTRATION, t)) {
            t = title + " " + n++;
        }
        List<DrawingLayer> layers = new ArrayList<>();
        long stamp = System.nanoTime();
        for (int i = 0; i < recs.size(); i++) {
            Rec r = recs.get(i);
            int lw = r.right - r.left, lh = r.bottom - r.top;
            byte[] pr = null, pg = null, pb = null, pa = null;
            for (int c = 0; c < r.chId.length; c++) {
                byte[] data = new byte[r.chLen[c]];
                d.readFully(data);
                if (lw <= 0 || lh <= 0 || r.chId[c] < -1 || r.chId[c] > 2) {
                    continue;
                }
                byte[] px = decode(data, lw, lh);
                if (r.chId[c] == 0) pr = px;
                else if (r.chId[c] == 1) pg = px;
                else if (r.chId[c] == 2) pb = px;
                else pa = px;
            }
            if (r.sect >= 1 && r.sect <= 3) {
                continue;
            }
            DrawingLayer l = new DrawingLayer("psd_" + stamp + "_" + i,
                    r.name.isEmpty() ? "Calque " + (layers.size() + 1) : r.name, W, H);
            l.visible = (r.flags & 2) == 0;
            l.opacity = r.opacity;
            l.blendMode = blend(r.key);
            int x0 = Math.max(r.left, 0), y0 = Math.max(r.top, 0);
            int x1 = Math.min(r.right, W), y1 = Math.min(r.bottom, H);
            if (x1 > x0 && y1 > y0 && pr != null && pg != null && pb != null) {
                int cw = x1 - x0, ch = y1 - y0;
                int[] px = new int[cw * ch];
                for (int y = 0; y < ch; y++) {
                    for (int x = 0; x < cw; x++) {
                        int si = (y0 + y - r.top) * lw + (x0 + x - r.left);
                        int al = pa == null ? 255 : pa[si] & 255;
                        px[y * cw + x] = (al << 24) | ((pr[si] & 255) << 16)
                                | ((pg[si] & 255) << 8) | (pb[si] & 255);
                    }
                }
                l.bitmap.setPixels(px, 0, cw, x0, y0, cw, ch);
            }
            layers.add(l);
        }
        if (layers.isEmpty()) {
            throw new IOException("aucun calque exploitable");
        }
        Project p = st.create(Project.TYPE_ILLUSTRATION, t, 1, W, H, "ibisPaint");
        st.writeLayers(p, 0, layers, layers.size() - 1);
        Bitmap flat = FrameStore.flatten(layers, W, H);
        st.writePage(p, 0, flat);
        return p;
    }

    private static Rec readRec(DataInputStream d) throws IOException {
        Rec r = new Rec();
        r.top = d.readInt();
        r.left = d.readInt();
        r.bottom = d.readInt();
        r.right = d.readInt();
        int nc = d.readUnsignedShort();
        r.chId = new int[nc];
        r.chLen = new int[nc];
        for (int i = 0; i < nc; i++) {
            r.chId[i] = d.readShort();
            r.chLen[i] = d.readInt();
        }
        byte[] b4 = new byte[4];
        d.readFully(b4);
        d.readFully(b4);
        r.key = new String(b4, "ISO-8859-1");
        r.opacity = d.readUnsignedByte();
        d.readUnsignedByte();
        r.flags = d.readUnsignedByte();
        d.readUnsignedByte();
        int el = d.readInt();
        byte[] ex = new byte[el];
        d.readFully(ex);
        ByteBuffer bb = ByteBuffer.wrap(ex);
        if (bb.remaining() < 8) {
            return r;
        }
        bb.position(bb.position() + Math.min(bb.getInt(), bb.remaining()));
        bb.position(bb.position() + Math.min(bb.getInt(), bb.remaining()));
        int nl = bb.get() & 255;
        byte[] nm = new byte[Math.min(nl, bb.remaining())];
        bb.get(nm);
        r.name = new String(nm, "ISO-8859-1");
        int pad = (4 - ((1 + nl) % 4)) % 4;
        bb.position(bb.position() + Math.min(pad, bb.remaining()));
        while (bb.remaining() >= 12) {
            byte[] s = new byte[4];
            bb.get(s);
            byte[] k = new byte[4];
            bb.get(k);
            int len = bb.getInt();
            if (len < 0 || len > bb.remaining()) {
                break;
            }
            String key = new String(k, "ISO-8859-1");
            int next = bb.position() + len + (len & 1);
            if ("luni".equals(key) && len >= 4) {
                int cc = bb.getInt();
                if (cc > 0 && cc * 2 <= len - 4) {
                    byte[] u = new byte[cc * 2];
                    bb.get(u);
                    String nn = new String(u, "UTF-16BE").replace("\u0000", "");
                    if (!nn.isEmpty()) {
                        r.name = nn;
                    }
                }
            } else if ("lsct".equals(key) && len >= 4) {
                r.sect = bb.getInt();
            }
            bb.position(Math.min(next, ex.length));
        }
        return r;
    }

    private static byte[] decode(byte[] data, int lw, int lh) throws IOException {
        if (data.length < 2) {
            throw new IOException("canal vide");
        }
        int comp = ((data[0] & 255) << 8) | (data[1] & 255);
        byte[] out = new byte[lw * lh];
        if (comp == 0) {
            System.arraycopy(data, 2, out, 0, Math.min(out.length, data.length - 2));
            return out;
        }
        if (comp != 1) {
            throw new IOException("compression ZIP du PSD non prise en charge");
        }
        int pos = 2 + lh * 2;
        for (int row = 0; row < lh; row++) {
            int cnt = ((data[2 + row * 2] & 255) << 8) | (data[3 + row * 2] & 255);
            int end = Math.min(pos + cnt, data.length);
            int rp = 0, base = row * lw;
            while (pos < end) {
                int n = data[pos++];
                if (n >= 0) {
                    for (int i = 0; i <= n && pos < end; i++) {
                        byte v = data[pos++];
                        if (rp < lw) out[base + rp++] = v;
                    }
                } else if (n != -128 && pos < end) {
                    byte v = data[pos++];
                    for (int i = 0; i < 1 - n; i++) {
                        if (rp < lw) out[base + rp++] = v;
                    }
                }
            }
            pos = end;
        }
        return out;
    }

    private static int blend(String k) {
        switch (k) {
            case "mul ": return 1;
            case "scrn": return 2;
            case "over": return 3;
            case "dark": return 4;
            case "lite": return 5;
            case "lddg": return 6;
            default: return 0;
        }
    }

    private static void skip(DataInputStream d, long n) throws IOException {
        while (n > 0) {
            long k = d.skip(n);
            if (k <= 0) {
                if (d.read() < 0) {
                    throw new EOFException();
                }
                k = 1;
            }
            n -= k;
        }
    }
}
