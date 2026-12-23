package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Visionneuse 3D maison : objets codés à la main, rotation au doigt, zoom en pinçant. */
public class Model3DActivity extends Activity {
    private static final String[] NOMS = {"Cube", "Tasse", "Maison"};
    private GLSurfaceView gl;
    private Rend rd;

    /** Maillage : sommets (x, y, z, nx, ny, nz). */
    static final class Mesh {
        float[] a = new float[4096];
        int n = 0;
        final java.util.ArrayList<float[]> seg = new java.util.ArrayList<>();

        void mat(float r, float g, float b, float sp, float sh, float em) {
            seg.add(new float[]{n / 6, r, g, b, sp, sh, em});
        }

        void v(float x, float y, float z, float nx, float ny, float nz) {
            if (n + 6 > a.length) {
                a = Arrays.copyOf(a, a.length * 2);
            }
            a[n++] = x;
            a[n++] = y;
            a[n++] = z;
            a[n++] = nx;
            a[n++] = ny;
            a[n++] = nz;
        }

        void vv(float[] p) {
            v(p[0], p[1], p[2], p[3], p[4], p[5]);
        }

        void qv(float[] p, float[] q, float[] r, float[] s) {
            vv(p);
            vv(q);
            vv(r);
            vv(p);
            vv(r);
            vv(s);
        }

        void tri(float[] p, float[] q, float[] r) {
            float ux = q[0] - p[0], uy = q[1] - p[1], uz = q[2] - p[2];
            float wx = r[0] - p[0], wy = r[1] - p[1], wz = r[2] - p[2];
            float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1e-6f) {
                return;
            }
            nx /= l;
            ny /= l;
            nz /= l;
            v(p[0], p[1], p[2], nx, ny, nz);
            v(q[0], q[1], q[2], nx, ny, nz);
            v(r[0], r[1], r[2], nx, ny, nz);
        }

        void quad(float[] p, float[] q, float[] r, float[] s) {
            tri(p, q, r);
            tri(p, r, s);
        }

        void box(float x0, float y0, float z0, float x1, float y1, float z1) {
            float[] a0 = {x0, y0, z0}, b0 = {x1, y0, z0}, c0 = {x1, y1, z0}, d0 = {x0, y1, z0};
            float[] a1 = {x0, y0, z1}, b1 = {x1, y0, z1}, c1 = {x1, y1, z1}, d1 = {x0, y1, z1};
            quad(a0, b0, c0, d0);
            quad(a1, b1, c1, d1);
            quad(a0, b0, b1, a1);
            quad(d0, c0, c1, d1);
            quad(a0, d0, d1, a1);
            quad(b0, c0, c1, b1);
        }

        FloatBuffer buffer() {
            FloatBuffer fb = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            fb.put(a, 0, n);
            fb.position(0);
            return fb;
        }
    }

    static Mesh cube() {
        Mesh m = new Mesh();
        m.box(-0.8f, -0.8f, -0.8f, 0.8f, 0.8f, 0.8f);
        return m;
    }

    static Mesh maison() {
        Mesh m = new Mesh();
        m.box(-1f, -0.7f, -0.8f, 1f, 0.5f, 0.8f);
        m.quad(new float[]{-1.1f, 0.5f, 0.9f}, new float[]{1.1f, 0.5f, 0.9f},
                new float[]{1.1f, 1.3f, 0f}, new float[]{-1.1f, 1.3f, 0f});
        m.quad(new float[]{1.1f, 0.5f, -0.9f}, new float[]{-1.1f, 0.5f, -0.9f},
                new float[]{-1.1f, 1.3f, 0f}, new float[]{1.1f, 1.3f, 0f});
        m.tri(new float[]{1.1f, 0.5f, 0.9f}, new float[]{1.1f, 0.5f, -0.9f}, new float[]{1.1f, 1.3f, 0f});
        m.tri(new float[]{-1.1f, 0.5f, -0.9f}, new float[]{-1.1f, 0.5f, 0.9f}, new float[]{-1.1f, 1.3f, 0f});
        m.box(-0.2f, -0.7f, 0.8f, 0.2f, 0.1f, 0.86f);
        m.box(-0.75f, -0.1f, 0.8f, -0.4f, 0.25f, 0.85f);
        m.box(0.4f, -0.1f, 0.8f, 0.75f, 0.25f, 0.85f);
        m.box(0.4f, 0.7f, -0.3f, 0.65f, 1.3f, -0.05f);
        return m;
    }

    private static float[] tor(float cx, float cy, float big, float rr, double phi, double psi) {
        float cp = (float) Math.cos(phi), sp = (float) Math.sin(phi);
        float cs = (float) Math.cos(psi), ss = (float) Math.sin(psi);
        float nx = cs * cp, ny = cs * sp, nz = ss;
        return new float[]{cx + big * cp + rr * nx, cy + big * sp + rr * ny, rr * nz, nx, ny, nz};
    }

    static Mesh tasse() {
        Mesh m = new Mesh();
        float[][] pr = {{0f, 0f}, {0.5f, 0f}, {0.58f, 0.05f}, {0.62f, 0.95f},
                {0.62f, 1f}, {0.56f, 1f}, {0.56f, 0.12f}, {0f, 0.12f}};
        int n = 48;
        for (int i = 0; i + 1 < pr.length; i++) {
            float r1 = pr[i][0], y1 = pr[i][1] - 0.5f, r2 = pr[i + 1][0], y2 = pr[i + 1][1] - 0.5f;
            float dr = r2 - r1, dy = y2 - y1;
            float l = (float) Math.sqrt(dr * dr + dy * dy);
            float nr = dy / l, ny = -dr / l;
            for (int k = 0; k < n; k++) {
                float c0 = (float) Math.cos(2 * Math.PI * k / n), s0 = (float) Math.sin(2 * Math.PI * k / n);
                float c1 = (float) Math.cos(2 * Math.PI * (k + 1) / n), s1 = (float) Math.sin(2 * Math.PI * (k + 1) / n);
                m.qv(new float[]{r1 * c0, y1, r1 * s0, nr * c0, ny, nr * s0},
                        new float[]{r1 * c1, y1, r1 * s1, nr * c1, ny, nr * s1},
                        new float[]{r2 * c1, y2, r2 * s1, nr * c1, ny, nr * s1},
                        new float[]{r2 * c0, y2, r2 * s0, nr * c0, ny, nr * s0});
            }
        }
        int a = 20, b = 12;
        double p0 = -Math.toRadians(80), p1 = Math.toRadians(80);
        for (int i = 0; i < a; i++) {
            for (int j = 0; j < b; j++) {
                double f0 = p0 + (p1 - p0) * i / a, f1 = p0 + (p1 - p0) * (i + 1) / a;
                double g0 = 2 * Math.PI * j / b, g1 = 2 * Math.PI * (j + 1) / b;
                m.qv(tor(0.6f, 0.02f, 0.3f, 0.065f, f0, g0), tor(0.6f, 0.02f, 0.3f, 0.065f, f1, g0),
                        tor(0.6f, 0.02f, 0.3f, 0.065f, f1, g1), tor(0.6f, 0.02f, 0.3f, 0.065f, f0, g1));
            }
        }
        return m;
    }

    static final class Msaa implements GLSurfaceView.EGLConfigChooser {
        @Override
        public EGLConfig chooseConfig(javax.microedition.khronos.egl.EGL10 egl,
                javax.microedition.khronos.egl.EGLDisplay dsp) {
            for (int ss : new int[]{4, 2, 0}) {
                int[] at = {0x3024, 8, 0x3023, 8, 0x3022, 8, 0x3021, 8, 0x3025, 16, 0x3040, 4,
                        0x3032, ss > 0 ? 1 : 0, 0x3031, ss, 0x3038};
                EGLConfig[] cf = new EGLConfig[1];
                int[] nc = new int[1];
                if (egl.eglChooseConfig(dsp, at, cf, 1, nc) && nc[0] > 0) {
                    return cf[0];
                }
            }
            return null;
        }
    }

    /** Rendu OpenGL ES 2 : éclairage par pixel, matières, VBO en cache. */
    static boolean cadrageSerre = true;
    static int fondImg = 0;

    static android.graphics.Bitmap recadrer(android.graphics.Bitmap b, boolean serre, int fond) {
        int w = b.getWidth(), h = b.getHeight();
        int x0 = 0, y0 = 0, x1 = w, y1 = h;
        if (serre) {
            int[] row = new int[w];
            int minX = w, minY = h, maxX = -1, maxY = -1;
            for (int y = 0; y < h; y++) {
                b.getPixels(row, 0, w, 0, y, w, 1);
                for (int x = 0; x < w; x++) {
                    if ((row[x] >>> 24) > 8) {
                        if (x < minX) { minX = x; }
                        if (x > maxX) { maxX = x; }
                        if (y < minY) { minY = y; }
                        maxY = y;
                    }
                }
            }
            if (maxX >= minX && maxY >= minY) {
                int m = Math.max(4, Math.round(Math.max(maxX - minX, maxY - minY) * 0.04f));
                x0 = Math.max(0, minX - m);
                y0 = Math.max(0, minY - m);
                x1 = Math.min(w, maxX + 1 + m);
                y1 = Math.min(h, maxY + 1 + m);
            }
        }
        android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(x1 - x0, y1 - y0, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(out);
        if (fond == 1) { c.drawColor(0xFFFFFFFF); } else if (fond == 2) { c.drawColor(0xFF404040); }
        c.drawBitmap(b, -x0, -y0, null);
        return out;
    }

    static android.graphics.Bitmap pourCalque;

    static final class Rend implements GLSurfaceView.Renderer {
        volatile java.util.function.Consumer<android.graphics.Bitmap> capture;
        private int larg, haut;
        volatile float yaw = -25f, pitch = 18f, dist = 4.2f;
        volatile float lx = 0.4f, ly = 0.8f, lz = 0.6f, lint = 1f, lamb = 1f;
        int uL1, uLK;
        volatile int want = 0;
        private int cur = -1, prog, aPos, aNor, uMvp, uRot, uColor, uMat, uEye, vbo, count;
        private float[] mat = new float[6];
        private final java.util.HashMap<Integer, Object[]> cache = new java.util.HashMap<>();
        private float[][] seg;
        private final float[] proj = new float[16], view = new float[16], rot = new float[16];
        private final float[] tmp = new float[16], mvp = new float[16];

        private static final String VS = "uniform mat4 uMvp; uniform mat4 uRot; attribute vec3 aPos;"
                + " attribute vec3 aNor; varying vec3 vN; varying vec3 vP;"
                + " void main(){ vN = (uRot * vec4(aNor, 0.0)).xyz; vP = (uRot * vec4(aPos, 1.0)).xyz;"
                + " gl_Position = uMvp * vec4(aPos, 1.0); }";
        private static final String FS = "#ifdef GL_FRAGMENT_PRECISION_HIGH\n precision highp float;\n"
                + "#else\n precision mediump float;\n#endif\n"
                + "uniform vec3 uColor; uniform vec3 uMat; uniform vec3 uEye; uniform vec3 uL1; uniform vec2 uLK; varying vec3 vN; varying vec3 vP;"
                + " void main(){ vec3 n = normalize(vN); vec3 v = normalize(uEye - vP);"
                + " if (dot(n, v) < 0.0) n = -n;"
                + " vec3 l1 = normalize(uL1); vec3 l2 = normalize(vec3(-0.7, 0.2, 0.4));"
                + " float d1 = max(dot(n, l1), 0.0); float d2 = max(dot(n, l2), 0.0);"
                + " float sp = pow(max(dot(n, normalize(l1 + v)), 0.0), uMat.y) * uMat.x * step(0.001, d1);"
                + " float rim = pow(1.0 - max(dot(n, v), 0.0), 3.0) * 0.25;"
                + " vec3 amb = mix(vec3(0.16, 0.15, 0.14), vec3(0.32, 0.34, 0.38), 0.5 + 0.5 * n.y);"
                + " vec3 c = uColor * (amb * uLK.y + vec3(1.0, 0.96, 0.9) * d1 * 0.8 * uLK.x + vec3(0.5, 0.6, 0.8) * d2 * 0.25)"
                + " + vec3(sp) + vec3(0.5, 0.6, 0.8) * rim;"
                + " gl_FragColor = vec4(mix(c, uColor, uMat.z), 1.0); }";

        private int shader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            return s;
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
            uMat = GLES20.glGetUniformLocation(prog, "uMat");
            uEye = GLES20.glGetUniformLocation(prog, "uEye");
            uL1 = GLES20.glGetUniformLocation(prog, "uL1");
            uLK = GLES20.glGetUniformLocation(prog, "uLK");
            cache.clear();
            cur = -1;
        }

        @Override
        public void onSurfaceChanged(GL10 g, int w, int h) {
            larg = w; haut = h;
            GLES20.glViewport(0, 0, w, h);
            Matrix.perspectiveM(proj, 0, 40f, (float) w / Math.max(1, h), 0.1f, 50f);
        }

        @Override
        public void onDrawFrame(GL10 g) {
            java.util.function.Consumer<android.graphics.Bitmap> cb = capture;
            capture = null;
            GLES20.glClearColor(0.043f, 0.043f, 0.047f, 1f);
            if (cb != null) GLES20.glClearColor(0f, 0f, 0f, 0f);
            if (want != cur) {
                Object[] en = cache.get(want);
                if (en == null) {
                    Mesh m = ModelCatalog.build(want);
                    int[] id = new int[1];
                    GLES20.glGenBuffers(1, id, 0);
                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id[0]);
                    GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, m.n * 4, m.buffer(), GLES20.GL_STATIC_DRAW);
                    float[][] sg;
                    if (m.seg.isEmpty()) {
                        float[] d = ModelCatalog.mat(want);
                        sg = new float[][]{{0, d[0], d[1], d[2], d[3], d[4], d[5]}};
                    } else {
                        sg = m.seg.toArray(new float[0][]);
                    }
                    en = new Object[]{id[0], m.n / 6, sg};
                    cache.put(want, en);
                }
                vbo = (Integer) en[0];
                count = (Integer) en[1];
                seg = (float[][]) en[2];
                cur = want;
            }
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            Matrix.setLookAtM(view, 0, 0, 0, dist, 0, 0, 0, 0, 1, 0);
            Matrix.setIdentityM(rot, 0);
            Matrix.rotateM(rot, 0, pitch, 1, 0, 0);
            Matrix.rotateM(rot, 0, yaw, 0, 1, 0);
            Matrix.multiplyMM(tmp, 0, view, 0, rot, 0);
            Matrix.multiplyMM(mvp, 0, proj, 0, tmp, 0);
            GLES20.glUseProgram(prog);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(uRot, 1, false, rot, 0);
            GLES20.glUniform3f(uEye, 0f, 0f, dist);
            GLES20.glUniform3f(uL1, lx, ly, lz);
            GLES20.glUniform2f(uLK, lint, lamb);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, 0);
            GLES20.glEnableVertexAttribArray(aPos);
            GLES20.glVertexAttribPointer(aNor, 3, GLES20.GL_FLOAT, false, 24, 12);
            GLES20.glEnableVertexAttribArray(aNor);
            for (int k = 0; k < seg.length; k++) {
                int st = (int) seg[k][0];
                int fin = k + 1 < seg.length ? (int) seg[k + 1][0] : count;
                if (fin <= st) {
                    continue;
                }
                GLES20.glUniform3f(uColor, seg[k][1], seg[k][2], seg[k][3]);
                GLES20.glUniform3f(uMat, seg[k][4], seg[k][5], seg[k][6]);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, st, fin - st);
            }
            if (cb != null) {
                ByteBuffer px = ByteBuffer.allocateDirect(larg * haut * 4);
                GLES20.glReadPixels(0, 0, larg, haut, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, px);
                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(larg, haut, android.graphics.Bitmap.Config.ARGB_8888);
                b.copyPixelsFromBuffer(px);
                android.graphics.Matrix flip = new android.graphics.Matrix();
                flip.setScale(1f, -1f);
                cb.accept(android.graphics.Bitmap.createBitmap(b, 0, 0, larg, haut, flip, false));
            }
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ModelCatalog.init(getAssets());
        if (getActionBar() != null) {
            getActionBar().hide();
        }
        rd = new Rend();
        gl = new GLSurfaceView(this);
        gl.setEGLContextClientVersion(2);
        gl.setEGLConfigChooser(new Msaa());
        gl.getHolder().setFormat(android.graphics.PixelFormat.RGBA_8888);
        gl.setRenderer(rd);
        gl.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);

        final ScaleGestureDetector sg = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        rd.dist = Math.max(1.8f, Math.min(12f, rd.dist / d.getScaleFactor()));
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

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(30);
        back.setTextColor(Ui.TEXT);
        back.setPadding(dp(18), dp(8), dp(18), dp(8));
        back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, -2);
        blp.gravity = Gravity.TOP | Gravity.START;
        root.addView(back, blp);
        android.widget.LinearLayout lum = new android.widget.LinearLayout(this);
        lum.setOrientation(android.widget.LinearLayout.VERTICAL);
        lum.setPadding(dp(12), dp(6), dp(12), dp(6));
        lum.setBackgroundColor(0x66000000);
        final String[] ln = {"Lumière ↔", "Lumière ↕", "Intensité", "Ambiance"};
        final int[] lv = {70, 90, 50, 50};
        for (int li = 0; li < 4; li++) {
            final int ci = li;
            TextView lt = new TextView(this);
            lt.setText(ln[li]);
            lt.setTextSize(11);
            lt.setTextColor(Ui.TEXT);
            lum.addView(lt);
            android.widget.SeekBar sb = new android.widget.SeekBar(this);
            sb.setMax(100);
            sb.setProgress(lv[li]);
            sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar b, int p, boolean u) {
                    float f = (p - 50) / 50f;
                    if (ci == 0) { rd.lx = f; } else if (ci == 1) { rd.ly = f; }
                    else if (ci == 2) { rd.lint = p / 50f; } else { rd.lamb = p / 50f; }
                    gl.requestRender();
                }
                @Override public void onStartTrackingTouch(android.widget.SeekBar b) { }
                @Override public void onStopTrackingTouch(android.widget.SeekBar b) { }
            });
            lum.addView(sb);
        }
        final TextView tc = new TextView(this);
        tc.setText("Cadrage : serré");
        tc.setTextSize(12);
        tc.setTextColor(Ui.TEXT);
        tc.setPadding(0, dp(8), 0, dp(4));
        tc.setOnClickListener(v -> {
            cadrageSerre = !cadrageSerre;
            tc.setText(cadrageSerre ? "Cadrage : serré" : "Cadrage : écran entier");
        });
        lum.addView(tc);
        final TextView tf = new TextView(this);
        tf.setText("Fond : transparent");
        tf.setTextSize(12);
        tf.setTextColor(Ui.TEXT);
        tf.setPadding(0, dp(4), 0, dp(4));
        tf.setOnClickListener(v -> {
            fondImg = (fondImg + 1) % 3;
            tf.setText(fondImg == 0 ? "Fond : transparent" : (fondImg == 1 ? "Fond : blanc" : "Fond : gris foncé"));
        });
        lum.addView(tf);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(dp(190), -2);
        llp.gravity = Gravity.TOP | Gravity.END;
        root.addView(lum, llp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(0xCC0B0B0C);
        bottom.setPadding(dp(16), dp(10), dp(16), dp(16));
        TextView hint = new TextView(this);
        hint.setText("Glisse pour tourner, pince pour zoomer");
        hint.setTextSize(12);
        hint.setTextColor(Ui.DIM);
        hint.setPadding(0, 0, 0, dp(10));
        TextView versCalque = new TextView(this);
        versCalque.setText("Vers calque");
        versCalque.setTextColor(Ui.TEXT);
        versCalque.setGravity(android.view.Gravity.CENTER);
        versCalque.setPadding(0, dp(12), 0, dp(12));
        versCalque.setOnClickListener(v -> {
            rd.capture = bmp -> runOnUiThread(() -> {
                pourCalque = recadrer(bmp, cadrageSerre, fondImg);
                finish();
            });
            gl.requestRender();
        });
        bottom.addView(versCalque);
        if (getIntent().getBooleanExtra("studio", false)) versCalque.setVisibility(View.GONE);
        bottom.addView(hint);
        final LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        final LinearLayout itemRow = new LinearLayout(this);
        itemRow.setOrientation(LinearLayout.HORIZONTAL);
        final List<TextView> tabChips = new ArrayList<>();
        final List<TextView> itemChips = new ArrayList<>();
        final int[] tabSel = {0};
        final Runnable[] fillItems = new Runnable[1];
        fillItems[0] = () -> {
            itemRow.removeAllViews();
            itemChips.clear();
            String[] noms = ModelCatalog.NAMES[tabSel[0]];
            for (int i = 0; i < noms.length; i++) {
                final int codeM = tabSel[0] * 100 + i;
                final int pos = i;
                TextView t = new TextView(this);
                t.setText(noms[i]);
                t.setTextSize(14);
                t.setGravity(Gravity.CENTER);
                t.setMinHeight(dp(42));
                t.setPadding(dp(14), 0, dp(14), 0);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.rightMargin = dp(6);
                t.setLayoutParams(lp);
                t.setOnClickListener(v -> {
                    rd.want = codeM;
                    for (int j = 0; j < itemChips.size(); j++) {
                        style(itemChips.get(j), j == pos);
                    }
                    gl.requestRender();
                });
                itemChips.add(t);
                itemRow.addView(t);
            }
        };
        for (int i = 0; i < ModelCatalog.TABS.length; i++) {
            final int k = i;
            TextView t = new TextView(this);
            t.setText(ModelCatalog.TABS[i]);
            t.setTextSize(14);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(42));
            t.setPadding(dp(14), 0, dp(14), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(6);
            t.setLayoutParams(lp);
            t.setOnClickListener(v -> {
                tabSel[0] = k;
                for (int j = 0; j < tabChips.size(); j++) {
                    style(tabChips.get(j), j == k);
                }
                fillItems[0].run();
                style(itemChips.get(0), true);
                rd.want = k * 100;
                gl.requestRender();
            });
            tabChips.add(t);
            tabRow.addView(t);
        }
        style(tabChips.get(0), true);
        fillItems[0].run();
        style(itemChips.get(0), true);
        android.widget.HorizontalScrollView svTabs = new android.widget.HorizontalScrollView(this);
        svTabs.setHorizontalScrollBarEnabled(false);
        svTabs.addView(tabRow);
        android.widget.HorizontalScrollView svItems = new android.widget.HorizontalScrollView(this);
        svItems.setHorizontalScrollBarEnabled(false);
        svItems.addView(itemRow);
        LinearLayout.LayoutParams gapLp = new LinearLayout.LayoutParams(-1, -2);
        gapLp.bottomMargin = dp(8);
        bottom.addView(svTabs, gapLp);
        bottom.addView(svItems);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, -2);
        bl.gravity = Gravity.BOTTOM;
        root.addView(bottom, bl);
        setContentView(root);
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

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onPause() {
        super.onPause();
        gl.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        gl.onResume();
    }
}
