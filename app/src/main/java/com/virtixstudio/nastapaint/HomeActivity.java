package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class HomeActivity extends Activity {
    // Liens à renseigner (vide = "bientôt")
    static final String URL_COMICS = "";
    static final String URL_FACEBOOK = "";
    static final String URL_INSTAGRAM = "";
    static final String URL_X = "";
    static final String URL_SOCIAL4 = "";
    static final String URL_SOCIAL5 = "";
    static final String URL_PRIVACY = "";
    static final String URL_ABOUT = "";

    private float d;

    private int dp(int v) {
        return (int) (v * d);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        String ver = "2.0.9";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(24), dp(64), dp(24), dp(24));

        // Haut : collage + logo
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout collage = new LinearLayout(this);
        collage.addView(stack(2, 1), new LinearLayout.LayoutParams(0, -1, 1f));
        collage.addView(stack(1), new LinearLayout.LayoutParams(0, -1, 1f));
        collage.addView(stack(1, 1), new LinearLayout.LayoutParams(0, -1, 1f));
        top.addView(collage, new LinearLayout.LayoutParams(dp(130), dp(180)));
        LinearLayout logo = new LinearLayout(this);
        logo.setOrientation(LinearLayout.VERTICAL);
        logo.setPadding(dp(18), 0, 0, 0);
        TextView n = new TextView(this);
        n.setText("NASTA");
        n.setTextColor(Color.WHITE);
        n.setTextSize(34);
        n.setTypeface(null, android.graphics.Typeface.BOLD);
        logo.addView(n);
        TextView p = new TextView(this);
        p.setText("Paint " + ver);
        p.setTextColor(0xFFBBBBBB);
        p.setTextSize(14);
        logo.addView(p);
        top.addView(logo);
        col.addView(top);

        col.addView(spacer());

        // Milieu : Galerie + Virtix Comics
        LinearLayout mid = new LinearLayout(this);
        mid.setGravity(Gravity.CENTER);
        View g = bigButton(android.R.drawable.ic_menu_gallery, "Galerie",
                v -> startActivity(new Intent(this, MainActivity.class)));
        View c = bigButton(android.R.drawable.ic_menu_compass, "Virtix Comics", v -> open(URL_COMICS));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.setMargins(dp(24), 0, dp(24), 0);
        mid.addView(g, mp);
        mid.addView(c, mp);
        col.addView(mid);

        col.addView(spacer());

        // Réseaux sociaux
        LinearLayout soc = new LinearLayout(this);
        soc.setGravity(Gravity.CENTER);
        soc.addView(social("f", URL_FACEBOOK));
        soc.addView(social("IG", URL_INSTAGRAM));
        soc.addView(social("X", URL_X));
        soc.addView(social("\u263A", URL_SOCIAL4));
        soc.addView(social("D", URL_SOCIAL5));
        col.addView(soc);

        col.addView(link("Politique de confidentialité", URL_PRIVACY, 20));
        col.addView(link("À propos", URL_ABOUT, 8));

        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // Réglages en haut à droite
        TextView gear = new TextView(this);
        gear.setText("\u2699");
        gear.setTextColor(Color.WHITE);
        gear.setTextSize(28);
        gear.setOnClickListener(v -> Toast.makeText(this, "Réglages bientôt", Toast.LENGTH_SHORT).show());
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        gp.setMargins(0, dp(32), dp(20), 0);
        root.addView(gear, gp);

        setContentView(root);
    }

    private View spacer() {
        return new View(this) {
            { setLayoutParams(new LinearLayout.LayoutParams(1, 0, 1f)); }
        };
    }

    private LinearLayout stack(float... w) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        for (float x : w) {
            View pnl = new View(this);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(0xFF222222);
            gd.setStroke(dp(1), 0xFF888888);
            gd.setCornerRadius(dp(3));
            pnl.setBackground(gd);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, x);
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            s.addView(pnl, lp);
        }
        return s;
    }

    private LinearLayout bigButton(int icon, String label, View.OnClickListener l) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView iv = new ImageView(this);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(0xFF111111);
        gd.setStroke(dp(2), Color.WHITE);
        iv.setBackground(gd);
        iv.setImageResource(icon);
        iv.setColorFilter(Color.WHITE);
        iv.setPadding(dp(26), dp(26), dp(26), dp(26));
        iv.setOnClickListener(l);
        c.addView(iv, new LinearLayout.LayoutParams(dp(96), dp(96)));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13);
        t.setPadding(0, dp(8), 0, 0);
        c.addView(t);
        return c;
    }

    private TextView social(String s, String url) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(16);
        t.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(0xFF111111);
        gd.setStroke(dp(2), Color.WHITE);
        t.setBackground(gd);
        t.setOnClickListener(v -> open(url));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMargins(dp(6), 0, dp(6), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView link(String s, String url, int topMargin) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFBBBBBB);
        t.setTextSize(13);
        t.setPaintFlags(t.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        t.setPadding(0, dp(topMargin), 0, 0);
        t.setOnClickListener(v -> open(url));
        return t;
    }

    private void open(String url) {
        if (url == null || url.isEmpty()) {
            Toast.makeText(this, "Lien bientôt disponible", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }
}
