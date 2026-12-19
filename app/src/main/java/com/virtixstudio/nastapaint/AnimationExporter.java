package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;

/** Export GIF / MP4 d'une animation, directement depuis l'atelier. */
final class AnimationExporter {
    private static boolean busy;

    private AnimationExporter() { }

    static void choose(final Activity act, final Project project, final ProjectStore store) {
        new AlertDialog.Builder(act)
                .setTitle("Exporter l'animation")
                .setItems(new String[]{"GIF", "MP4 (vidéo)"}, (d, which) -> run(act, project, store, which == 1))
                .show();
    }

    private static void run(final Activity act, Project p0, final ProjectStore store, final boolean mp4) {
        if (busy) {
            return;
        }
        Project fresh = store.load(p0.key());
        final Project p = fresh != null ? fresh : p0;
        p.ensureHolds();
        final int fps = Math.max(1, p.fps);
        final AnimTimeline tl = new AnimTimeline();
        tl.fps = fps;
        AnimTimeline.Track trk = tl.addTrack("Calque 1");
        int tick = 0;
        for (int i = 0; i < p.pageCount; i++) {
            int hd = p.holdAt(i);
            trk.cells.add(new AnimTimeline.Cell(store.pageFile(p, i).getName(), tick, hd));
            tick += hd;
        }
        tl.length = Math.max(1, tick);
        final CellStore cs = new CellStore(store.projectDir(p));
        busy = true;
        Toast.makeText(act, mp4 ? "Export MP4 en cours…" : "Export du GIF en cours…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            final String m = mp4 ? exportMp4(act, p, store, tl, cs, fps) : exportGif(act, p, tl, cs, fps);
            act.runOnUiThread(() -> {
                busy = false;
                Toast.makeText(act, m, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private static String exportGif(Activity act, Project p, AnimTimeline tl, CellStore cs, int fps) {
        try {
            File dir = act.getExternalFilesDir(null);
            if (dir == null) {
                dir = act.getFilesDir();
            }
            File out = new File(dir, p.folder + ".gif");
            int w = p.width;
            int h = p.height;
            FileOutputStream os = new FileOutputStream(out);
            try {
                GifEncoder enc = new GifEncoder(os, w, h);
                Bitmap frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(frame);
                int[] px = new int[w * h];
                int tk = 0;
                for (int i = 0; i < p.pageCount; i++) {
                    Bitmap src = cs.compose(tl, tk, w, h);
                    c.drawColor(Color.WHITE);
                    if (src != null) {
                        try {
                            c.drawBitmap(src, null, new Rect(0, 0, w, h), null);
                        } finally {
                            src.recycle();
                        }
                    }
                    frame.getPixels(px, 0, w, 0, 0, w, h);
                    enc.addFrame(px, GifEncoder.delayCs(p.holdAt(i), fps));
                    tk += p.holdAt(i);
                }
                enc.finish();
                frame.recycle();
            } finally {
                os.close();
            }
            return "GIF enregistré : " + out.getAbsolutePath();
        } catch (Exception | OutOfMemoryError e) {
            return "Échec de l'export du GIF";
        }
    }

    private static String exportMp4(Activity act, Project p, ProjectStore store, AnimTimeline tl, CellStore cs, int fps) {
        File tmp = new File(act.getCacheDir(), "anim_export.mp4");
        File mixed = new File(act.getCacheDir(), "anim_export_audio.mp4");
        Mp4Encoder enc = null;
        try {
            int w = p.width;
            int h = p.height;
            int[] sz = Mp4Encoder.contentSize(w, h, Math.min(Math.min(w, h), 720));
            int cw = sz[0];
            int ch = sz[1];
            if (!Mp4Encoder.supported(cw, ch)) {
                return "MP4 non pris en charge sur ce téléphone";
            }
            enc = new Mp4Encoder(tmp, cw, ch);
            Bitmap frame = Bitmap.createBitmap(enc.vw, enc.vh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(frame);
            int tk = 0;
            for (int i = 0; i < p.pageCount; i++) {
                Bitmap src = cs.compose(tl, tk, w, h);
                c.drawColor(Color.WHITE);
                c.drawBitmap(src, null, new Rect(0, 0, cw, ch), null);
                src.recycle();
                enc.addFrame(frame, tk * 1000000L / fps);
                tk += p.holdAt(i);
            }
            enc.finish(tk * 1000000L / fps);
            frame.recycle();
            enc.release();
            enc = null;
            boolean noAudio = false;
            File outF = tmp;
            File au = null;
            if (p.audio != null && !p.audio.isEmpty()) {
                File f = new File(store.projectDir(p), p.audio);
                au = f.exists() ? f : null;
            }
            if (au != null) {
                if (AudioMux.mux(tmp, au, mixed)) {
                    outF = mixed;
                } else {
                    noAudio = true;
                }
            }
            return SaveHelper.saveVideo(act, outF, p.folder)
                    ? (noAudio ? "MP4 enregistré sans audio (utilise un fichier m4a ou aac)" : "MP4 enregistré")
                    : "Enregistrement du MP4 impossible";
        } catch (Exception | OutOfMemoryError e) {
            return "Échec de l'export MP4";
        } finally {
            if (enc != null) {
                enc.release();
            }
            tmp.delete();
            mixed.delete();
        }
    }
}
