package com.virtixstudio.nastapaint;
import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.Toast;
import java.io.*;

public class ImportModelActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b == null) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (res == RESULT_OK && data != null) copy(data.getData());
        finish();
    }

    private void copy(Uri u) {
        String msg = "Import impossible";
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            c.moveToFirst();
            String name = c.getString(0).replace("/", "_");
            if (!name.toLowerCase().matches(".*\\.(glb|fbx|obj|dae|stl|ply)")) {
                msg = "Choisis un fichier GLB, FBX, OBJ, DAE, STL ou PLY";
            } else {
                File dir = new File(getFilesDir(), "models");
                dir.mkdirs();
                try (InputStream in = getContentResolver().openInputStream(u);
                     OutputStream out = new FileOutputStream(new File(dir, name))) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                msg = name + " ajouté aux Modèles 3D";
            }
        } catch (Exception ignored) { }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
