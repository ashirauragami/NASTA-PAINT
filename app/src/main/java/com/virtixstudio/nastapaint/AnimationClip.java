package com.virtixstudio.nastapaint;

import java.util.ArrayList;
import java.util.List;

/** Une animation : suite d'images (frames) lues à une cadence donnée. */
public class AnimationClip {

    /** Une image : fichier PNG du projet + nombre de tops pendant lesquels elle reste affichée. */
    public static class Frame {
        public String file;
        public int hold = 1;

        public Frame(String file) {
            this.file = file;
        }
    }

    public int fps = 12;
    public int onionBefore = 2;
    public int onionAfter = 1;
    public final List<Frame> frames = new ArrayList<>();

    public Frame add(String file) {
        Frame f = new Frame(file);
        frames.add(f);
        return f;
    }

    public Frame insert(int index, String file) {
        Frame f = new Frame(file);
        frames.add(clamp(index, 0, frames.size()), f);
        return f;
    }

    public void remove(int index) {
        if (index >= 0 && index < frames.size()) {
            frames.remove(index);
        }
    }

    public void move(int from, int to) {
        if (from < 0 || from >= frames.size()) {
            return;
        }
        Frame f = frames.remove(from);
        frames.add(clamp(to, 0, frames.size()), f);
    }

    /** Nombre total de tops (somme des durées de chaque image). */
    public int totalTicks() {
        int n = 0;
        for (Frame f : frames) {
            n += Math.max(1, f.hold);
        }
        return n;
    }

    public long durationMs() {
        return totalTicks() * 1000L / Math.max(1, fps);
    }

    /** Index de l'image à afficher à l'instant donné (boucle si loop). */
    public int frameAt(long ms, boolean loop) {
        if (frames.isEmpty()) {
            return -1;
        }
        long tick = ms * Math.max(1, fps) / 1000L;
        int total = totalTicks();
        if (loop) {
            tick %= total;
        } else if (tick >= total) {
            return frames.size() - 1;
        }
        for (int i = 0; i < frames.size(); i++) {
            tick -= Math.max(1, frames.get(i).hold);
            if (tick < 0) {
                return i;
            }
        }
        return frames.size() - 1;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
