package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;

/** Choix du type de création : manga, illustration ou animation. */
public class CreateTypeActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_type);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        findViewById(R.id.cardManga).setOnClickListener(v ->
                startActivity(new Intent(CreateTypeActivity.this, MangaModeActivity.class)));

        findViewById(R.id.cardIllustration).setOnClickListener(v -> {
            Intent i = new Intent(CreateTypeActivity.this, ProjectSetupActivity.class);
            i.putExtra(ProjectSetupActivity.EXTRA_KIND, ProjectSetupActivity.KIND_ILLUSTRATION);
            startActivity(i);
        });

        findViewById(R.id.cardAnimation).setOnClickListener(v -> showInfo(R.string.soon_animation));
    }

    private void showInfo(int messageRes) {
        new AlertDialog.Builder(this)
                .setMessage(messageRes)
                .setPositiveButton(R.string.ok, null)
                .show();
    }
}
