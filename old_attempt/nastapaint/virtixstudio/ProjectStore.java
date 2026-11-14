package com.nastapaint.virtixstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.util.*;

public class ProjectStore {

    public static class Meta {
        public String id, name;
        public long created, modified;
        public int w, h, count;
    }

    public static class Data {
        public Meta meta = new Meta();
        public ArrayList<Stroke> strokes = new ArrayList<>();
    }

    public static String newId() { return "p" + System.currentTimeMillis(); }

    public static File dir(Context c, String id) {
        File d = new File(c.getFilesDir(), "projects/" + id);
        d.mkdirs();
        return d;
    }

    static String read(File f) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String l;
        while ((l = r.readLine()) != null) sb.append(l);
        r.close();
        return sb.toString();
    }

    static void write(File f, String s) throws IOException {
        OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8");
        w.write(s);
        w.close();
    }

    public static void draw(Canvas cv, List<Stroke> ss, int max) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        int used = 0;
        for (Stroke s : ss) {
            int n = s.pts.size() / 2;
            if (n == 0) continue;
            int take = Math.min(n, max - used);
            if (take <= 0) break;
            used += take;
            p.setColor(s.color);
            p.setStrokeWidth(s.width);
            Path path = new Path();
            path.moveTo(s.pts.get(0), s.pts.get(1));
            for (int i = 1; i < take; i++) path.lineTo(s.pts.get(2 * i), s.pts.get(2 * i + 1));
            if (take == 1) path.lineTo(s.pts.get(0) + 0.01f, s.pts.get(1));
            cv.drawPath(path, p);
        }
    }

    public static void save(Context c, String id, String name, int w, int h, List<Stroke> strokes) throws Exception {
        File d = dir(c, id);
        File mf = new File(d, "meta.json");
        long created = System.currentTimeMillis();
        if (mf.exists()) {
            try { created = new JSONObject(read(mf)).getLong("created"); } catch (Exception e) {}
        }
        int count = 0;
        JSONArray sa = new JSONArray();
        for (Stroke s : strokes) {
            JSONObject so = new JSONObject();
            so.put("c", s.color);
            so.put("sw", s.width);
            JSONArray p = new JSONArray();
            for (float v : s.pts) p.put((double) v);
            so.put("p", p);
            sa.put(so);
            count += s.pts.size() / 2;
        }
        JSONObject meta = new JSONObject();
        meta.put("name", name);
        meta.put("created", created);
        meta.put("modified", System.currentTimeMillis());
        meta.put("w", w);
        meta.put("h", h);
        meta.put("count", count);
        write(mf, meta.toString());
        write(new File(d, "strokes.json"), sa.toString());

        Bitmap b = Bitmap.createBitmap(Math.max(w, 1), Math.max(h, 1), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.WHITE);
        draw(cv, strokes, Integer.MAX_VALUE);
        FileOutputStream fo = new FileOutputStream(new File(d, "image.png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        b.recycle();
    }

    static Meta readMeta(File d) {
        try {
            JSONObject o = new JSONObject(read(new File(d, "meta.json")));
            Meta m = new Meta();
            m.id = d.getName();
            m.name = o.optString("name", "Sans titre");
            m.created = o.optLong("created");
            m.modified = o.optLong("modified");
            m.w = o.optInt("w");
            m.h = o.optInt("h");
            m.count = o.optInt("count");
            return m;
        } catch (Exception e) { return null; }
    }

    public static List<Meta> list(Context c) {
        ArrayList<Meta> out = new ArrayList<>();
        File[] ds = new File(c.getFilesDir(), "projects").listFiles();
        if (ds != null) for (File d : ds) {
            Meta m = readMeta(d);
            if (m != null) out.add(m);
        }
        Collections.sort(out, new Comparator<Meta>() {
            public int compare(Meta a, Meta b) { return Long.compare(b.modified, a.modified); }
        });
        return out;
    }

    public static Data load(Context c, String id) {
        try {
            File d = dir(c, id);
            Data data = new Data();
            Meta m = readMeta(d);
            if (m == null) return null;
            data.meta = m;
            JSONArray sa = new JSONArray(read(new File(d, "strokes.json")));
            for (int i = 0; i < sa.length(); i++) {
                JSONObject so = sa.getJSONObject(i);
                Stroke s = new Stroke();
                s.color = so.getInt("c");
                s.width = (float) so.getDouble("sw");
                JSONArray p = so.getJSONArray("p");
                for (int j = 0; j < p.length(); j++) s.pts.add((float) p.getDouble(j));
                data.strokes.add(s);
            }
            return data;
        } catch (Exception e) { return null; }
    }

    public static void delete(Context c, String id) {
        File d = new File(c.getFilesDir(), "projects/" + id);
        File[] fs = d.listFiles();
        if (fs != null) for (File f : fs) f.delete();
        d.delete();
    }
}
