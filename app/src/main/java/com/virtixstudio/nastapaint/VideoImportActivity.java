package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/** Import d'une vidéo (7 min max) : découpe rapide, extraction d'images, dessin auto optionnel. */
public class VideoImportActivity extends Activity {

    private static final int REQ_VIDEO = 41;
    private static final long MAX_MS = 7L * 60L * 1000L;
    private static final int[] RATES = {2, 4, 8, 12};
    private static final int MAX_FRAMES = 300;
    private static final int UNIT = 100;

    private float d;
    private ProjectStore store;
    private Project project;
    private MediaMetadataRetriever mmr;
    private long durMs;
    private int sCur;
    private int eCur;
    private int rateIdx = 1;
    private boolean autoDraw = true;
    private volatile boolean cancel;
    private boolean busy;

    private TextView info;
    private TextView range;
    private TextView est;
    private TextView status;
    private ProgressBar bar;
    private Uri video;
    private ImageView prevStart;
    private ImageView prevEnd;
    private SeekBar seekStart;
    private SeekBar seekEnd;
    private Button rateBtn;
    private Button autoBtn;
    private Button goBtn;

    private int p(int dp) {
        return (int) (dp * d);
    }

    private TextView text(String s, float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFF5F5F5);
        t.setTextSize(sp);
        if (bold) {
            t.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        t.setPadding(0, p(6), 0, p(2));
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF333333);
        g.setCornerRadius(p(10));
        b.setBackground(g);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams top() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = p(8);
        return lp;
    }

    private ImageView preview() {
        ImageView v = new ImageView(this);
        v.setBackgroundColor(0xFF222222);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return v;
    }

    private SeekBar.OnSeekBarChangeListener listener(final boolean startMoved) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (user) {
                    moved(startMoved, v);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                showPreviews();
            }
        };
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        store = new ProjectStore(this);
        project = store.load(getIntent().getStringExtra(AnimationActivity.EXTRA_KEY));
        if (project == null) {
            finish();
            return;
        }
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p(16), p(16), p(16), p(16));
        root.addView(text("Importer une vidéo (7 min max)", 20, true));
        info = text("Choisis une vidéo…", 14, false);
        root.addView(info);

        LinearLayout prev = new LinearLayout(this);
        prevStart = preview();
        prevEnd = preview();
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(0, p(120), 1f);
        pl.rightMargin = p(4);
        LinearLayout.LayoutParams pr = new LinearLayout.LayoutParams(0, p(120), 1f);
        pr.leftMargin = p(4);
        prev.addView(prevStart, pl);
        prev.addView(prevEnd, pr);
        root.addView(prev, top());

        root.addView(text("Début", 13, false));
        seekStart = new SeekBar(this);
        seekStart.setOnSeekBarChangeListener(listener(true));
        root.addView(seekStart);
        root.addView(text("Fin", 13, false));
        seekEnd = new SeekBar(this);
        seekEnd.setOnSeekBarChangeListener(listener(false));
        root.addView(seekEnd);
        range = text("", 15, true);
        root.addView(range);
        est = text("", 13, false);
        root.addView(est);

        rateBtn = button("", v -> {
            rateIdx = (rateIdx + 1) % RATES.length;
            refresh();
        });
        autoBtn = button("", v -> {
            autoDraw = !autoDraw;
            refresh();
        });
        goBtn = button("Importer les images", v -> start());
        root.addView(rateBtn, top());
        root.addView(autoBtn, top());
        root.addView(goBtn, top());
        root.addView(button("Choisir une autre vidéo", v -> pick()), top());
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setVisibility(View.GONE);
        root.addView(bar, top());
        status = text("", 13, false);
        root.addView(status);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.BLACK);
        sv.addView(root);
        setContentView(sv);
        refresh();
        pick();
    }

    private static void releaseQuiet(MediaMetadataRetriever m) {
        try {
            m.release();
        } catch (Exception ignore) {
        }
    }

    private void pick() {
        if (busy) {
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("video/*");
        startActivityForResult(i, REQ_VIDEO);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_VIDEO) {
            return;
        }
        if (res != RESULT_OK || data == null || data.getData() == null) {
            if (mmr == null) {
                finish();
            }
            return;
        }
        open(data.getData());
    }

    private void open(Uri uri) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        long dur;
        try {
            r.setDataSource(this, uri);
            String ds = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            dur = ds == null ? 0 : Long.parseLong(ds);
            if (dur < 500) {
                throw new IllegalArgumentException("durée");
            }
        } catch (Exception e) {
            try {
                r.release();
            } catch (Exception ignore) {
            }
            Toast.makeText(this, "Vidéo illisible", Toast.LENGTH_LONG).show();
            if (mmr == null) {
                finish();
            }
            return;
        }
        if (mmr != null) {
            releaseQuiet(mmr);
        }
        mmr = r;
        video = uri;
        durMs = dur;
        int steps = (int) (durMs / UNIT);
        seekStart.setMax(steps);
        seekEnd.setMax(steps);
        sCur = 0;
        eCur = (int) Math.min(steps, MAX_MS / UNIT);
        info.setText("Durée : " + fmt(durMs)
                + (durMs > MAX_MS ? "  (plus de 7 min : déplace les curseurs, 7 min max)" : ""));
        sync();
        showPreviews();
    }

    private void moved(boolean startMoved, int v) {
        int max = (int) (MAX_MS / UNIT);
        if (startMoved) {
            sCur = Math.min(v, eCur - 1);
            if (eCur - sCur > max) {
                eCur = sCur + max;
            }
        } else {
            eCur = Math.max(v, sCur + 1);
            if (eCur - sCur > max) {
                sCur = eCur - max;
            }
        }
        sync();
    }

    private void sync() {
        seekStart.setProgress(sCur);
        seekEnd.setProgress(eCur);
        refresh();
    }

    private int framesFor() {
        double sec = (eCur - sCur) * UNIT / 1000.0;
        return (int) Math.max(1, Math.min(MAX_FRAMES, Math.round(sec * RATES[rateIdx])));
    }

    private void refresh() {
        long s = (long) sCur * UNIT;
        long e = (long) eCur * UNIT;
        range.setText(fmt(s) + " → " + fmt(e) + "   (" + ((e - s) / 1000) + " s)");
        rateBtn.setText("Images par seconde : " + RATES[rateIdx]);
        autoBtn.setText("Dessin auto des images : " + (autoDraw ? "OUI" : "NON"));
        double sec = (e - s) / 1000.0;
        est.setText(framesFor() + " images"
                + (sec * RATES[rateIdx] > MAX_FRAMES ? " (plafond " + MAX_FRAMES + ")" : "")
                + (autoDraw ? " · compte ~2 s de calcul par image" : ""));
    }

    private void showPreviews() {
        if (mmr == null || busy) {
            return;
        }
        show(prevStart, (long) sCur * UNIT);
        show(prevEnd, Math.max(0, Math.min((long) eCur * UNIT, durMs - 1)));
    }

    private void show(ImageView v, long ms) {
        try {
            Bitmap b = mmr.getFrameAtTime(ms * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (b != null) {
                v.setImageBitmap(b);
            }
        } catch (Exception | OutOfMemoryError ignored) {
            // Aperçu indisponible : on garde l'ancien.
        }
    }

    private static String fmt(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private static void drawLines(Canvas c, float[] pts, Paint pen) {
        Path path = new Path();
        boolean open = false;
        for (int k = 0; k + 1 < pts.length; k += 2) {
            float x = pts[k];
            float y = pts[k + 1];
            if (Float.isNaN(x)) {
                if (open) {
                    c.drawPath(path, pen);
                    path.reset();
                    open = false;
                }
                continue;
            }
            if (!open) {
                path.moveTo(x, y);
                open = true;
            } else {
                path.lineTo(x, y);
            }
        }
        if (open) {
            c.drawPath(path, pen);
        }
    }

    private void start() {
        if (busy || mmr == null) {
            return;
        }
        busy = true;
        cancel = false;
        goBtn.setEnabled(false);
        final long s = (long) sCur * UNIT;
        final long e = (long) eCur * UNIT;
        final int n = framesFor();
        final boolean auto = autoDraw;
        final Uri uri = video;
        bar.setMax(n);
        bar.setProgress(0);
        bar.setVisibility(View.VISIBLE);
        status.setText("Préparation…");
        new Thread(() -> {
            String msg;
            int done = 0;
            try {
                int pw = project.width;
                int ph = project.height;
                boolean blank = project.pageCount == 1 && !store.pageFile(project, 0).exists();
                int first = blank ? 0 : project.pageCount;
                double step = (e - s) / (double) n;
                int workers = Math.max(1, Math.min(auto ? 2 : 4, Runtime.getRuntime().availableProcessors()));
                final AtomicInteger next = new AtomicInteger();
                final AtomicInteger count = new AtomicInteger();
                final boolean[] ok = new boolean[n];
                final Throwable[] error = new Throwable[1];
                final FrameFeed feed = new FrameFeed(this, uri, s, step, n,
                        Math.min(pw, 1280), Math.min(ph, 1280), () -> cancel);
                feed.start();
                Thread[] pool = new Thread[workers];
                for (int k = 0; k < workers; k++) {
                    pool[k] = new Thread(() -> {
                        MediaMetadataRetriever r = new MediaMetadataRetriever();
                        try {
                            r.setDataSource(this, uri);
                            Bitmap page = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
                            Canvas c = new Canvas(page);
                            Paint fit = new Paint(Paint.FILTER_BITMAP_FLAG);
                            Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
                            pen.setStyle(Paint.Style.STROKE);
                            pen.setStrokeCap(Paint.Cap.ROUND);
                            pen.setStrokeJoin(Paint.Join.ROUND);
                            pen.setColor(Color.BLACK);
                            pen.setStrokeWidth(Math.max(1.5f, Math.min(pw, ph) / 450f));
                            int i;
                            FrameFeed.Item it;
                            while (!cancel && error[0] == null && (it = feed.next()) != null) {
                                i = it.index;
                                c.drawColor(Color.WHITE);
                                Bitmap fr = it.bitmap;
                                if (fr != null) {
                                    float sc = Math.min((float) pw / fr.getWidth(), (float) ph / fr.getHeight());
                                    float w = fr.getWidth() * sc;
                                    float h = fr.getHeight() * sc;
                                    float l = (pw - w) / 2f;
                                    float t = (ph - h) / 2f;
                                    c.drawBitmap(fr, null, new RectF(l, t, l + w, t + h), fit);
                                    fr.recycle();
                                    if (auto) {
                                        float[] pts = AutoTracer.trace(page, pw, ph);
                                        c.drawColor(Color.WHITE);
                                        drawLines(c, pts, pen);
                                    }
                                }
                                store.writePage(project, first + i, page);
                                ok[i] = true;
                                final int dn = count.incrementAndGet();
                                runOnUiThread(() -> {
                                    bar.setProgress(Math.max(bar.getProgress(), dn));
                                    status.setText(bar.getProgress() * 100 / n + " %  (" + bar.getProgress() + " / " + n + ")");
                                });
                            }
                            page.recycle();
                        } catch (Throwable ex) {
                            error[0] = ex;
                        } finally {
                            releaseQuiet(r);
                        }
                    });
                    pool[k].start();
                }
                for (Thread t : pool) {
                    t.join();
                }
                feed.close();
                while (done < n && ok[done]) {
                    done++;
                }
                if (done == 0 && error[0] != null) {
                    throw error[0];
                }
                if (done > 0) {
                    project.pageCount = first + done;
                    project.ensureHolds();
                    if (blank) {
                        project.fps = Math.max(1, Math.min(60,
                                Math.round(done / ((e - s) / 1000f))));
                    }
                    project.currentPage = first;
                    store.save(project);
                }
                msg = done + " images importées" + (cancel ? " (arrêt)" : "");
            } catch (IOException ex) {
                msg = "Enregistrement impossible";
            } catch (OutOfMemoryError ex) {
                msg = "Mémoire insuffisante";
            } catch (Throwable ex) {
                msg = "Échec de l'import";
            }
            final String m = msg;
            runOnUiThread(() -> {
                busy = false;
                Toast.makeText(this, m, Toast.LENGTH_LONG).show();
                finish();
            });
        }).start();
    }

    @Override
    public void onBackPressed() {
        if (busy) {
            cancel = true;
            Toast.makeText(this, "Arrêt en cours…", Toast.LENGTH_SHORT).show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mmr != null && !busy) {
            releaseQuiet(mmr);
        }
    }
}
