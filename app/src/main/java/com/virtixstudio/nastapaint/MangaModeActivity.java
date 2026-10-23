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

        findViewById(R.id.cardSeries).setOnClickListener(v ->
                new AlertDialog.Builder(MangaModeActivity.this)
                        .setMessage(R.string.soon_series)
                        .setPositiveButton(R.string.ok, null)
                        .show());
    }
}
