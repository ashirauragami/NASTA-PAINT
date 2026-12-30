package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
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
import java.io.InputStream;

/** Nouvelle toile : on choisit une taille, aucun nom demandé. */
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
        TextView photo = tv("Importer une photo  ›", 16, Ui.TEXT);
        photo.setPadding(0, p(14), 0, p(14));
        photo.setOnClickListener(v -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("image/*");
            startActivityForResult(pick, 91);
        });
        list.addView(photo);
        NastaArchive.addRows(this, list, Ui.TEXT);
        PsdImporter.addRow(this, list, Ui.TEXT);
        link("Manga", MangaModeActivity.class);
        linkAnim();
        link3d("Modèle 3D  ›", Project.TYPE_3D, "Studio 3D");
        link3d("Animation 3D  ›", Project.TYPE_ANIM3D, "Animation 3D");
        head("Illustration");
        custom();
        series();
        folder();
        screen("HD (qualité)", 1440, 3200);
        screen("1:1 (2K)", 2048, 2048);
        screen("3:4 (2K)", 1536, 2048);
        screen("9:16 (2K)", 1152, 2048);
        screen("1:1 (SD)", 1280, 1280);
        screen("3:4 (SD)", 768, 1024);
        screen("9:16 (SD)", 720, 1280);
        screen("Bannière", 1500, 500);
        screen("Message", 370, 320);
        screen("Vertical", 690, 4096);
        head("Pour impression");
        paper("Carte postale", 100f, 148f);
        paper("A4", 210f, 297f);
        paper("A5", 148f, 210f);
        paper("B4", 257f, 364f);
        paper("B5", 182f, 257f);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (PsdImporter.onResult(this, request, result, data)) {
            return;
        }
        if (NastaArchive.onResult(this, request, result, data)) {
            return;
        }
        if (request == 92) { animResult(result, data); return; }
        if (request != 91 || result != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        try {
            Bitmap img = load(data.getData());
            double k = Math.min(1.0, Math.sqrt(PageFormat.MAX_PIXELS / ((double) img.getWidth() * img.getHeight())));
            int w = Math.max(PageFormat.MIN_SIDE, (int) (img.getWidth() * k));
            int h = Math.max(PageFormat.MIN_SIDE, (int) (img.getHeight() * k));
            create("Photo", w, h, Bitmap.createScaledBitmap(img, w, h, true));
        } catch (Exception | OutOfMemoryError e) {
            Toast.makeText(this, "Image illisible", Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap load(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri),
                    (dec, info, src) -> {
                        dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int side = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        dec.setTargetSampleSize(Math.max(1, side / 3000));
                    });
        }
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b == null) {
                throw new IOException("image");
            }
            return b;
        }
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
        TextView t = tv(s, 13, Ui.TEXT);
        t.setBackgroundColor(0x33888888);
        t.setPadding(p(10), p(6), p(10), p(6));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = p(16);
        list.addView(t, hp);
    }

    private void series() {
        TextView t = tv("Série (plusieurs pages)  ›", 16, Ui.TEXT);
        t.setPadding(0, p(12), 0, p(12));
        t.setOnClickListener(v -> {
            EditText e = field("Nombre de pages (2 à 100)");
            e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            e.setText("47");
            new android.app.AlertDialog.Builder(this).setTitle("Nouvelle série").setView(e)
                .setPositiveButton("Créer", (d, w) -> {
                    try {
                        int pages = Math.max(2, Math.min(100, Integer.parseInt(e.getText().toString())));
                        int n = 1;
                        while (store.nameExists(Project.TYPE_MANGA_ONESHOT, "Série " + n)) n++;
                        Project pr = store.create(Project.TYPE_MANGA_ONESHOT, "Série " + n, pages,
                                px(257f, 200), px(364f, 200), "B4");
                        startActivity(new Intent(this, WorkspaceActivity.class)
                                .putExtra(WorkspaceActivity.EXTRA_KEY, pr.key()));
                        finish();
                    } catch (IOException | NumberFormatException x) {
                        Toast.makeText(this, R.string.err_create, Toast.LENGTH_LONG).show();
                    }
                }).show();
        });
        list.addView(t);
    }

    private void folder() {
        TextView t = tv("Dossier  ›", 16, Ui.TEXT);
        t.setPadding(0, p(12), 0, p(12));
        t.setOnClickListener(v -> {
            EditText e = field("Nom du dossier");
            new android.app.AlertDialog.Builder(this).setTitle("Nouveau dossier").setView(e)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok, (d, w) -> {
                        String n = e.getText().toString().trim();
                        if (n.isEmpty()) n = "Dossier";
                        android.content.SharedPreferences sp = getSharedPreferences("dossiers", MODE_PRIVATE); java.util.Set<String> s = new java.util.HashSet<>(sp.getStringSet("liste", new java.util.HashSet<String>())); s.add(n); sp.edit().putStringSet("liste", s).apply();
                        Toast.makeText(this, "Dossier créé : " + n, Toast.LENGTH_SHORT).show();
                    }).show();
        });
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
        create(label, w, h, null);
    }

    private void create(String label, int w, int h, Bitmap photo) {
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
            if (photo != null) {
                store.writePage(pr, 0, photo);
            }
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

    private void link3d(String label, String type, String base) {
        TextView t = tv(label, 16, Ui.TEXT);
        t.setPadding(0, p(12), 0, p(12));
        t.setOnClickListener(v -> {
            ProjectStore store = new ProjectStore(this);
            String title = base; int k = 2;
            while (store.nameExists(type, title)) title = base + " " + k++;
            try {
                Project pr = store.create(type, title, 1, 1280, 720, "3D");
                Studio3DActivity.open(this, pr.key());
                finish();
            } catch (IOException e) { Toast.makeText(this, "Création impossible", Toast.LENGTH_LONG).show(); }
        });
        list.addView(t);
    }

    private void linkAnim() {
        TextView t = tv("Animation  ›", 16, Ui.TEXT);
        t.setPadding(0, p(12), 0, p(12));
        t.setOnClickListener(v -> startActivityForResult(new Intent(this, AnimSetupActivity.class), 92));
        list.addView(t);
    }

    private void animResult(int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        ProjectStore store = new ProjectStore(this);
        Project pr;
        int ex = data.getIntExtra("example", -1);
        try {
            if (ex >= 0) {
                String title = "Exemple " + ExampleAnimation.NOMS[ex];
                int k = 2;
                while (store.nameExists(Project.TYPE_ANIMATION, title)) title = "Exemple " + ExampleAnimation.NOMS[ex] + " " + k++;
                pr = ExampleAnimation.create(store, title, ex, getAssets());
            } else {
                String nm = data.getStringExtra("name");
                String title = nm == null ? "" : nm.trim();
                if (title.isEmpty()) { Toast.makeText(this, "Donne un nom à l'animation", Toast.LENGTH_LONG).show(); return; }
                if (store.nameExists(Project.TYPE_ANIMATION, title)) { Toast.makeText(this, "Ce nom existe déjà", Toast.LENGTH_LONG).show(); return; }
                String fl = data.getStringExtra("fmt_label");
                pr = store.create(Project.TYPE_ANIMATION, title, 1, data.getIntExtra("w", 1280), data.getIntExtra("h", 720), fl == null ? "16:9 HD léger" : fl);
                pr.fps = data.getIntExtra("fps", 12);
                pr.ensureHolds();
                try { store.save(pr); } catch (IOException e) { }
            }
        } catch (IOException e) {
            Toast.makeText(this, "Création impossible", Toast.LENGTH_LONG).show();
            return;
        }
        Intent home = new Intent(this, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Intent anim = new Intent(this, AnimationActivity.class);
        anim.putExtra(AnimationActivity.EXTRA_KEY, pr.key());
        startActivity(home);
        startActivity(anim);
        finish();
    }
}
