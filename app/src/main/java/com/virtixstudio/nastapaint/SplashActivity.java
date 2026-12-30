package com.virtixstudio.nastapaint;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Intro animée (conservée), puis accueil clair : logo, Galerie, virtix comics, réseaux. */
public class SplashActivity extends Activity {

    private static final int INK = HomeViews.INK;
    private static final int BG = 0xFFFFFFFF;

    private FrameLayout root;
    private IntroView intro;
    private ValueAnimator va;
    private boolean done = false;
    private float density;

    private int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        final android.content.Context app = getApplicationContext();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                String s = android.util.Log.getStackTraceString(e);
                ((android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE))
                        .setPrimaryClip(android.content.ClipData.newPlainText("crash", s.substring(0, Math.min(3000, s.length()))));
            } catch (Throwable x) {
            }
            if (prev != null) prev.uncaughtException(t, e);
        });
        density = getResources().getDisplayMetrics().density;
        Links.refresh(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        intro = new IntroView(this);
        root.addView(intro, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(IntroView.DURATION);
        va.setInterpolator(new LinearInterpolator());
        va.addUpdateListener(a -> intro.setProgress((Float) a.getAnimatedValue()));
        va.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator an) {
                showHome();
            }
        });
        root.setOnClickListener(v -> {
            if (!done) {
                va.end();
            }
        });
        va.start();
    }

    private void showHome() {
        if (done) {
            return;
        }
        done = true;
        intro.setProgress(1f);
        root.setOnClickListener(null);
        root.setClickable(false);
        getWindow().setStatusBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        ValueAnimator bg = ValueAnimator.ofObject(new ArgbEvaluator(), 0xFF000000, BG);
        bg.setDuration(600L);
        bg.addUpdateListener(a -> root.setBackgroundColor((Integer) a.getAnimatedValue()));
        bg.start();
        intro.animate().alpha(0f).setDuration(450L)
                .withEndAction(() -> intro.setVisibility(View.GONE)).start();

        View home = buildHome();
        home.setAlpha(0f);
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));
        home.animate().alpha(1f).setStartDelay(350L).setDuration(500L).start();
    }

    /** Pose chaque vue à sa place sur la capture de référence (756 x 1344), mise à l'échelle de l'écran.
     *  tag = {cx, cy, largeur, hauteur, ancrage vertical (0 haut, 1 milieu, 2 bas), taille du texte, ancrage horizontal (-1 gauche, 0 centre, 1 droite)} */
    private static final class RefLayout extends FrameLayout {
        static final float RW = 756f, RH = 1344f;

        RefLayout(android.content.Context c) { super(c); }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
            setMeasuredDimension(w, h);
            float s = Math.min(w / RW, h / RH);
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (!(c.getTag() instanceof float[])) {
                    c.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
                    continue;
                }
                float[] r = (float[]) c.getTag();
                int cw = r[2] > 0 ? MeasureSpec.makeMeasureSpec(Math.round(r[2] * s), MeasureSpec.EXACTLY)
                        : MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST);
                int ch = r[3] > 0 ? MeasureSpec.makeMeasureSpec(Math.round(r[3] * s), MeasureSpec.EXACTLY)
                        : MeasureSpec.makeMeasureSpec(h, MeasureSpec.AT_MOST);
                c.measure(cw, ch);
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            float s = Math.min(w / RW, h / RH);
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c instanceof TextView && c.getTag() instanceof float[] && ((float[]) c.getTag())[5] > 0) {
                    ((TextView) c).setTextSize(TypedValue.COMPLEX_UNIT_PX, ((float[]) c.getTag())[5] * s);
                }
            }
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = r - l, h = b - t;
            float s = Math.min(w / RW, h / RH);
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (!(c.getTag() instanceof float[])) { c.layout(0, 0, w, h); continue; }
                float[] g = (float[]) c.getTag();
                float cx = g[0] * s + (w - RW * s) / 2f;
                float top0 = g[4] == 0 ? 0f : g[4] == 2 ? h - RH * s : (h - RH * s) / 2f;
                float cy = g[1] * s + top0;
                int mw = c.getMeasuredWidth(), mh = c.getMeasuredHeight();
                float left = g[6] < 0 ? cx : g[6] > 0 ? cx - mw : cx - mw / 2f;
                int x = Math.round(left), y = Math.round(cy - mh / 2f);
                c.layout(x, y, x + mw, y + mh);
            }
        }
    }

    private static void refPlace(View v, float cx, float cy, float w, float h, int vAnchor, int hAnchor, float textPx) {
        v.setTag(new float[]{cx, cy, w, h, vAnchor, textPx, hAnchor});
    }

    private Typeface refFont(String file, String fallback) {
        try {
            return Typeface.createFromAsset(getAssets(), "fonts/" + file);
        } catch (Exception e) {
            return Typeface.create(fallback, Typeface.NORMAL);
        }
    }

    private TextView refText(String s, Typeface tf) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(INK);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        return t;
    }

    /** Pastille ronde : disque blanc, trait noir fin, ombre légère, pictogramme au centre. */
    private FrameLayout refDisc(int icon, float inset, int stroke, float elev) {
        final float in = inset;
        FrameLayout c = new FrameLayout(this) {
            @Override
            protected void onSizeChanged(int w, int h, int ow, int oh) {
                int p = Math.round(w * in);
                setPadding(p, p, p, p);
            }
        };
        GradientDrawable o = new GradientDrawable();
        o.setShape(GradientDrawable.OVAL);
        o.setColor(0xFFFFFFFF);
        o.setStroke(stroke, 0xFF000000);
        c.setBackground(o);
        if (elev > 0) { c.setElevation(elev); }
        c.addView(new HomeViews.Icon(this, icon), new FrameLayout.LayoutParams(-1, -1));
        return c;
    }

    private void refRound(RefLayout ref, int icon, float cx, float cy, float d, String label,
                          float lx, float ly, Runnable action) {
        FrameLayout c = refDisc(icon, 0.2f, dp(2), dp(5));
        refPlace(c, cx, cy, d, d, 1, 0, 0);
        c.setOnClickListener(v -> press(c, action));
        ref.addView(c);
        TextView t = refText(label, refFont("Poppins-SemiBold.ttf", "sans-serif-medium"));
        refPlace(t, lx, ly, 0, 0, 1, 0, 29);
        t.setOnClickListener(v -> press(c, action));
        ref.addView(t);
    }

    private void refSocial(RefLayout ref, int icon, String key, float cx) {
        FrameLayout cell = new FrameLayout(this) {
            @Override
            protected void onSizeChanged(int w, int h, int ow, int oh) {
                int p = Math.round(w * 6f / 46f);
                setPadding(p, p, p, p);
            }
        };
        FrameLayout c = refDisc(icon, 0.22f, dp(2), 0f);
        cell.addView(c, new FrameLayout.LayoutParams(-1, -1));
        refPlace(cell, cx, 1174, 46, 46, 2, 0, 0);
        cell.setOnClickListener(v -> press(c, () -> Links.open(this, key)));
        ref.addView(cell);
    }

    private View buildHome() {
        RefLayout ref = new RefLayout(this);
        ref.addView(new BdBackground(this));

        HomeViews.Icon gear = new HomeViews.Icon(this, HomeViews.Icon.GEAR);
        gear.setOnClickListener(v -> settings());
        refPlace(gear, 711, 55, 48, 48, 0, 0, 0);
        ref.addView(gear);

        HomeViews.PanelLogo logo = new HomeViews.PanelLogo(this);
        refPlace(logo, 185, 303, 290, 316, 0, 0, 0);
        ref.addView(logo);
        logo.play(450L);

        TextView nasta = refText("Nasta", Typeface.create("sans-serif-black", Typeface.NORMAL));
        refPlace(nasta, 385, 302, 0, 0, 0, -1, 90);
        ref.addView(nasta);
        TextView paint = refText("Paint " + version(), refFont("Poppins-Medium.ttf", "sans-serif-medium"));
        refPlace(paint, 665, 354, 0, 0, 0, 1, 35);
        ref.addView(paint);

        refRound(ref, HomeViews.Icon.BRUSH, 190, 712, 150, "Galerie", 190, 826,
                () -> startActivity(new Intent(this, MainActivity.class)));
        refRound(ref, HomeViews.Icon.GLOBE, 546, 712, 150, "virtix comics", 546, 826,
                () -> Links.open(this, "comics"));
        refRound(ref, HomeViews.Icon.BOOK, 368, 955, 150, "Mes histoires", 368, 1069,
                () -> startActivity(new Intent(this, StoryActivity.class)));

        refSocial(ref, HomeViews.Icon.FB, "facebook", 288);
        refSocial(ref, HomeViews.Icon.IG, "instagram", 335);
        refSocial(ref, HomeViews.Icon.X, "x", 382);
        refSocial(ref, HomeViews.Icon.REDDIT, "reddit", 429);
        refSocial(ref, HomeViews.Icon.YT, "youtube", 476);

        Typeface reg = refFont("Poppins-Regular.ttf", "sans-serif");
        TextView privacy = refText("politique de confidentialité", reg);
        privacy.setPaintFlags(privacy.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        refPlace(privacy, 368, 1208, 0, 0, 2, 0, 15);
        privacy.setOnClickListener(v -> Links.open(this, "privacy"));
        ref.addView(privacy);
        TextView about = refText("à propos", reg);
        about.setPaintFlags(about.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        refPlace(about, 368, 1231, 0, 0, 2, 0, 15);
        about.setOnClickListener(v -> about());
        ref.addView(about);
        TextView copy = refText("©Virtix studio 2024 - 2027", refFont("Poppins-SemiBold.ttf", "sans-serif-medium"));
        refPlace(copy, 368, 1271, 0, 0, 2, 0, 14);
        ref.addView(copy);
        return ref;
    }

    private View roundButton(int icon, String text, int size, int iconSize, float textSp,
                             Runnable action) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(0, dp(8), 0, dp(8));

        FrameLayout circle = new FrameLayout(this);
        GradientDrawable o = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFFFFFFF, 0xFFFFFFFF});
        o.setShape(GradientDrawable.OVAL);
        o.setStroke(dp(2), 0xFF000000);
        circle.setBackground(o);
        circle.setElevation(dp(6));
        circle.addView(new HomeViews.Icon(this, icon),
                new FrameLayout.LayoutParams(dp(iconSize), dp(iconSize), Gravity.CENTER));
        col.addView(circle, new LinearLayout.LayoutParams(dp(size), dp(size)));

        TextView t = label(text, textSp);
        t.setPadding(0, dp(12), 0, 0);
        col.addView(t);
        col.setOnClickListener(v -> press(circle, action));
        col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        return col;
    }

    private View socialButton(int icon, String key) {
        FrameLayout cell = new FrameLayout(this);
        FrameLayout circle = new FrameLayout(this);
        GradientDrawable o = new GradientDrawable();
        o.setShape(GradientDrawable.OVAL);
        o.setColor(0xFFFFFFFF);
        o.setStroke(dp(2), INK);
        circle.setBackground(o);
        circle.addView(new HomeViews.Icon(this, icon),
                new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER));
        cell.addView(circle, new FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER));
        cell.setOnClickListener(v -> press(circle, () -> Links.open(this, key)));
        cell.setLayoutParams(new LinearLayout.LayoutParams(0, dp(58), 1f));
        return cell;
    }

    private void press(View v, Runnable action) {
        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80L).withEndAction(() -> {
            v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start();
            action.run();
        }).start();
    }

    private TextView label(String s, float sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(INK);
        t.setTextSize(sp);
        return t;
    }

    private TextView link(String s) {
        TextView t = label(s, 15f);
        t.setTextColor(0xFF000000);
        t.setPaintFlags(t.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        return t;
    }

    /** Police carrée (assets/fonts/RussoOne-Regular.ttf), sinon police système. */
    private Typeface square() {
        try {
            return Typeface.createFromAsset(getAssets(), "fonts/RussoOne-Regular.ttf");
        } catch (Exception e) {
            return Typeface.create("sans-serif-condensed", Typeface.BOLD);
        }
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName + "v";
        } catch (Exception e) {
            return "2.0.9v";
        }
    }

    private void settings() {
        new AlertDialog.Builder(this)
                .setTitle("Réglages")
                .setItems(new String[]{"Tutoriel", "Suggérer une fonctionnalité", "À propos"}, (d, w) -> {
                    if (w == 0) {
                        startActivity(new Intent(this, TutorialActivity.class));
                    } else if (w == 1) {
                        suggest();
                    } else {
                        about();
                    }
                }).show();
    }

    private void suggest() {
        Intent i = new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:virtixstudio@gmail.com"));
        i.putExtra(Intent.EXTRA_SUBJECT, "Suggestion NASTA Paint " + version());
        try { startActivity(i); } catch (Exception e) { android.widget.Toast.makeText(this, "Aucune application mail", android.widget.Toast.LENGTH_SHORT).show(); }
    }

    private void about() {
        if (Links.has(this, "about")) {
            Links.open(this, "about");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("NASTA Paint " + version())
                .setMessage("Atelier manga et animation.\nVirtix Studio")
                .setPositiveButton("OK", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (va != null) {
            va.removeAllListeners();
            va.cancel();
        }
        super.onDestroy();
    }
}
