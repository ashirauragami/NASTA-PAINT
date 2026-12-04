package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;

/** Écran d'animation : lecture, images, vitesse et export GIF. Une image = une page du projet. */
public class AnimationActivity extends Activity {

    public static final String EXTRA_KEY = "project_key";
    private static final int RED = 0xFFF5F5F5;
    private static final int BLACK = 0xFF000000;

    private ProjectStore store;
    private Project project;
    private AnimationView view;
    private TextView info;
    private android.widget.ImageButton btnPlay;
    private SharedPreferences prefs;
    private float d = 1f;
    private boolean exporting = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        store = new ProjectStore(this);
        prefs = getSharedPreferences("anim", MODE_PRIVATE);
        project = store.load(getIntent().getStringExtra(EXTRA_KEY));
        if (project == null) {
            finish();
            return;
        }
        getWindow().setStatusBarColor(BLACK);
        getWindow().setNavigationBarColor(BLACK);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BLACK);
        root.setPadding(0, (int) (8 * d), 0, (int) (8 * d));

        TextView title = new TextView(this);
        title.setText(project.title);
        title.setTextColor(RED);
        title.setTextSize(20);
        title.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
        root.addView(title);

        view = new AnimationView(this);
        root.addView(view, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        view.setListener(i -> updateInfo());

        info = new TextView(this);
        info.setTextColor(RED);
        info.setTextSize(14);
        info.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), (int) (4 * d));
        root.addView(info);

        btnPlay = ib(R.drawable.ic_art_play, true, v -> {
            if (view.isPlaying()) {
                view.stop();
            } else {
                view.play();
            }
            updateInfo();
        });
        root.addView(row(btnPlay, ib(R.drawable.ic_add, true, v -> addFrame()), ib(R.drawable.ic_art_edit, false, v -> draw()),
                ib(R.drawable.ic_art_menu, false, v -> new android.app.AlertDialog.Builder(this).setItems(new String[]{"Vitesse", "Export GIF"}, (d, i) -> { if (i == 0) nextFps(); else exportGif(); }).show())));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (view != null) {
            rebuild(view.getCurrent());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (view != null) {
            view.stop();
        }
    }

    private String fpsKey() {
        return "fps_" + project.key();
    }

    private int fps() {
        return prefs.getInt(fpsKey(), AnimationFormat.DEFAULT_FPS);
    }

    private void rebuild(int keep) {
        Project fresh = store.load(project.key());
        if (fresh != null) {
            project = fresh;
        }
        AnimationClip clip = new AnimationClip();
        clip.fps = fps();
        for (int i = 0; i < project.pageCount; i++) {
            clip.add(String.format(Locale.US, "page_%04d.png", i + 1));
        }
        view.setClip(clip, store.projectDir(project));
        view.setCurrent(Math.max(0, Math.min(keep, project.pageCount - 1)));
        updateInfo();
    }

    private void updateInfo() {
        info.setText("Image " + (view.getCurrent() + 1) + " / " + project.pageCount
                + "   ·   " + fps() + " images/s");
        btnPlay.setImageResource(view.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_art_play);
    }

    private void draw() {
        view.stop();
        project.currentPage = view.getCurrent();
        try {
            store.save(project);
        } catch (IOException e) {
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
            return;
        }
        Intent i = new Intent(this, WorkspaceActivity.class);
        i.putExtra(WorkspaceActivity.EXTRA_KEY, project.key());
        startActivity(i);
    }

    private void addFrame() {
        view.stop();
        project.pageCount++;
        try {
            store.save(project);
        } catch (IOException e) {
            project.pageCount--;
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
            return;
        }
        rebuild(project.pageCount - 1);
    }

    private void nextFps() {
        int[] ch = AnimationFormat.FPS_CHOICES;
        int cur = fps();
        int idx = 0;
        for (int i = 0; i < ch.length; i++) {
            if (ch[i] == cur) {
                idx = i;
            }
        }
        int nf = ch[(idx + 1) % ch.length];
        prefs.edit().putInt(fpsKey(), nf).apply();
        view.stop();
        view.getClip().fps = nf;
        updateInfo();
    }

    private void exportGif() {
        if (exporting) {
            return;
        }
        exporting = true;
        view.stop();
        updateInfo();
        final Project p = project;
        final int fps = fps();
        final int n = p.pageCount;
        Toast.makeText(this, "Export du GIF en cours…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String msg;
            try {
                File dir = getExternalFilesDir(null);
                if (dir == null) {
                    dir = getFilesDir();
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
                    for (int i = 0; i < n; i++) {
                        Bitmap src = FrameStore.load(store.pageFile(p, i));
                        c.drawColor(Color.WHITE);
                        if (src != null) {
                            c.drawBitmap(src, null, new Rect(0, 0, w, h), null);
                        }
                        frame.getPixels(px, 0, w, 0, 0, w, h);
                        enc.addFrame(px, GifEncoder.delayCs(1, fps));
                    }
                    enc.finish();
                } finally {
                    os.close();
                }
                msg = "GIF enregistré : " + out.getAbsolutePath();
            } catch (Exception | OutOfMemoryError e) {
                msg = "Échec de l'export du GIF";
            }
            final String m = msg;
            runOnUiThread(() -> {
                exporting = false;
                Toast.makeText(this, m, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private Button btn(String text, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(primary ? BLACK : RED);
        GradientDrawable g = new GradientDrawable();
        g.setColor(primary ? RED : BLACK);
        g.setStroke((int) d, 0x3DFFFFFF);
        g.setCornerRadius(24 * d);
        b.setBackground(g);
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                text.length() == 1 ? (int) (48 * d) : 0, (int) (48 * d), text.length() == 1 ? 0f : 1f);
        lp.setMargins((int) (4 * d), 0, (int) (4 * d), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private android.widget.ImageButton ib(int icon, boolean primary, View.OnClickListener l) {
        android.widget.ImageButton b = new android.widget.ImageButton(this);
        b.setImageResource(icon);
        b.setColorFilter(primary ? BLACK : RED);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(primary ? RED : BLACK);
        g.setStroke((int) d, 0x3DFFFFFF);
        b.setBackground(g);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (52 * d), (int) (52 * d));
        lp.setMargins((int) (10 * d), 0, (int) (10 * d), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout row(View... bs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(android.view.Gravity.CENTER);
        r.setPadding((int) (8 * d), (int) (4 * d), (int) (8 * d), (int) (4 * d));
        for (View x : bs) {
            r.addView(x);
        }
        return r;
    }
}
