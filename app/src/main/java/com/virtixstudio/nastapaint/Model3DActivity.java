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

    /** Rendu OpenGL ES 2 : ombrage doux, face toujours orientée vers la caméra. */
    static final class Rend implements GLSurfaceView.Renderer {
        volatile float yaw = -25f, pitch = 18f, dist = 4.2f;
        volatile int want = 0;
        private int cur = -1, prog, aPos, aNor, uMvp, uRot, uColor, count;
        private FloatBuffer vb;
        private final float[] proj = new float[16], view = new float[16], rot = new float[16];
        private final float[] tmp = new float[16], mvp = new float[16];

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
            cur = -1;
        }

        @Override
        public void onSurfaceChanged(GL10 g, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            Matrix.perspectiveM(proj, 0, 40f, (float) w / Math.max(1, h), 0.1f, 50f);
        }

        @Override
        public void onDrawFrame(GL10 g) {
            if (want != cur) {
                Mesh m = ModelCatalog.build(want);
                vb = m.buffer();
                count = m.n / 6;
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
            GLES20.glUniform4f(uColor, 0.894f, 0.878f, 0.847f, 1f);
            vb.position(0);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, vb);
            GLES20.glEnableVertexAttribArray(aPos);
            vb.position(3);
            GLES20.glVertexAttribPointer(aNor, 3, GLES20.GL_FLOAT, false, 24, vb);
            GLES20.glEnableVertexAttribArray(aNor);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getActionBar() != null) {
            getActionBar().hide();
        }
        rd = new Rend();
        gl = new GLSurfaceView(this);
        gl.setEGLContextClientVersion(2);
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

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(0xCC0B0B0C);
        bottom.setPadding(dp(16), dp(10), dp(16), dp(16));
        TextView hint = new TextView(this);
        hint.setText("Glisse pour tourner, pince pour zoomer");
        hint.setTextSize(12);
        hint.setTextColor(Ui.DIM);
        hint.setPadding(0, 0, 0, dp(10));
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
