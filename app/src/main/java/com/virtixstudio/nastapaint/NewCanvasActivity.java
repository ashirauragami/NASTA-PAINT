package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;

/** Nouvelle toile façon ibisPaint : on choisit une taille, aucun nom demandé. */
public class NewCanvasActivity extends Activity {
    private static final int[] DPIS = {150, 300, 350, 400, 600};
    private ProjectStore store;
    private LinearLayout list;
    private float d;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        store = new ProjectStore(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(p(16), p(24), p(16), p(24));
        sv.addView(list);
        setContentView(sv);
        list.addView(tv("Nouveau", 22, Ui.TEXT));
        link("Manga", MangaModeActivity.class);
        link("Animation", CreateTypeActivity.class);
        head("Écran");
        screen("1:1 (SD)", 1280, 1280);
        screen("3:4 (SD)", 768, 1024);
        screen("9:16 (SD)", 720, 1280);
        screen("Bannière", 1500, 500);
        head("Papier");
        paper("A4", 210f, 297f);
        paper("A5", 148f, 210f);
        paper("B4", 257f, 364f);
        paper("B5", 182f, 257f);
        head("Personnalisé");
        custom();
    }

    private int p(int v) { return Math.round(v * d); }

    private static int px(float mm, int dpi) { return Math.round(mm / 25.4f * dpi); }

    private TextView tv(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private void head(String s) {
        TextView t = tv(s, 12, Ui.DIM);
        t.setPadding(0, p(22), 0, p(4));
        list.addView(t);
    }

    private void link(final String s, final Class<?> c) {
        TextView t = tv(s + "  ›", 16, Ui.TEXT);
        t.setPadding(0, p(12), 0, p(12));
        t.setOnClickListener(v -> startActivity(new Intent(this, c)));
        list.addView(t);
    }

    private void row(String name, float aw, float ah, TextView size, View extra, final Runnable tap) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, p(8), 0, p(8));
        r.setOnClickListener(v -> tap.run());
        FrameLayout box = new FrameLayout(this);
        View ic = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setStroke(p(1), Ui.DIM);
        ic.setBackground(g);
        float k = 30f / Math.max(aw, ah);
        box.addView(ic, new FrameLayout.LayoutParams(p(Math.round(aw * k)), p(Math.round(ah * k)), Gravity.CENTER));
        r.addView(box, new LinearLayout.LayoutParams(p(36), p(36)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = p(14);
        r.addView(tv(name, 16, Ui.TEXT), lp);
        if (extra != null) {
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-2, -2);
            ep.rightMargin = p(12);
            r.addView(extra, ep);
        }
        r.addView(size);
        list.addView(r);
    }

    private void screen(final String name, final int w, final int h) {
        row(name, w, h, tv(w + " × " + h, 14, Ui.DIM), null, () -> create(name, w, h));
    }

    private void paper(final String name, final float mw, final float mh) {
        final int[] i = {0};
        final TextView size = tv("", 14, Ui.DIM);
        final TextView chip = tv("", 13, Ui.TEXT);
        chip.setPadding(p(10), p(6), p(10), p(6));
        GradientDrawable g = new GradientDrawable();
        g.setStroke(p(1), Ui.DIM);
        chip.setBackground(g);
        final Runnable refresh = () -> {
            int dpi = DPIS[i[0]];
            chip.setText(dpi + " dpi");
            size.setText(px(mw, dpi) + " × " + px(mh, dpi));
        };
        refresh.run();
        chip.setOnClickListener(v -> {
            int n = i[0];
            do { n = (n + 1) % DPIS.length; }
            while ((long) px(mw, DPIS[n]) * px(mh, DPIS[n]) > PageFormat.MAX_PIXELS);
            i[0] = n;
            refresh.run();
        });
        row(name, mw, mh, size, chip, () -> {
            int dpi = DPIS[i[0]];
            create(name + " " + dpi + " dpi", px(mw, dpi), px(mh, dpi));
        });
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Ui.DIM);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setLayoutParams(new LinearLayout.LayoutParams(p(90), -2));
        return e;
    }

    private void custom() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, p(8), 0, p(8));
        final EditText w = field("Largeur");
        final EditText h = field("Hauteur");
        TextView x = tv("×", 16, Ui.DIM);
        x.setPadding(p(10), 0, p(10), 0);
        TextView ok = tv("OK", 15, Ui.BG);
        ok.setBackgroundColor(Ui.TEXT);
        ok.setPadding(p(22), p(10), p(22), p(10));
        ok.setOnClickListener(v -> {
            try {
                create("Personnalisé", Integer.parseInt(w.getText().toString().trim()),
                        Integer.parseInt(h.getText().toString().trim()));
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Entre une largeur et une hauteur", Toast.LENGTH_SHORT).show();
            }
        });
        r.addView(w);
        r.addView(x);
        r.addView(h);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-2, -2);
        op.leftMargin = p(16);
        r.addView(ok, op);
        list.addView(r);
    }

    private void create(String label, int w, int h) {
        if (w < PageFormat.MIN_SIDE || h < PageFormat.MIN_SIDE || (long) w * h > PageFormat.MAX_PIXELS) {
            Toast.makeText(this, "Taille hors limites (200 px minimum, 9 millions de pixels maximum)",
                    Toast.LENGTH_LONG).show();
            return;
        }
        int n = 1;
        while (store.nameExists(Project.TYPE_ILLUSTRATION, "Sans titre " + n)) n++;
        Project pr;
        try {
            pr = store.create(Project.TYPE_ILLUSTRATION, "Sans titre " + n, 1, w, h, label);
        } catch (IOException e) {
            Toast.makeText(this, R.string.err_create, Toast.LENGTH_LONG).show();
            return;
        }
        Intent home = new Intent(this, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Intent ws = new Intent(this, WorkspaceActivity.class);
        ws.putExtra(WorkspaceActivity.EXTRA_KEY, pr.key());
        startActivity(home);
        startActivity(ws);
        finish();
    }
}
