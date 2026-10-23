package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

/** Ouverture animée : logo1.jpg puis écran d'accueil. */
public class SplashActivity extends Activity {

    private static final long TOTAL_MS = 2400L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean launched = false;

    private final Runnable goNext = new Runnable() {
        @Override
        public void run() {
            openHome();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        View root = findViewById(R.id.splashRoot);
        ImageView logo = findViewById(R.id.splashLogo);
        TextView studio = findViewById(R.id.splashStudio);

        // Le logo est cherché par son nom (res/drawable-nodpi/logo1.jpg).
        // S'il est absent, l'ouverture affiche seulement le nom du studio.
        int logoId = getResources().getIdentifier("logo1", "drawable", getPackageName());
        if (logoId != 0) {
            logo.setImageResource(logoId);
            logo.setAlpha(0f);
            logo.setScaleX(0.85f);
            logo.setScaleY(0.85f);
            logo.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(900L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            logo.setVisibility(View.GONE);
        }

        studio.setAlpha(0f);
        studio.animate().alpha(1f).setStartDelay(500L).setDuration(700L).start();

        // Un appui permet de passer l'animation.
        root.setOnClickListener(v -> openHome());
        handler.postDelayed(goNext, TOTAL_MS);
    }

    private void openHome() {
        if (launched) {
            return;
        }
        launched = true;
        handler.removeCallbacks(goNext);
        startActivity(new Intent(this, MainActivity.class));
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(goNext);
        super.onDestroy();
    }
}
