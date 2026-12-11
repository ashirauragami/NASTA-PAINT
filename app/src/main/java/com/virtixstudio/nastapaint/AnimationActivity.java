package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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

/** Écran d'animation : lecture, images, vitesse et export GIF. Une image = une page du projet. */
public class AnimationActivity extends Activity {

    public static final String EXTRA_KEY = "project_key";
    private static final int RED = 0xFFF5F5F5;
    private static final int BLACK = 0xFF000000;

    private ProjectStore store;
    private Project project;
    private AnimationView view;
    private AnimTimeline tlCur;
    private CellStore csCur;
    private TextView info;
    private android.widget.ImageButton btnPlay;
    private float d = 1f;
    private boolean exporting = false;

    private LinearLayout thumbs;
    private android.widget.HorizontalScrollView thumbScroll;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        store = new ProjectStore(this);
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

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setPadding((int) (8 * d), (int) (4 * d), (int) (8 * d), 0);
        header.addView(btn("←", false, v -> finish()));
        TextView title = new TextView(this);
        title.setText(project.title);
        title.setTextColor(RED);
        title.setTextSize(20);
        title.setPadding((int) (8 * d), (int) (4 * d), (int) (16 * d), (int) (4 * d));
        header.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(btn("Vidéo", false, v -> startActivity(new Intent(this, VideoImportActivity.class).putExtra(EXTRA_KEY, project.key()))));
        root.addView(header);

        view = new AnimationView(this);
        root.addView(view, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        view.setListener(i -> {
            updateInfo();
            if (!view.isPlaying()) {
                audioStop();
            } else if (i == 0) {
                audioPlay(0);
            }
        });
        view.audioHook = new AnimationView.AudioHook() {
            @Override
            public void onPlay(long posMs) {
                audioPlay(posMs);
            }

            @Override
            public void onStop() {
                audioStop();
            }
        };

        info = new TextView(this);
        info.setTextColor(0xFFDDDDDD);
        info.setTextSize(12);
        info.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), 0);

        thumbs = new LinearLayout(this);
        thumbs.setOrientation(LinearLayout.HORIZONTAL);
        thumbs.setGravity(android.view.Gravity.CENTER_VERTICAL);
        thumbScroll = new android.widget.HorizontalScrollView(this);
        thumbScroll.setHorizontalScrollBarEnabled(false);
        thumbScroll.addView(thumbs);

        btnPlay = ib(R.drawable.ic_art_play, true, v -> {
            if (view.isPlaying()) {
                view.stop();
            } else {
                view.play();
            }
            updateInfo();
        });

        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setBackgroundColor(0xFF595959);
        strip.addView(info);
        LinearLayout line = new LinearLayout(this);
        line.setGravity(android.view.Gravity.CENTER_VERTICAL);
        line.setPadding((int) (6 * d), (int) (4 * d), (int) (6 * d), (int) (8 * d));
        line.addView(thumbScroll, new LinearLayout.LayoutParams(0, (int) (76 * d), 1f));
        View[] bs = {
                ib(R.drawable.ic_art_edit, false, v -> draw()),
                ib(R.drawable.ic_add, true, v -> addFrame()),
                btnPlay,
                ib(R.drawable.ic_art_menu, false, v -> menu())
        };
        for (View bv : bs) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (44 * d), (int) (44 * d));
            lp.leftMargin = (int) (6 * d);
            line.addView(bv, lp);
        }
        strip.addView(line);
        root.addView(strip, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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
        audioStop();
        super.onPause();
        if (view != null) {
            view.stop();
        }
    }

    private void refreshThumbs() {
        thumbs.removeAllViews();
        int sz = (int) (64 * d);
        for (int i = 0; i < project.pageCount; i++) {
            final int idx = i;
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            iv.setPadding((int) (2 * d), (int) (2 * d), (int) (2 * d), (int) (2 * d));
            File f = store.pageFile(project, i);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / (sz * 2));
            o.inJustDecodeBounds = false;
            Bitmap bm = BitmapFactory.decodeFile(f.getPath(), o);
            if (bm != null) {
                iv.setImageBitmap(bm);
            }
            iv.setOnClickListener(v -> {
                if (view.getCurrent() == idx) {
                    draw();
                } else {
                    view.setCurrent(idx);
                    updateInfo();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            lp.rightMargin = (int) (6 * d);
            thumbs.addView(iv, lp);
        }
        highlightThumbs(view.getCurrent());
    }

    private void highlightThumbs(int cur) {
        if (thumbs == null) {
            return;
        }
        for (int i = 0; i < thumbs.getChildCount(); i++) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.WHITE);
            g.setCornerRadius(6 * d);
            g.setStroke((int) (2 * d), i == cur ? 0xFF3D8BFD : 0x00000000);
            thumbs.getChildAt(i).setBackground(g);
        }
        final View c = thumbs.getChildAt(cur);
        if (c != null) {
            thumbScroll.post(() -> thumbScroll.smoothScrollTo(Math.max(0, c.getLeft() - (int) (40 * d)), 0));
        }
    }

    private void animSettings() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Paramètres d'animation")
                .setItems(new String[]{
                        "Vitesse de lecture : " + fps() + " images/s",
                        "Durée de l'image… (tenue " + project.holdAt(view.getCurrent()) + ")"
                }, (dlg, which) -> {
                    if (which == 0) {
                        nextFps();
                    } else {
                        chooseHold();
                    }
                })
                .show();
    }

    private void menu() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Animation")
                .setItems(new String[]{
                        "Paramètres d'animation",
                        (project.audio == null || project.audio.isEmpty() ? "Ajouter une piste audio" : "Retirer la piste audio"),
                        "— Manipuler l'image —",
                        "Dupliquer l'image",
                        "Supprimer l'image",
                        "Déplacer à gauche",
                        "Déplacer à droite",
                        "Exporter en GIF",
                        "Exporter en MP4"
                }, (dlg, which) -> {
                    switch (which) {
                        case 0:
                            animSettings();
                            break;
                        case 1:
                            audioMenu();
                            break;
                        case 3:
                            duplicateFrame();
                            break;
                        case 4:
                            deleteFrame();
                            break;
                        case 5:
                            moveFrame(-1);
                            break;
                        case 6:
                            moveFrame(1);
                            break;
                        case 7:
                            exportGif();
                            break;
                        case 8:
                            exportMp4();
                            break;
                        default:
                            break;
                    }
                })
                .show();
    }

    private int fps() {
        return Math.max(1, project.fps);
    }

    private void rebuild(int keep) {
        Project fresh = store.load(project.key());
        if (fresh != null) {
            project = fresh;
        }
        project.ensureHolds();
        AnimTimeline tl = new AnimTimeline();
        tl.fps = fps();
        AnimTimeline.Track trk = tl.addTrack("Calque 1");
        int tick = 0;
        for (int i = 0; i < project.pageCount; i++) {
            int hd = project.holdAt(i);
            trk.cells.add(new AnimTimeline.Cell(store.pageFile(project, i).getName(), tick, hd));
            tick += hd;
        }
        tl.length = Math.max(1, tick);
        tlCur = tl;
        csCur = new CellStore(store.projectDir(project));
        view.setTimeline(tl, csCur, store.projectDir(project), project.width, project.height);
        view.setCurrent(Math.max(0, Math.min(keep, project.pageCount - 1)));
        updateInfo();
        refreshThumbs();
    }

    private void updateInfo() {
        int i = view.getCurrent();
        info.setText((i + 1) + "/" + project.pageCount);
        highlightThumbs(i);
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
        // Réutilise l'atelier déjà ouvert plutôt que d'empiler une instance périmée.
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }

    private void addFrame() {
        view.stop();
        project.pageCount++;
        project.ensureHolds();
        project.currentPage = project.pageCount - 1;
        try {
            store.save(project);
        } catch (IOException e) {
            project.pageCount--;
            project.ensureHolds();
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
            return;
        }
        rebuild(project.pageCount - 1);
    }

    private void duplicateFrame() {
        final int index = view.getCurrent();
        view.stop();
        try {
            store.duplicatePage(project, index);
        } catch (IOException e) {
            Toast.makeText(this, "Duplication impossible", Toast.LENGTH_LONG).show();
            return;
        }
        int[] old = project.holds == null ? new int[0] : project.holds;
        project.pageCount++;
        int[] holds = new int[project.pageCount];
        for (int i = 0; i < holds.length; i++) {
            if (i <= index) {
                holds[i] = i < old.length ? Math.max(1, old[i]) : 1;
            } else if (i == index + 1) {
                holds[i] = index < old.length ? Math.max(1, old[index]) : 1;
            } else {
                holds[i] = (i - 1) < old.length ? Math.max(1, old[i - 1]) : 1;
            }
        }
        project.holds = holds;
        project.currentPage = index + 1;
        try {
            store.save(project);
        } catch (IOException e) {
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
        }
        rebuild(index + 1);
    }

    private void deleteFrame() {
        final int index = view.getCurrent();
        if (project.pageCount <= 1) {
            Toast.makeText(this, "Une animation garde au moins une image.", Toast.LENGTH_LONG).show();
            return;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("Supprimer l'image " + (index + 1) + " ?")
                .setMessage("L'image et ses calques seront supprimés définitivement.")
                .setPositiveButton("Supprimer", (dlg, w) -> deleteFrameNow(index))
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void deleteFrameNow(int index) {
        view.stop();
        try {
            store.deletePage(project, index);
        } catch (IOException e) {
            Toast.makeText(this, "Suppression impossible", Toast.LENGTH_LONG).show();
            return;
        }
        int[] old = project.holds == null ? new int[0] : project.holds;
        project.pageCount--;
        int[] holds = new int[project.pageCount];
        for (int i = 0; i < holds.length; i++) {
            int from = i < index ? i : i + 1;
            holds[i] = from < old.length ? Math.max(1, old[from]) : 1;
        }
        project.holds = holds;
        project.currentPage = Math.min(index, project.pageCount - 1);
        try {
            store.save(project);
        } catch (IOException e) {
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
        }
        rebuild(project.currentPage);
    }

    private void moveFrame(int delta) {
        final int from = view.getCurrent();
        final int to = from + delta;
        if (to < 0 || to >= project.pageCount) {
            Toast.makeText(this, "L'image est déjà au bord.", Toast.LENGTH_SHORT).show();
            return;
        }
        view.stop();
        try {
            store.swapPages(project, from, to);
        } catch (IOException e) {
            Toast.makeText(this, "Déplacement impossible", Toast.LENGTH_LONG).show();
            return;
        }
        project.ensureHolds();
        int hold = project.holds[from];
        project.holds[from] = project.holds[to];
        project.holds[to] = hold;
        project.currentPage = to;
        try {
            store.save(project);
        } catch (IOException e) {
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
        }
        rebuild(to);
    }

    private void chooseHold() {
        final int index = view.getCurrent();
        project.ensureHolds();
        final String[] choices = {"1 image", "2 images", "3 images", "4 images", "5 images", "6 images"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("Durée de l'image " + (index + 1))
                .setItems(choices, (dlg, which) -> {
                    project.holds[index] = which + 1;
                    try {
                        store.save(project);
                    } catch (IOException e) {
                        Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
                    }
                    rebuild(index);
                })
                .show();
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
        project.fps = nf;
        try {
            store.save(project);
        } catch (IOException e) {
            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
        }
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
                        int tk = 0;
                        for (int q = 0; q < i; q++) {
                            tk += p.holdAt(q);
                        }
                        Bitmap src = csCur.compose(tlCur, tk, w, h);
                        c.drawColor(Color.WHITE);
                        if (src != null) {
                            try {
                                c.drawBitmap(src, null, new Rect(0, 0, w, h), null);
                            } finally {
                                // FrameStore.load décode une image neuve : on la libère tout de suite.
                                src.recycle();
                            }
                        }
                        frame.getPixels(px, 0, w, 0, 0, w, h);
                        enc.addFrame(px, GifEncoder.delayCs(p.holdAt(i), fps));
                    }
                    enc.finish();
                    frame.recycle();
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

    private void exportMp4() {
        if (exporting) {
            return;
        }
        exporting = true;
        view.stop();
        updateInfo();
        final Project p = project;
        final int fps = fps();
        final int n = p.pageCount;
        Toast.makeText(this, "Export MP4 en cours…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String msg;
            File tmp = new File(getCacheDir(), "anim_export.mp4");
            Mp4Encoder enc = null;
            try {
                int w = p.width;
                int h = p.height;
                int[] sz = Mp4Encoder.contentSize(w, h, Math.min(Math.min(w, h), 720));
                int cw = sz[0];
                int ch = sz[1];
                if (!Mp4Encoder.supported(cw, ch)) {
                    msg = "MP4 non pris en charge sur ce téléphone";
                } else {
                    enc = new Mp4Encoder(tmp, cw, ch);
                    Bitmap frame = Bitmap.createBitmap(enc.vw, enc.vh, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(frame);
                    int tk = 0;
                    for (int i = 0; i < n; i++) {
                        Bitmap src = csCur.compose(tlCur, tk, w, h);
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
                    File au = audioFile();
                    if (au != null) {
                        File mixed = new File(getCacheDir(), "anim_export_audio.mp4");
                        if (AudioMux.mux(tmp, au, mixed)) {
                            outF = mixed;
                        } else {
                            noAudio = true;
                        }
                    }
                    msg = SaveHelper.saveVideo(this, outF, p.folder)
                            ? (noAudio ? "MP4 enregistré sans audio (utilise un fichier m4a ou aac)" : "MP4 enregistré dans la galerie") : "Échec de l'enregistrement du MP4";
                }
            } catch (Exception | OutOfMemoryError e) {
                msg = "Échec de l'export MP4";
            } finally {
                if (enc != null) {
                    enc.release();
                }
                tmp.delete();
                new File(getCacheDir(), "anim_export_audio.mp4").delete();
            }
            final String m = msg;
            runOnUiThread(() -> {
                exporting = false;
                Toast.makeText(this, m, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private static final int REQ_AUDIO = 7301;
    private android.media.MediaPlayer mp;

    private File audioFile() {
        if (project.audio == null || project.audio.isEmpty()) {
            return null;
        }
        File f = new File(store.projectDir(project), project.audio);
        return f.exists() ? f : null;
    }

    private void audioPlay(long posMs) {
        audioStop();
        File f = audioFile();
        if (f == null) {
            return;
        }
        try {
            mp = new android.media.MediaPlayer();
            mp.setDataSource(f.getPath());
            mp.prepare();
            if (posMs >= mp.getDuration()) {
                audioStop();
                return;
            }
            mp.seekTo((int) posMs);
            mp.start();
        } catch (Exception e) {
            audioStop();
        }
    }

    private void audioStop() {
        if (mp != null) {
            try {
                mp.stop();
            } catch (Exception ignore) {
            }
            mp.release();
            mp = null;
        }
    }

    private void audioMenu() {
        if (audioFile() != null) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Piste audio")
                    .setMessage("Retirer la piste audio de cette animation ?")
                    .setPositiveButton("Retirer", (dlg, w) -> {
                        File f = audioFile();
                        project.audio = "";
                        if (f != null) {
                            f.delete();
                        }
                        try {
                            store.save(project);
                        } catch (IOException e) {
                            Toast.makeText(this, "Enregistrement impossible", Toast.LENGTH_LONG).show();
                            return;
                        }
                        Toast.makeText(this, "Piste audio retirée", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Annuler", null)
                    .show();
            return;
        }
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("audio/*");
        startActivityForResult(pick, REQ_AUDIO);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_AUDIO || res != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        final android.net.Uri uri = data.getData();
        final Project p = project;
        new Thread(() -> {
            String msg;
            try {
                String type = getContentResolver().getType(uri);
                String ext = type == null ? null
                        : android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(type);
                String name = "audio." + (ext == null ? "m4a" : ext);
                File dest = new File(store.projectDir(p), name);
                try (java.io.InputStream in = getContentResolver().openInputStream(uri);
                     FileOutputStream out = new FileOutputStream(dest)) {
                    if (in == null) {
                        throw new IOException("lecture impossible");
                    }
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                }
                p.audio = name;
                store.save(p);
                msg = "Piste audio ajoutée";
            } catch (Exception e) {
                msg = "Impossible d'ajouter l'audio";
            }
            final String m = msg;
            runOnUiThread(() -> Toast.makeText(this, m, Toast.LENGTH_SHORT).show());
        }).start();
    }
}
