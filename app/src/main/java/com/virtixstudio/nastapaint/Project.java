package com.virtixstudio.nastapaint;

/** Un projet enregistré : manga (one shot) ou illustration. */
public class Project {

    public static final String TYPE_MANGA_ONESHOT = "manga_oneshot";
    public static final String TYPE_ILLUSTRATION = "illustration";
    public static final String TYPE_ANIMATION = "animation";
    public static final String TYPE_3D = "studio3d";
    public static final String TYPE_ANIM3D = "anim3d";

    /** Nom du dossier du projet (dérivé du titre). */
    public String folder = "";
    public String parent = "";
    public String type = TYPE_ILLUSTRATION;
    public String title = "";
    public int pageCount = 1;
    public int width = 0;
    public int height = 0;
    public String formatLabel = "";
    public long createdAt = 0L;
    public long updatedAt = 0L;
    /** Page ouverte en dernier, à partir de 0. */
    public int currentPage = 0;
    /** Images par seconde (animation seulement). */
    public int fps = 12;
    public String audio = "";
    /** Durée d'affichage de chaque image en tops (animation seulement). */
    public int[] holds = new int[0];

    /** Durée d'affichage d'une image ; 1 par défaut. */
    public int holdAt(int index) {
        if (holds == null || index < 0 || index >= holds.length) {
            return 1;
        }
        return Math.max(1, holds[index]);
    }

    /** Aligne le tableau des durées sur le nombre d'images. */
    public void ensureHolds() {
        if (holds == null) {
            holds = new int[0];
        }
        if (holds.length == pageCount) {
            return;
        }
        int[] fixed = new int[Math.max(0, pageCount)];
        for (int i = 0; i < fixed.length; i++) {
            fixed[i] = i < holds.length ? Math.max(1, holds[i]) : 1;
        }
        holds = fixed;
    }

    /** Dossier parent selon le type : "manga" ou "illustration". */
    public static String dirOf(String type) {
        if (type != null && type.startsWith("manga")) {
            return "manga";
        }
        if (TYPE_ANIMATION.equals(type)) {
            return "animation";
        }
        if (TYPE_3D.equals(type)) return "studio3d";
        if (TYPE_ANIM3D.equals(type)) return "anim3d";
        return "illustration";
    }

    public String typeDir() {
        return dirOf(type);
    }

    /** Clé unique : "dossierType/dossierProjet". */
    public String key() {
        return typeDir() + "/" + folder;
    }

    public Project copy() {
        Project p = new Project();
        p.folder = folder;
        p.type = type;
        p.title = title;
        p.pageCount = pageCount;
        p.width = width;
        p.height = height;
        p.formatLabel = formatLabel;
        p.createdAt = createdAt;
        p.updatedAt = updatedAt;
        p.currentPage = currentPage;
        p.fps = fps;
        p.audio = audio;
        p.holds = holds == null ? new int[0] : holds.clone();
        return p;
    }
}
