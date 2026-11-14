package com.nastapaint.virtixstudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

public class ProjectsActivity extends Activity {

    // Nom complet de ton activité de dessin actuelle (change-le si ce n'est pas MainActivity)
    static final String EDITOR = "com.nastapaint.virtixstudio.MainActivity";

    ArrayList<ProjectStore.Meta> items = new ArrayList<>();
    BaseAdapter ad;
    TextView empty;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_projects);
        empty = (TextView) findViewById(R.id.empty);
        ListView lv = (ListView) findViewById(R.id.list);
        findViewById(R.id.btnNew).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openEditor(null); }
        });
        ad = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup parent) {
                if (cv == null) cv = getLayoutInflater().inflate(R.layout.item_project, parent, false);
                final ProjectStore.Meta m = items.get(i);
                ImageView iv = (ImageView) cv.findViewById(R.id.thumb);
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 2;
                Bitmap bm = BitmapFactory.decodeFile(new File(ProjectStore.dir(ProjectsActivity.this, m.id), "image.png").getAbsolutePath(), o);
                iv.setImageBitmap(bm);
                ((TextView) cv.findViewById(R.id.title)).setText(m.name);
                cv.findViewById(R.id.btnEdit).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { openEditor(m.id); }
                });
                cv.findViewById(R.id.btnTime).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        Intent it = new Intent(ProjectsActivity.this, TimelapseActivity.class);
                        it.putExtra("id", m.id);
                        startActivity(it);
                    }
                });
                cv.findViewById(R.id.btnMenu).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { showMenu(v, m); }
                });
                return cv;
            }
        };
        lv.setAdapter(ad);
    }

    @Override
    protected void onResume() {
        super.onResume();
        items.clear();
        items.addAll(ProjectStore.list(this));
        ad.notifyDataSetChanged();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    void openEditor(String id) {
        try {
            Intent it = new Intent();
            it.setClassName(this, EDITOR);
            if (id != null) it.putExtra("project_id", id);
            startActivity(it);
        } catch (Exception e) {
            Toast.makeText(this, "Activité de dessin introuvable : " + EDITOR, Toast.LENGTH_LONG).show();
        }
    }

    void showMenu(View anchor, final ProjectStore.Meta m) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Supprimer");
        pm.getMenu().add(0, 2, 1, "Partager");
        pm.getMenu().add(0, 3, 2, "Informations sur l'œuvre");
        pm.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            public boolean onMenuItemClick(MenuItem mi) {
                if (mi.getItemId() == 1) confirmDelete(m);
                else if (mi.getItemId() == 2) share(m);
                else info(m);
                return true;
            }
        });
        pm.show();
    }

    void confirmDelete(final ProjectStore.Meta m) {
        new AlertDialog.Builder(this)
            .setTitle("Supprimer")
            .setMessage("Supprimer « " + m.name + " » définitivement ?")
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Supprimer", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    ProjectStore.delete(ProjectsActivity.this, m.id);
                    onResume();
                }
            }).show();
    }

    void share(ProjectStore.Meta m) {
        File f = new File(ProjectStore.dir(this, m.id), "image.png");
        Uri u = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
        Intent s = new Intent(Intent.ACTION_SEND);
        s.setType("image/png");
        s.putExtra(Intent.EXTRA_STREAM, u);
        s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(s, "Partager"));
    }

    void info(ProjectStore.Meta m) {
        SimpleDateFormat f = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
        long kb = new File(ProjectStore.dir(this, m.id), "image.png").length() / 1024;
        String t = "Nom : " + m.name
            + "\nCréé le : " + f.format(new Date(m.created))
            + "\nModifié le : " + f.format(new Date(m.modified))
            + "\nDimensions : " + m.w + " x " + m.h + " px"
            + "\nPoints de tracé : " + m.count
            + "\nTaille de l'image : " + kb + " Ko";
        new AlertDialog.Builder(this).setTitle("Informations sur l'œuvre").setMessage(t).setPositiveButton("OK", null).show();
    }
}
