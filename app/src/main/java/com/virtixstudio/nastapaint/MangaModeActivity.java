package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;

/** Choix du type de manga : one shot ou série. */
public class MangaModeActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manga_mode);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        findViewById(R.id.cardOneShot).setOnClickListener(v -> {
            Intent i = new Intent(MangaModeActivity.this, ProjectSetupActivity.class);
            i.putExtra(ProjectSetupActivity.EXTRA_KIND, ProjectSetupActivity.KIND_ONESHOT);
            startActivity(i);
        });

        findViewById(R.id.cardSeries).setOnClickListener(v -> serie());
    }

    private void serie() {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(48, 16, 48, 0);
        android.widget.EditText c = new android.widget.EditText(this), p = new android.widget.EditText(this);
        c.setHint("Nombre de chapitres (1 à 20)");
        p.setHint("Pages par chapitre (2 à 100)");
        c.setInputType(2);
        p.setInputType(2);
        box.addView(c);
        box.addView(p);
        new AlertDialog.Builder(this).setTitle("Nouvelle série").setView(box)
                .setPositiveButton("Créer", (d, w) -> {
                    try {
                        int ch = Math.max(1, Math.min(20, Integer.parseInt(c.getText().toString())));
                        int pages = Math.max(2, Math.min(100, Integer.parseInt(p.getText().toString())));
                        ProjectStore store = new ProjectStore(this);
                        int n = 1;
                        while (store.nameExists(Project.TYPE_MANGA_ONESHOT, "Série " + n + " - Chapitre 1")) n++;
                        Project first = null;
                        for (int i = 1; i <= ch; i++) {
                            Project pr = store.create(Project.TYPE_MANGA_ONESHOT, "Série " + n + " - Chapitre " + i, pages, 2024, 2866, "B4");
                            if (first == null) first = pr;
                        }
                        startActivity(new android.content.Intent(this, WorkspaceActivity.class)
                                .putExtra(WorkspaceActivity.EXTRA_KEY, first.key()));
                        finish();
                    } catch (Exception e) {
                        android.widget.Toast.makeText(this, R.string.err_create, android.widget.Toast.LENGTH_LONG).show();
                    }
                }).setNegativeButton("Annuler", null).show();
    }
}
