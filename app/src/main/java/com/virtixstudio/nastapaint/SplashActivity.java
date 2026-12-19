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

    private View buildHome() {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(18), dp(10), dp(18), dp(16));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFFFFFFF, 0xFFFFFFFF});
        g.setCornerRadius(0);
        wrap.addView(new BdBackground(this), new FrameLayout.LayoutParams(-1, -1));
        wrap.addView(card, new FrameLayout.LayoutParams(-1, -1));

        // Engrenage (réglages)
        HomeViews.Icon gear = new HomeViews.Icon(this, HomeViews.Icon.GEAR);
        gear.setOnClickListener(v -> settings());
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(dp(44), dp(44));
        glp.gravity = Gravity.END;
        card.addView(gear, glp);

        // Logo + titre carré
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        HomeViews.PanelLogo logo = new HomeViews.PanelLogo(this);
        top.addView(logo, new LinearLayout.LayoutParams(0, dp(220), 1f));
        logo.play(450L);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setGravity(Gravity.END);
        titles.setPadding(dp(10), dp(8), 0, 0);
        TextView nasta = label("Nasta", 48f);
        nasta.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        nasta.setIncludeFontPadding(false);
        nasta.setMaxLines(1);
        nasta.setGravity(Gravity.END);
        nasta.setAutoSizeTextTypeUniformWithConfiguration(20, 60, 1, TypedValue.COMPLEX_UNIT_SP);
        titles.addView(nasta, new LinearLayout.LayoutParams(-1, dp(62)));
        TextView paint = label("Paint " + version(), 19f);
        paint.setGravity(Gravity.END);
        titles.addView(paint, new LinearLayout.LayoutParams(-1, -2));
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1.1f));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(18);
        card.addView(top, tlp);

        card.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        // Galerie + virtix comics
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(roundButton(HomeViews.Icon.BRUSH, "Galerie", 118, 62, 19f,
                () -> startActivity(new Intent(this, MainActivity.class))));
        row.addView(roundButton(HomeViews.Icon.GLOBE, "virtix comics", 118, 62, 19f,
                () -> Links.open(this, "comics")));
        card.addView(row, new LinearLayout.LayoutParams(-1, -2));

        card.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        // Réseaux
        LinearLayout social = new LinearLayout(this);
        social.setOrientation(LinearLayout.HORIZONTAL);
        social.addView(socialButton(HomeViews.Icon.FB, "facebook"));
        social.addView(socialButton(HomeViews.Icon.IG, "instagram"));
        social.addView(socialButton(HomeViews.Icon.X, "x"));
        social.addView(socialButton(HomeViews.Icon.REDDIT, "reddit"));
        social.addView(socialButton(HomeViews.Icon.YT, "youtube"));
        card.addView(social, new LinearLayout.LayoutParams(-1, -2));

        TextView privacy = link("politique de confidentialité");
        privacy.setOnClickListener(v -> Links.open(this, "privacy"));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
        plp.topMargin = dp(18);
        card.addView(privacy, plp);
        TextView about = link("à propos");
        about.setOnClickListener(v -> about());
        card.addView(about);
        int yr = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        TextView copy = label("©Virtix studio 2024" + (yr > 2024 ? " - " + yr : ""), 12f);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
        clp.topMargin = dp(14);
        card.addView(copy, clp);
        return wrap;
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
