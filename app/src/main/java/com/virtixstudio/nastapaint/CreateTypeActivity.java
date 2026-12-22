package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.IOException;

/** Choix du type de création : manga, illustration ou animation. */
public class CreateTypeActivity extends Activity {

    private int fmtIndex = 0;
    private int fpsIndex = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_type);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        Studio3DActivity.ajouterCarte(this, findViewById(R.id.cardAnimation));

        findViewById(R.id.cardManga).setOnClickListener(v ->
                startActivity(new Intent(CreateTypeActivity.this, MangaModeActivity.class)));

        findViewById(R.id.cardIllustration).setOnClickListener(v -> {
            Intent i = new Intent(CreateTypeActivity.this, ProjectSetupActivity.class);
            i.putExtra(ProjectSetupActivity.EXTRA_KIND, ProjectSetupActivity.KIND_ILLUSTRATION);
            startActivity(i);
        });

        findViewById(R.id.cardAnimation).setOnClickListener(v -> AnimationGallery.show(this, this::showAnimationSetup, this::createExample));
        if (getIntent().getBooleanExtra("anim", false)) findViewById(R.id.cardAnimation).performClick();
    }

    private AnimationFormat fmtCustom;
    private int fpsValue = 12;

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != 91 || res != RESULT_OK || data == null) {
            return;
        }
        int ex = data.getIntExtra("example", -1);
        if (ex >= 0) {
            createExample(ex);
            return;
        }
        String fl = data.getStringExtra("fmt_label");
        fmtCustom = new AnimationFormat(fl == null ? "16:9 HD léger" : fl,
                data.getIntExtra("w", 1280), data.getIntExtra("h", 720));
        fpsValue = data.getIntExtra("fps", 12);
        String nm = data.getStringExtra("name");
        createAnimation(nm == null ? "" : nm.trim());
    }

    private String fmtLabel() {
        AnimationFormat f = fmtCustom != null ? fmtCustom : AnimationFormat.ALL[fmtIndex];
        return "Format : " + f.label + " (" + f.width + "×" + f.height + ")";
    }

    private String fpsLabel() {
        return "Vitesse : " + AnimationFormat.FPS_CHOICES[fpsIndex] + " images/s";
    }

    private LinearLayout.LayoutParams mp(float d) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, (int) (48 * d));
        p.topMargin = (int) (10 * d);
        return p;
    }

    private void showAnimationSetup() {
        if (true) {
            startActivityForResult(new Intent(this, AnimSetupActivity.class), 91);
            return;
        }
        fmtIndex = 0;
        fpsIndex = 1;
        float d = getResources().getDisplayMetrics().density;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * d), (int) (12 * d), (int) (20 * d), 0);

        final EditText name = new EditText(this);
        name.setHint("Nom de l'animation");
        name.setSingleLine(true);
        name.setTextColor(0xFFFFFFFF);
        name.setHintTextColor(0xFF9BA1AA); name.setBackgroundResource(R.drawable.bg_card); name.setPadding((int)(14*d),0,(int)(14*d),0);
        box.addView(name, mp(d));

        final Button fmt = new Button(this);
        fmt.setAllCaps(false); fmt.setBackgroundResource(R.drawable.bg_btn_secondary); fmt.setTextColor(0xFFE8EAED);
        fmt.setText(fmtLabel());
        fmt.setOnClickListener(v -> {
            fmtIndex = (fmtIndex + 1) % AnimationFormat.ALL.length;
            fmt.setText(fmtLabel());
        });
        box.addView(fmt, mp(d));

        final Button spd = new Button(this);
        spd.setAllCaps(false); spd.setBackgroundResource(R.drawable.bg_btn_secondary); spd.setTextColor(0xFFE8EAED);
        spd.setText(fpsLabel());
        spd.setOnClickListener(v -> {
            fpsIndex = (fpsIndex + 1) % AnimationFormat.FPS_CHOICES.length;
            spd.setText(fpsLabel());
        });
        box.addView(spd, mp(d));

        new AlertDialog.Builder(this)
                .setTitle("Nouvelle animation")
                .setView(box)
                .setPositiveButton("Créer", (dlg, w) ->
                        createAnimation(name.getText().toString().trim()))
                .setNeutralButton("Exemple", (dlg, w) -> new AlertDialog.Builder(this).setItems(ExampleAnimation.NOMS, (dd, kind) -> createExample(kind)).show())
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void createAnimation(String title) {
        if (title.isEmpty()) {
            Toast.makeText(this, "Donne un nom à l'animation", Toast.LENGTH_LONG).show();
            return;
        }
        ProjectStore store = new ProjectStore(this);
        if (store.nameExists(Project.TYPE_ANIMATION, title)) {
            Toast.makeText(this, "Ce nom existe déjà", Toast.LENGTH_LONG).show();
            return;
        }
        AnimationFormat f = fmtCustom != null ? fmtCustom : AnimationFormat.ALL[fmtIndex];
        Project p;
        try {
            p = store.create(Project.TYPE_ANIMATION, title, 1, f.width, f.height, f.label);
        } catch (IOException e) {
            Toast.makeText(this, "Nom invalide ou création impossible", Toast.LENGTH_LONG).show();
            return;
        }
        p.fps = fpsValue;
        p.ensureHolds();
        try {
            store.save(p);
        } catch (IOException e) {
            // Vitesse par défaut conservée si l'écriture échoue.
        }

        Intent home = new Intent(this, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Intent anim = new Intent(this, AnimationActivity.class);
        anim.putExtra(AnimationActivity.EXTRA_KEY, p.key());
        startActivity(home);
        startActivity(anim);
        finish();
    }

    private void createExample(int kind) {
        ProjectStore store = new ProjectStore(this);
        String title = "Exemple " + ExampleAnimation.NOMS[kind];
        int k = 2;
        while (store.nameExists(Project.TYPE_ANIMATION, title)) {
            title = "Exemple " + ExampleAnimation.NOMS[kind] + " " + k++;
        }
        Project p;
        try {
            p = ExampleAnimation.create(store, title, kind, getAssets());
        } catch (IOException e) {
            Toast.makeText(this, "Création de l'exemple impossible", Toast.LENGTH_LONG).show();
            return;
        }
        Intent home = new Intent(this, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Intent anim = new Intent(this, AnimationActivity.class);
        anim.putExtra(AnimationActivity.EXTRA_KEY, p.key());
        startActivity(home);
        startActivity(anim);
        finish();
    }
}
