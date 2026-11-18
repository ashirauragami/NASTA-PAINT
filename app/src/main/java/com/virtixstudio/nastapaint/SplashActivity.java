package com.virtixstudio.nastapaint;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Intro animée de 5 s, message de bienvenue (1er lancement), puis 2 options. */
public class SplashActivity extends Activity {

    private static final int INK = 0xFFFFFFFF;
    private static final int DIM = 0xFFFFFFFF;
    private static final int LINE = 0xFFFFFFFF;
    private static final int ACCENT = 0xFFFFFFFF;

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
        density = getResources().getDisplayMetrics().density;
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
        boolean first = !getSharedPreferences("nasta", MODE_PRIVATE)
                .getBoolean("welcomed", false);
        getSharedPreferences("nasta", MODE_PRIVATE).edit()
                .putBoolean("welcomed", true).apply();

        int h = getResources().getDisplayMetrics().heightPixels;
        intro.animate().translationY(-h * 0.18f).setDuration(700L).start();

        LinearLayout home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setGravity(Gravity.CENTER_HORIZONTAL);
        home.setAlpha(0f);

        TextView hello = new TextView(this);
        hello.setText(first ? "Bienvenue dans NASTA PAINT" : "Content de te revoir");
        hello.setTextColor(INK);
        hello.setTextSize(22f);
        hello.setTypeface(Typeface.DEFAULT_BOLD);
        hello.setGravity(Gravity.CENTER);
        home.addView(hello);

        TextView sub = new TextView(this);
        sub.setText(first ? "Ton atelier manga dans ta poche."
                : "Par où veux-tu commencer ?");
        sub.setTextColor(DIM);
        sub.setTextSize(14f);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(26));
        home.addView(sub);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.addView(card(R.drawable.ic_home_gallery, "Ma galerie", ACCENT, 300L,
                v -> startActivity(new Intent(this, MainActivity.class))));
        row.addView(card(R.drawable.ic_home_tuto, "Tutoriel", LINE, 450L,
                v -> startActivity(new Intent(this, TutorialActivity.class))));
        home.addView(row);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        lp.topMargin = (int) (h * 0.58f);
        root.addView(home, lp);
        home.animate().alpha(1f).setStartDelay(350L).setDuration(500L).start();
    }

    private View card(int icon, String label, int stroke, long delay,
                      View.OnClickListener l) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF000000);
        g.setStroke(dp(2), stroke);
        g.setCornerRadius(dp(6));
        c.setBackground(g);
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        c.addView(iv, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(INK);
        t.setTextSize(14f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(8), 0, 0);
        c.addView(t);
        c.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(128), dp(128));
        lp.setMargins(dp(10), 0, dp(10), 0);
        c.setLayoutParams(lp);
        c.setScaleX(0.5f);
        c.setScaleY(0.5f);
        c.animate().scaleX(1f).scaleY(1f).setStartDelay(delay).setDuration(380L)
                .setInterpolator(new OvershootInterpolator()).start();
        return c;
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
