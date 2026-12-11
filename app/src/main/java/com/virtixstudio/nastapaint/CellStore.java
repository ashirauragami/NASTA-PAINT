package com.virtixstudio.nastapaint;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.LruCache;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Disque et cache d'une AnimTimeline : un PNG par cellule, plus timeline.txt. */
public class CellStore {
    private final File dir;
    private final LruCache<String, Bitmap> cache;

    public CellStore(File dir) {
        this.dir = dir;
        dir.mkdirs();
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024 / 8);
        cache = new LruCache<String, Bitmap>(maxKb) {
            @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount() / 1024; }
        };
    }

    public boolean save(Bitmap bmp, String name) {
        cache.remove(name);
        return FrameStore.save(bmp, new File(dir, name));
    }

    public Bitmap load(String name) {
        Bitmap b = cache.get(name);
        if (b == null) {
            b = FrameStore.load(new File(dir, name));
            if (b != null) cache.put(name, b);
        }
        return b;
    }

    /** Image complète : fond blanc, pistes visibles du bas vers le haut avec leur opacité. */
    public Bitmap compose(AnimTimeline t, int frame, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(0xFFFFFFFF);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (int i = t.tracks.size() - 1; i >= 0; i--) {
            AnimTimeline.Track track = t.tracks.get(i);
            if (!track.visible) continue;
            AnimTimeline.Cell cell = t.cellAt(track, frame);
            if (cell == null || cell.file == null) continue;
            Bitmap b = load(cell.file);
            if (b == null) continue;
            p.setAlpha(Math.round(Math.max(0f, Math.min(1f, track.opacity)) * 255));
            if (b.getWidth() == w && b.getHeight() == h) { c.drawBitmap(b, 0f, 0f, p); } else { c.drawBitmap(b, null, new android.graphics.Rect(0, 0, w, h), p); }
        }
        return out;
    }

    /** Écrit dans un fichier temporaire puis renomme, pour ne jamais laisser un fichier à moitié. */
    public boolean saveTimeline(AnimTimeline t) {
        try {
            File tmp = new File(dir, "timeline.tmp");
            Files.write(tmp.toPath(), t.serialize().getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), new File(dir, "timeline.txt").toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** null si l'animation n'a pas encore de grille. */
    public AnimTimeline loadTimeline() {
        try {
            File f = new File(dir, "timeline.txt");
            if (!f.exists()) return null;
            return AnimTimeline.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }
}
