package com.nastapaint.virtixstudio;

import android.content.Context;
import java.util.ArrayList;

public class StrokeRecorder {
    public final ArrayList<Stroke> strokes = new ArrayList<>();
    public String id;
    public String name = "Sans titre";
    private Stroke cur;

    public StrokeRecorder(Context c, String projectId) {
        if (projectId == null) {
            id = ProjectStore.newId();
        } else {
            id = projectId;
            ProjectStore.Data d = ProjectStore.load(c, projectId);
            if (d != null) {
                strokes.addAll(d.strokes);
                name = d.meta.name;
            }
        }
    }

    public void start(float x, float y, int color, float width) {
        cur = new Stroke();
        cur.color = color;
        cur.width = width;
        cur.pts.add(x);
        cur.pts.add(y);
        strokes.add(cur);
    }

    public void move(float x, float y) {
        if (cur != null) { cur.pts.add(x); cur.pts.add(y); }
    }

    public void end() { cur = null; }

    public void undo() { if (!strokes.isEmpty()) strokes.remove(strokes.size() - 1); }

    public void clear() { strokes.clear(); }

    public void save(Context c, int w, int h) {
        if (strokes.isEmpty()) return;
        try { ProjectStore.save(c, id, name, w, h, strokes); } catch (Exception e) { e.printStackTrace(); }
    }
}
