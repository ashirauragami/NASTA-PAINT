package com.virtixstudio.nastapaint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Moteur d'animation : grille calques x images. Une cellule = un dessin tenu sur plusieurs images. */
public class AnimTimeline {

    public static final class Cell {
        public String file;
        public int start, length;
        public Cell(String file, int start, int length) {
            this.file = file; this.start = start; this.length = length;
        }
        public int end() { return start + length; }
    }

    public static final class Track {
        public String name;
        public boolean visible = true;
        public float opacity = 1f;
        public int id, counter;
        public final List<Cell> cells = new ArrayList<>();
        public Track(String name, int id) { this.name = clean(name); this.id = id; }
    }

    public int fps = 12;
    public int length = 12;
    public final List<Track> tracks = new ArrayList<>();
    private int nextId = 1;

    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    public Track addTrack(String name) {
        Track t = new Track(name, nextId++);
        tracks.add(t);
        return t;
    }

    public void removeTrack(int i) { tracks.remove(i); }

    public void moveTrack(int from, int to) { tracks.add(to, tracks.remove(from)); }

    public String newFile(Track t) {
        return String.format(Locale.US, "t%d_%04d.png", t.id, ++t.counter);
    }

    public Cell cellAt(Track t, int frame) {
        for (Cell c : t.cells) if (frame >= c.start && frame < c.end()) return c;
        return null;
    }

    /** Vide [from, to) sur une piste, en coupant les cellules qui le chevauchent. */
    public void clear(Track t, int from, int to) {
        List<Cell> out = new ArrayList<>();
        for (Cell c : t.cells) {
            if (c.end() <= from || c.start >= to) { out.add(c); continue; }
            if (c.start < from) out.add(new Cell(c.file, c.start, from - c.start));
            if (c.end() > to) out.add(new Cell(c.file, to, c.end() - to));
        }
        t.cells.clear();
        t.cells.addAll(out);
        sort(t);
    }

    /** Pose un dessin sur [start, start+len). file = null : case vide explicite. */
    public Cell setCell(Track t, int start, int len, String file) {
        if (len < 1) len = 1;
        clear(t, start, start + len);
        Cell c = new Cell(file, start, len);
        t.cells.add(c);
        sort(t);
        if (start + len > length) length = start + len;
        return c;
    }

    /** Change la durée de tenue d'une cellule (recouvre les suivantes si besoin). */
    public void hold(Track t, Cell c, int newLen) {
        int s = c.start;
        String f = c.file;
        t.cells.remove(c);
        setCell(t, s, newLen, f);
    }

    public void insertFrames(int at, int n) {
        for (Track t : tracks) {
            for (Cell c : t.cells) {
                if (c.start >= at) c.start += n;
                else if (c.end() > at) c.length += n;
            }
        }
        length += n;
    }

    public void deleteFrames(int at, int n) {
        for (Track t : tracks) {
            clear(t, at, at + n);
            for (Cell c : t.cells) if (c.start >= at + n) c.start -= n;
        }
        length = Math.max(1, length - n);
    }

    private void sort(Track t) {
        Collections.sort(t.cells, new Comparator<Cell>() {
            @Override public int compare(Cell a, Cell b) { return Integer.compare(a.start, b.start); }
        });
    }

    /** Fichiers à superposer pour une image, du fond vers le dessus. */
    public List<String> filesAt(int frame) {
        List<String> out = new ArrayList<>();
        for (int i = tracks.size() - 1; i >= 0; i--) {
            Track t = tracks.get(i);
            if (!t.visible) continue;
            Cell c = cellAt(t, frame);
            if (c != null && c.file != null) out.add(c.file);
        }
        return out;
    }

    public long durationMs() { return length * 1000L / fps; }

    public int frameAt(long ms, boolean loop) {
        int f = (int) (ms * fps / 1000L);
        return loop ? f % length : Math.min(f, length - 1);
    }

    public String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append("fps\t").append(fps).append('\n');
        sb.append("length\t").append(length).append('\n');
        for (Track t : tracks) {
            sb.append("track\t").append(t.name).append('\t').append(t.visible ? 1 : 0)
              .append('\t').append(t.opacity).append('\t').append(t.id)
              .append('\t').append(t.counter).append('\n');
            for (Cell c : t.cells)
                sb.append("cell\t").append(c.file == null ? "-" : c.file).append('\t')
                  .append(c.start).append('\t').append(c.length).append('\n');
        }
        return sb.toString();
    }

    public static AnimTimeline parse(String s) {
        AnimTimeline a = new AnimTimeline();
        Track cur = null;
        int maxId = 0;
        for (String line : s.split("\n")) {
            String[] p = line.split("\t");
            try {
                if (p[0].equals("fps")) a.fps = Integer.parseInt(p[1]);
                else if (p[0].equals("length")) a.length = Integer.parseInt(p[1]);
                else if (p[0].equals("track")) {
                    cur = new Track(p[1], Integer.parseInt(p[4]));
                    cur.visible = p[2].equals("1");
                    cur.opacity = Float.parseFloat(p[3]);
                    cur.counter = Integer.parseInt(p[5]);
                    maxId = Math.max(maxId, cur.id);
                    a.tracks.add(cur);
                } else if (p[0].equals("cell") && cur != null) {
                    cur.cells.add(new Cell(p[1].equals("-") ? null : p[1],
                            Integer.parseInt(p[2]), Integer.parseInt(p[3])));
                }
            } catch (RuntimeException e) { /* ligne ignorée */ }
        }
        a.nextId = maxId + 1;
        for (Track t : a.tracks) a.sort(t);
        return a;
    }
}
