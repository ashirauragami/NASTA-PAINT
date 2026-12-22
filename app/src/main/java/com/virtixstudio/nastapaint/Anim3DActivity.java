package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Animation 3D : mannequin articulé, images clés, lecture en boucle. */
public class Anim3DActivity extends Activity {
    static final int NP = 18;
    static final String[] NOMS_PARAM = {"Hauteur", "Rotation", "Avant / arrière", "Tour",
            "Avant / arrière", "Tour", "Avant / arrière", "Écarter", "Coude",
            "Avant / arrière", "Écarter", "Coude", "Avant / arrière", "Écarter", "Genou",
            "Avant / arrière", "Écarter", "Genou"};
    static final int[] PMIN = {-30, -45, -45, -60, -45, -80, -90, -20, 0, -90, -20, 0, -45, -20, 0, -45, -20, 0};
    static final int[] PMAX = {30, 45, 60, 60, 45, 80, 180, 150, 145, 180, 150, 145, 120, 60, 150, 120, 60, 150};
    static final String[] GROUPES = {"Bassin", "Torse", "Tête", "Bras G", "Bras D", "Jambe G", "Jambe D"};
    static final int[][] GRP = {{0, 1}, {2, 3}, {4, 5}, {6, 7, 8}, {9, 10, 11}, {12, 13, 14}, {15, 16, 17}};
    static final float[] VITESSES = {1.5f, 3f, 6f};
    static final String[] VNOMS = {"Lent", "Normal", "Rapide"};
    static final float[][] WALK = {
            {-0.04f, 6, 3, -6, 0, 0, -25, 5, 10, 25, 5, 20, 25, 0, 5, -20, 0, 15},
            {0.04f, 0, 3, 0, 0, 0, -5, 5, 15, 5, 5, 15, 0, 0, 5, 15, 0, 55},
            {-0.04f, -6, 3, 6, 0, 0, 25, 5, 20, -25, 5, 10, -20, 0, 15, 25, 0, 5},
            {0.04f, 0, 3, 0, 0, 0, 5, 5, 15, -5, 5, 15, 15, 0, 55, 0, 0, 5}};

    /** Rendu OpenGL ES 2 du mannequin (boîtes et sphère, ombrage doux). */
    static final class Rend3 implements GLSurfaceView.Renderer {
        volatile float yaw = -20f, pitch = 12f, dist = 6f;
        volatile float[] pose = new float[NP];
        private int prog, aPos, aNor, uMvp, uRot, uColor, boxN, sphN;
        private FloatBuffer boxB, sphB;
        private final float[] proj = new float[16], view = new float[16], rot = new float[16];
        private final float[] vr = new float[16], m1 = new float[16], m2 = new float[16];
        private final float[] mvp = new float[16], nm = new float[16];

        private static final String VS = "uniform mat4 uMvp; uniform mat4 uRot; attribute vec3 aPos; attribute vec3 aNor; varying float vL;"
                + "void main(){ vec3 n = normalize((uRot * vec4(aNor, 0.0)).xyz); if (n.z < 0.0) n = -n;"
                + " float l = max(dot(n, normalize(vec3(0.35, 0.75, 0.55))), 0.0); vL = 0.30 + 0.70 * l;"
                + " gl_Position = uMvp * vec4(aPos, 1.0); }";
        private static final String FS = "precision mediump float; uniform vec4 uColor; varying float vL;"
                + "void main(){ gl_FragColor = vec4(uColor.rgb * vL, 1.0); }";

        private int shader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            return s;
        }

        private static float[] sp(int i, int j, int la, int lo) {
            double th = Math.PI * i / la, ph = 2 * Math.PI * j / lo;
            float x = (float) (Math.sin(th) * Math.cos(ph));
            float y = (float) Math.cos(th);
            float z = (float) (Math.sin(th) * Math.sin(ph));
            return new float[]{x, y, z, x, y, z};
        }

        @Override
        public void onSurfaceCreated(GL10 g, EGLConfig c) {
            GLES20.glClearColor(0.043f, 0.043f, 0.047f, 1f);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            prog = GLES20.glCreateProgram();
            GLES20.glAttachShader(prog, shader(GLES20.GL_VERTEX_SHADER, VS));
            GLES20.glAttachShader(prog, shader(GLES20.GL_FRAGMENT_SHADER, FS));
            GLES20.glLinkProgram(prog);
            aPos = GLES20.glGetAttribLocation(prog, "aPos");
            aNor = GLES20.glGetAttribLocation(prog, "aNor");
            uMvp = GLES20.glGetUniformLocation(prog, "uMvp");
            uRot = GLES20.glGetUniformLocation(prog, "uRot");
            uColor = GLES20.glGetUniformLocation(prog, "uColor");
            Model3DActivity.Mesh b = new Model3DActivity.Mesh();
            b.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f);
            boxB = b.buffer();
            boxN = b.n / 6;
            Model3DActivity.Mesh s = new Model3DActivity.Mesh();
            int la = 10, lo = 18;
            for (int i = 0; i < la; i++) {
                for (int j = 0; j < lo; j++) {
                    s.qv(sp(i, j, la, lo), sp(i, j + 1, la, lo), sp(i + 1, j + 1, la, lo), sp(i + 1, j, la, lo));
                }
            }
            sphB = s.buffer();
            sphN = s.n / 6;
        }

        @Override
        public void onSurfaceChanged(GL10 g, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            Matrix.perspectiveM(proj, 0, 40f, (float) w / Math.max(1, h), 0.1f, 50f);
        }

        private void part(float[] hier, float cx, float cy, float cz, float sx, float sy, float sz,
                          boolean sphere, float shade) {
            System.arraycopy(hier, 0, m1, 0, 16);
            Matrix.translateM(m1, 0, cx, cy, cz);
            Matrix.scaleM(m1, 0, sx, sy, sz);
            Matrix.multiplyMM(m2, 0, vr, 0, m1, 0);
            Matrix.multiplyMM(mvp, 0, proj, 0, m2, 0);
            Matrix.multiplyMM(nm, 0, rot, 0, hier, 0);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(uRot, 1, false, nm, 0);
            GLES20.glUniform4f(uColor, 0.894f * shade, 0.878f * shade, 0.847f * shade, 1f);
            FloatBuffer b = sphere ? sphB : boxB;
            b.position(0);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, b);
            GLES20.glEnableVertexAttribArray(aPos);
            b.position(3);
            GLES20.glVertexAttribPointer(aNor, 3, GLES20.GL_FLOAT, false, 24, b);
            GLES20.glEnableVertexAttribArray(aNor);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sphere ? sphN : boxN);
        }

        private void arm(float[] torso, float s, float fwd, float side, float elbow) {
            float[] a = torso.clone();
            Matrix.translateM(a, 0, s * 0.33f, 0.55f, 0f);
            Matrix.rotateM(a, 0, -fwd, 1, 0, 0);
            Matrix.rotateM(a, 0, s * side, 0, 0, 1);
            part(a, 0f, -0.17f, 0f, 0.12f, 0.34f, 0.12f, false, 1f);
            Matrix.translateM(a, 0, 0f, -0.34f, 0f);
            Matrix.rotateM(a, 0, -elbow, 1, 0, 0);
            part(a, 0f, -0.16f, 0f, 0.10f, 0.32f, 0.10f, false, 1f);
            Matrix.translateM(a, 0, 0f, -0.32f, 0f);
            part(a, 0f, -0.06f, 0f, 0.09f, 0.12f, 0.05f, false, 0.82f);
        }

        private void leg(float[] pelvis, float s, float fwd, float side, float knee) {
            float[] l = pelvis.clone();
            Matrix.translateM(l, 0, s * 0.12f, -0.1f, 0f);
            Matrix.rotateM(l, 0, -fwd, 1, 0, 0);
            Matrix.rotateM(l, 0, s * side, 0, 0, 1);
            part(l, 0f, -0.25f, 0f, 0.17f, 0.5f, 0.17f, false, 1f);
            Matrix.translateM(l, 0, 0f, -0.5f, 0f);
            Matrix.rotateM(l, 0, knee, 1, 0, 0);
            part(l, 0f, -0.23f, 0f, 0.14f, 0.46f, 0.14f, false, 1f);
            Matrix.translateM(l, 0, 0f, -0.46f, 0f);
            part(l, 0f, -0.035f, 0.06f, 0.11f, 0.07f, 0.24f, false, 0.82f);
        }

        @Override
        public void onDrawFrame(GL10 g) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            Matrix.setLookAtM(view, 0, 0, 0, dist, 0, 0, 0, 0, 1, 0);
            Matrix.setIdentityM(rot, 0);
            Matrix.rotateM(rot, 0, pitch, 1, 0, 0);
            Matrix.rotateM(rot, 0, yaw, 0, 1, 0);
            Matrix.multiplyMM(vr, 0, view, 0, rot, 0);
            GLES20.glUseProgram(prog);
            float[] p = pose;

            float[] id = new float[16];
            Matrix.setIdentityM(id, 0);
            part(id, 0f, -1.11f, 0f, 2.6f, 0.02f, 2.6f, false, 0.45f);

            float[] h = new float[16];
            Matrix.setIdentityM(h, 0);
            Matrix.translateM(h, 0, 0f, p[0], 0f);
            Matrix.rotateM(h, 0, p[1], 0, 1, 0);
            part(h, 0f, 0f, 0f, 0.46f, 0.20f, 0.26f, false, 1f);

            float[] t = h.clone();
            Matrix.translateM(t, 0, 0f, 0.1f, 0f);
            Matrix.rotateM(t, 0, -p[2], 1, 0, 0);
            Matrix.rotateM(t, 0, p[3], 0, 1, 0);
            part(t, 0f, 0.31f, 0f, 0.5f, 0.62f, 0.28f, false, 1f);

            float[] hd = t.clone();
            Matrix.translateM(hd, 0, 0f, 0.62f, 0f);
            Matrix.rotateM(hd, 0, -p[4], 1, 0, 0);
            Matrix.rotateM(hd, 0, p[5], 0, 1, 0);
            part(hd, 0f, 0.17f, 0f, 0.15f, 0.18f, 0.16f, true, 1f);

            arm(t, 1f, p[6], p[7], p[8]);
            arm(t, -1f, p[9], p[10], p[11]);
            leg(h, 1f, p[12], p[13], p[14]);
            leg(h, -1f, p[15], p[16], p[17]);
        }
    }

    private GLSurfaceView gl;
    private Rend3 rd;
    private final List<float[]> keys = new ArrayList<>();
    private final List<TextView> grpChips = new ArrayList<>();
    private int cur = 0, grp = 0, vit = 1;
    private boolean playing = false;
    private float phase = 0f;
    private final Handler hd = new Handler(Looper.getMainLooper());
    private LinearLayout sliders;
    private TextView info, play;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!playing) {
                return;
            }
            int n = keys.size();
            phase += 0.04f * VITESSES[vit];
            while (phase >= n) {
                phase -= n;
            }
            rd.pose = interp(phase);
            gl.requestRender();
            hd.postDelayed(this, 40);
        }
    };

    private float[] interp(float ph) {
        int n = keys.size();
        if (n == 1) {
            return keys.get(0);
        }
        int i0 = ((int) Math.floor(ph)) % n;
        int i1 = (i0 + 1) % n;
        float f = ph - (float) Math.floor(ph);
        f = f * f * (3f - 2f * f);
        float[] a = keys.get(i0), b = keys.get(i1), r = new float[NP];
        for (int i = 0; i < NP; i++) {
            r[i] = a[i] + (b[i] - a[i]) * f;
        }
        return r;
    }

    private float[] neutral() {
        float[] p = new float[NP];
        p[7] = 8;
        p[10] = 8;
        return p;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getActionBar() != null) {
            getActionBar().hide();
        }
        keys.add(neutral());
        rd = new Rend3();
        rd.pose = keys.get(0);
        gl = new GLSurfaceView(this);
        gl.setEGLContextClientVersion(2);
        gl.setRenderer(rd);
        gl.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);

        final ScaleGestureDetector sg = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        rd.dist = Math.max(2.5f, Math.min(14f, rd.dist / d.getScaleFactor()));
                        gl.requestRender();
                        return true;
                    }
                });
        gl.setOnTouchListener(new View.OnTouchListener() {
            float lx, ly;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                sg.onTouchEvent(e);
                if (e.getPointerCount() == 1 && e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    rd.yaw += (e.getX() - lx) * 0.5f;
                    rd.pitch = Math.max(-89f, Math.min(89f, rd.pitch + (e.getY() - ly) * 0.5f));
                    gl.requestRender();
                }
                lx = e.getX();
                ly = e.getY();
                return true;
            }
        });

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);
        root.addView(gl, new FrameLayout.LayoutParams(-1, -1));

        TextView back = tv("‹", 30, Ui.TEXT);
        back.setPadding(dp(18), dp(8), dp(18), dp(8));
        back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, -2);
        blp.gravity = Gravity.TOP | Gravity.START;
        root.addView(back, blp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(0xE60B0B0C);
        bottom.setPadding(dp(16), dp(10), dp(16), dp(14));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout gr = new LinearLayout(this);
        gr.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < GROUPES.length; i++) {
            final int k = i;
            TextView c = tv(GROUPES[i], 13, Ui.TEXT);
            c.setGravity(Gravity.CENTER);
            c.setMinHeight(dp(38));
            c.setPadding(dp(14), 0, dp(14), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(6);
            c.setLayoutParams(lp);
            c.setOnClickListener(v -> {
                grp = k;
                showGroup();
            });
            grpChips.add(c);
            gr.addView(c);
        }
        hs.addView(gr);
        bottom.addView(hs);
        bottom.addView(rangee(btn("Mouvements", () -> mouvements()), btn("− Ampleur", () -> ampleur(0.8f)), btn("+ Ampleur", () -> ampleur(1.25f))));

        sliders = new LinearLayout(this);
        sliders.setOrientation(LinearLayout.VERTICAL);
        bottom.addView(sliders);

        info = tv("", 13, Ui.DIM);
        info.setPadding(0, dp(10), 0, 0);
        bottom.addView(info);

        play = btn("Lire", () -> {
            if (playing) {
                stop();
                rd.pose = keys.get(cur);
            } else {
                playing = true;
                phase = cur;
                play.setText("Pause");
                hd.post(tick);
            }
            gl.requestRender();
        });
        final TextView vitBtn = btn("Vitesse : " + VNOMS[vit], null);
        vitBtn.setOnClickListener(v -> {
            vit = (vit + 1) % VITESSES.length;
            vitBtn.setText("Vitesse : " + VNOMS[vit]);
        });

        bottom.addView(rangee(
                btn("◀", () -> {
                    stop();
                    cur = (cur - 1 + keys.size()) % keys.size();
                    refresh();
                }),
                btn("▶", () -> {
                    stop();
                    cur = (cur + 1) % keys.size();
                    refresh();
                }),
                btn("+ Clé", () -> {
                    stop();
                    keys.add(cur + 1, keys.get(cur).clone());
                    cur++;
                    refresh();
                }),
                btn("Supprimer", () -> {
                    if (keys.size() > 1) {
                        stop();
                        keys.remove(cur);
                        cur = Math.min(cur, keys.size() - 1);
                        refresh();
                    }
                })));
        bottom.addView(rangee(play, vitBtn,
                btn("Marche", () -> {
                    stop();
                    keys.clear();
                    for (float[] w : WALK) {
                        keys.add(w.clone());
                    }
                    cur = 0;
                    refresh();
                }),
                btn("Neutre", () -> {
                    stop();
                    keys.clear();
                    keys.add(neutral());
                    cur = 0;
                    refresh();
                })));

        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, -2);
        bl.gravity = Gravity.BOTTOM;
        root.addView(bottom, bl);
        setContentView(root);
        refresh();
    }

    private void stop() {
        playing = false;
        hd.removeCallbacks(tick);
        if (play != null) {
            play.setText("Lire");
        }
    }

    private void refresh() {
        rd.pose = keys.get(cur);
        info.setText("Image clé " + (cur + 1) + " / " + keys.size());
        showGroup();
        gl.requestRender();
    }

    private void showGroup() {
        for (int i = 0; i < grpChips.size(); i++) {
            style(grpChips.get(i), i == grp);
        }
        sliders.removeAllViews();
        for (int idx : GRP[grp]) {
            sliders.addView(slider(idx));
        }
    }

    private View slider(final int idx) {
        final boolean centi = idx == 0;
        final int mn = PMIN[idx];
        int val = Math.round(keys.get(cur)[idx] * (centi ? 100f : 1f));
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(6), 0, 0);
        TextView n = tv(NOMS_PARAM[idx], 12, Ui.TEXT);
        n.setMinWidth(dp(104));
        final TextView vt = tv(String.valueOf(val), 12, Ui.DIM);
        vt.setMinWidth(dp(40));
        vt.setGravity(Gravity.END);
        SeekBar sb = new SeekBar(this);
        sb.setMax(PMAX[idx] - mn);
        sb.setProgress(val - mn);
        sb.getProgressDrawable().setColorFilter(Ui.TEXT, PorterDuff.Mode.SRC_IN);
        sb.getThumb().setColorFilter(Ui.TEXT, PorterDuff.Mode.SRC_IN);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                int v = p + mn;
                vt.setText(String.valueOf(v));
                if (user) {
                    stop();
                    keys.get(cur)[idx] = v / (centi ? 100f : 1f);
                    rd.pose = keys.get(cur);
                    gl.requestRender();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        r.addView(n);
        r.addView(sb, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(vt);
        return r;
    }

    private TextView tv(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private void style(TextView t, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? Ui.TEXT : 0);
        g.setCornerRadius(dp(4));
        if (!on) {
            g.setStroke(dp(1), Ui.BORDER_BTN);
        }
        t.setBackground(g);
        t.setTextColor(on ? Ui.BG : Ui.TEXT);
        t.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void mouvements() {
        final String[] noms = {"Marche", "Course", "Saut", "Coup de poing", "Salut"};
        new android.app.AlertDialog.Builder(this).setTitle("Mouvements").setItems(noms, (d, n) -> {
            stop();
            keys.clear();
            if (n < 2) {
                for (float[] w : WALK) {
                    float[] p = w.clone();
                    if (n == 1) {
                        for (int i = 6; i < NP; i++) p[i] *= 1.6f;
                        p[2] = 18;
                        p[8] = p[11] = 90;
                    }
                    keys.add(p);
                }
            } else if (n == 2) {
                keys.add(pose(-0.2f, 20, -40, 20, -40, 20, 45, 80));
                keys.add(pose(0.3f, 0, 160, 10, 160, 10, 0, 5));
                keys.add(pose(0.2f, 5, 110, 30, 110, 30, 30, 60));
                keys.add(pose(-0.15f, 15, 30, 20, 30, 20, 35, 65));
            } else if (n == 3) {
                keys.add(pose(0, 0, 20, 100, -30, 110, 10, 15));
                keys.add(pose(0, 12, 30, 110, 90, 0, 20, 20));
            } else {
                float[] a = pose(0, 0, 0, 10, 0, 40, 0, 0), b = pose(0, 0, 0, 10, 0, 85, 0, 0);
                a[10] = b[10] = 150;
                keys.add(a);
                keys.add(b);
            }
            cur = 0;
            refresh();
        }).show();
    }

    private float[] pose(float h, float torse, float brasG, float coudeG, float brasD, float coudeD, float jambe, float genou) {
        float[] p = new float[NP];
        p[0] = h;
        p[2] = torse;
        p[6] = brasG;
        p[8] = coudeG;
        p[9] = brasD;
        p[11] = coudeD;
        p[12] = p[15] = jambe;
        p[14] = p[17] = genou;
        p[7] = p[10] = 8;
        return p;
    }

    private void ampleur(float k) {
        stop();
        for (float[] p : keys) for (int i = 1; i < NP; i++) p[i] = Math.max(-170, Math.min(170, p[i] * k));
        refresh();
    }

    private TextView btn(String label, final Runnable r) {
        TextView t = tv(label, 13, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(40));
        t.setPadding(dp(4), 0, dp(4), 0);
        style(t, false);
        if (r != null) {
            t.setOnClickListener(v -> r.run());
        }
        return t;
    }

    private View rangee(View... items) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(8), 0, 0);
        for (int i = 0; i < items.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) {
                lp.leftMargin = dp(6);
            }
            r.addView(items[i], lp);
        }
        return r;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onPause() {
        super.onPause();
        stop();
        gl.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        gl.onResume();
    }
}
