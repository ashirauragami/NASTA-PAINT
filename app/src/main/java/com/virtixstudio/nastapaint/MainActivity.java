package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Écran d'accueil : projets réellement enregistrés, ou bouton + au centre. */
public class MainActivity extends Activity {

    private ProjectStore store;
    private final ExecutorService thumbExecutor = Executors.newSingleThreadExecutor();

    private ScrollView projectScroll;
    private LinearLayout projectList;
    private Button addButton;
    private Button fabAdd;
    private TextView emptyText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        store = new ProjectStore(this);
        projectScroll = findViewById(R.id.projectScroll);
        projectList = findViewById(R.id.projectList);
        addButton = findViewById(R.id.addButton);
        fabAdd = findViewById(R.id.fabAdd);
        emptyText = findViewById(R.id.emptyText);

        View.OnClickListener openCreate = v ->
                startActivity(new Intent(MainActivity.this, CreateTypeActivity.class));
        addButton.setOnClickListener(openCreate);
        fabAdd.setOnClickListener(openCreate);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onDestroy() {
        thumbExecutor.shutdownNow();
        super.onDestroy();
    }

    private void refresh() {
        List<Project> projects = store.list();
        boolean empty = projects.isEmpty();

        addButton.setVisibility(empty ? View.VISIBLE : View.GONE);
        emptyText.setVisibility(empty ? View.VISIBLE : View.GONE);
        projectScroll.setVisibility(empty ? View.GONE : View.VISIBLE);
        fabAdd.setVisibility(empty ? View.GONE : View.VISIBLE);

        projectList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        DateFormat df = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);

        for (final Project p : projects) {
            View item = inflater.inflate(R.layout.item_project, projectList, false);
            final ImageView thumb = item.findViewById(R.id.itemThumb);
            TextView title = item.findViewById(R.id.itemTitle);
            TextView meta = item.findViewById(R.id.itemMeta);

            title.setText(p.title);
            meta.setText(buildMeta(p, df));

            item.setOnClickListener(v -> {
                Intent i = new Intent(MainActivity.this, WorkspaceActivity.class);
                i.putExtra(WorkspaceActivity.EXTRA_KEY, p.key());
                startActivity(i);
            });
            item.setOnLongClickListener(v -> {
                confirmDelete(p);
                return true;
            });

            loadThumbnail(p, thumb);
            projectList.addView(item);
        }
    }

    private String buildMeta(Project p, DateFormat df) {
        StringBuilder sb = new StringBuilder();
        if (Project.TYPE_ILLUSTRATION.equals(p.type)) {
            sb.append(getString(R.string.label_illustration));
            sb.append(" · ").append(getString(R.string.format_info, p.width, p.height));
        } else {
            sb.append(getString(R.string.label_manga_oneshot));
            sb.append(" · ");
            if (p.pageCount == 1) {
                sb.append(getString(R.string.pages_one));
            } else {
                sb.append(getString(R.string.pages_many, p.pageCount));
            }
        }
        sb.append('\n').append(df.format(new Date(p.updatedAt)));
        return sb.toString();
    }

    private void loadThumbnail(final Project p, final ImageView target) {
        final File file = store.pageFile(p, 0);
        if (!file.exists()) {
            return;
        }
        try {
            thumbExecutor.execute(() -> {
                final Bitmap bmp = decodeThumb(file);
                if (bmp != null) {
                    runOnUiThread(() -> target.setImageBitmap(bmp));
                }
            });
        } catch (RuntimeException ignored) {
            // L'activité se ferme : rien à afficher.
        }
    }

    private static Bitmap decodeThumb(File f) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int sample = 1;
            while (o.outWidth / (sample * 2) >= 240 && o.outHeight / (sample * 2) >= 240) {
                sample *= 2;
            }
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            Bitmap raw = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (raw == null) {
                return null;
            }
            Bitmap out = Bitmap.createBitmap(raw.getWidth(), raw.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawColor(Color.WHITE);
            c.drawBitmap(raw, 0f, 0f, null);
            raw.recycle();
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private void confirmDelete(final Project p) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_title)
                .setMessage(getString(R.string.delete_msg, p.title))
                .setPositiveButton(R.string.delete_yes, (d, w) -> {
                    store.delete(p);
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
