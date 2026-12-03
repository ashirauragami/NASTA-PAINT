package com.virtixstudio.nastapaint;

/** Formats de toile pour l'animation (vidéo, pas papier). */
public class AnimationFormat {

    public final String label;
    public final int width;
    public final int height;

    public AnimationFormat(String label, int width, int height) {
        this.label = label;
        this.width = width;
        this.height = height;
    }

    public static final AnimationFormat[] ALL = {
        new AnimationFormat("16:9 HD léger", 1280, 720),
        new AnimationFormat("16:9 Full HD", 1920, 1080),
        new AnimationFormat("9:16 vertical", 720, 1280),
        new AnimationFormat("1:1 carré", 1080, 1080),
    };

    public static final int[] FPS_CHOICES = {8, 12, 24};
    public static final int DEFAULT_FPS = 12;

    public static AnimationFormat defaultFormat() {
        return ALL[0];
    }
}
