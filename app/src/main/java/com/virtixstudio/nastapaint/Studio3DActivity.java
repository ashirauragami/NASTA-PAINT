package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import java.io.FileOutputStream;

/** Studio 3D / Animation 3D : ouvre le viewer three.js pour un projet. */
public class Studio3DActivity extends Activity {
    public static void open(Context c, String key) {
        Intent i = new Intent(c, Studio3DActivity.class);
        i.putExtra("key", key);
        c.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final ProjectStore store = new ProjectStore(this);
        final Project p = store.load(getIntent().getStringExtra("key"));
        if (p == null) { finish(); return; }
        String mode = Project.TYPE_ANIM3D.equals(p.type) ? "#anim3d" : "#studio3d";
        new ModelHub(this, bmp -> {
            try (FileOutputStream o = new FileOutputStream(store.pageFile(p, 0))) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
            } catch (Exception e) { }
        }).onClose(this::finish).show(mode);
    }
}
