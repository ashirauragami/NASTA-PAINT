package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Écran d'accueil : œuvres réellement enregistrées, ou bouton + au centre. */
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
        setupBar();

        store = new ProjectStore(this);
        projectScroll = findViewById(R.id.projectScroll);
        projectList = findViewById(R.id.projectList);
        buildFilterBar();
        addButton = findViewById(R.id.addButton);
        fabAdd = findViewById(R.id.fabAdd);
        emptyText = findViewById(R.id.emptyText);

        View.OnClickListener openCreate = v ->
                startActivity(new Intent(MainActivity.this, NewCanvasActivity.class));
        addButton.setOnClickListener(openCreate);
        fabAdd.setOnClickListener(openCreate);
        fabAdd.setVisibility(android.view.View.VISIBLE);
        findViewById(R.id.navNew).setOnClickListener(openCreate);
        findViewById(R.id.navStory).setOnClickListener(v -> startActivity(new Intent(MainActivity.this, StoryActivity.class)));
        findViewById(R.id.navTuto).setOnClickListener(v -> startActivity(new Intent(MainActivity.this, TutorialActivity.class)));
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

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void styleButton(ImageButton b, boolean primary) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(12));
        if (primary) {
            g.setColor(Color.WHITE);
            b.setColorFilter(Color.BLACK);
        } else {
            g.setColor(0xFF000000);
            g.setStroke(dp(2), 0xFFF5F5F5);
            b.setColorFilter(Color.WHITE);
        }
        b.setBackground(g);
    }

    private int filterMode = 0;
    private String currentDossier = "";
    private String searchQuery = "";
    private View filterBar;

    private List<Project> filterProjects(List<Project> in) {
        List<Project> out = new java.util.ArrayList<>();
        for (Project p : in) {
            if (!currentDossier.equals(p.parent)) continue;
            boolean manga = "manga".equals(Project.dirOf(p.type));
            if (filterMode == 1 && !manga) {
                continue;
            }
            if (filterMode == 2 && manga) {
                continue;
            }
            if (!searchQuery.isEmpty()
                    && (p.title == null || !p.title.toLowerCase().contains(searchQuery))) {
                continue;
            }
            out.add(p);
        }
        return out;
    }

    private GradientDrawable pill(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(24));
        g.setColor(fill);
        g.setStroke(dp(1), stroke);
        return g;
    }

    private java.util.List<String> dossierList() {
        java.util.List<String> l = new java.util.ArrayList<>(getSharedPreferences("dossiers", MODE_PRIVATE).getStringSet("liste", new java.util.HashSet<String>()));
        java.util.Collections.sort(l);
        l.add(0, "");
        return l;
    }

    private String[] dossierLabels(java.util.List<String> l) {
        String[] a = new String[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = i == 0 ? "Hors dossier" : l.get(i);
        return a;
    }

    private void showDossiers() {
        final java.util.List<String> l = dossierList();
        new android.app.AlertDialog.Builder(this).setTitle("Dossiers").setItems(dossierLabels(l), (d, w) -> { currentDossier = l.get(w); refresh(); }).show();
    }

    private void moveTo(final Project p) {
        final java.util.List<String> l = dossierList();
        new android.app.AlertDialog.Builder(this).setTitle("Déplacer dans").setItems(dossierLabels(l), (d, w) -> {
            p.parent = l.get(w);
            try { store.save(p); } catch (java.io.IOException x) { }
            refresh();
        }).show();
    }

    private void styleChips(TextView[] cs) {
        for (int i = 0; i < cs.length; i++) {
            boolean on = i == filterMode;
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(24));
            g.setColor(on ? 0xFF4C8DF6 : 0xFF1C1E23);
            g.setStroke(dp(1), on ? 0xFF4C8DF6 : 0xFF34383F);
            cs[i].setBackground(g);
            cs[i].setTextColor(on ? 0xFFFFFFFF : 0xFF9BA1AA);
        }
    }

    private void buildFilterBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        android.widget.EditText ed = new android.widget.EditText(this);
        ed.setHint("Rechercher");
        ed.setHintTextColor(0xFF9BA1AA);
        ed.setTextColor(0xFFFFFFFF);
        ed.setTextSize(14);
        ed.setSingleLine(true);
        ed.setBackground(pill(0xFF1C1E23, 0xFF34383F)); ed.setGravity(android.view.Gravity.CENTER_VERTICAL);
        ed.setPadding(dp(18), 0, dp(18), 0);
        ed.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            public void onTextChanged(CharSequence s, int a, int b, int n) {}
            public void afterTextChanged(android.text.Editable s) {
                searchQuery = s.toString().trim().toLowerCase();
                refresh();
            }
        });
        bar.addView(ed, new LinearLayout.LayoutParams(-1, dp(44)));
        LinearLayout chips = new LinearLayout(this);
        String[] names = {"Tout", "Manga", "Illustration", "Dossiers"};
        final TextView[] cs = new TextView[4];
        for (int i = 0; i < 4; i++) {
            final int mode = i;
            TextView chip = new TextView(this);
            chip.setText(names[i]);
            chip.setTextSize(13);
            chip.setPadding(dp(16), dp(8), dp(16), dp(8));
            chip.setOnClickListener(v -> {
                if (mode == 3) { showDossiers(); return; } filterMode = mode;
                styleChips(cs);
                refresh();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(8);
            chips.addView(chip, lp);
            cs[i] = chip;
        }
        styleChips(cs);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.topMargin = dp(8);
        bar.addView(chips, cp);
        LinearLayout par = (LinearLayout) projectScroll.getParent();
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.bottomMargin = dp(10);
        par.addView(bar, par.indexOfChild(projectScroll), bp);
        filterBar = bar;
    }

    private void refresh() {
        List<Project> projects = store.list();
        boolean empty = projects.isEmpty();
        projects = filterProjects(projects);
        shownList = projects;
        filterBar.setVisibility(empty ? View.GONE : View.VISIBLE);

        addButton.setVisibility(empty ? View.VISIBLE : View.GONE);
        emptyText.setVisibility(empty ? View.VISIBLE : View.GONE);
        projectScroll.setVisibility(empty ? View.GONE : View.VISIBLE);
        fabAdd.setVisibility(View.GONE);

        projectList.removeAllViews();
        if (!projects.isEmpty()) {
            final Project cLast = projects.get(0);
            float dd = getResources().getDisplayMetrics().density;
            LinearLayout cBanner = new LinearLayout(this);
            cBanner.setOrientation(LinearLayout.HORIZONTAL);
            cBanner.setGravity(android.view.Gravity.CENTER_VERTICAL);
            cBanner.setBackgroundResource(R.drawable.bg_card);
            cBanner.setPadding((int) (10 * dd), (int) (10 * dd), (int) (10 * dd), (int) (10 * dd));
            ImageView cThumb = new ImageView(this);
            cThumb.setBackgroundColor(0xFFFFFFFF);
            cThumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
            cBanner.addView(cThumb, new LinearLayout.LayoutParams((int) (56 * dd), (int) (72 * dd)));
            LinearLayout cCol = new LinearLayout(this);
            cCol.setOrientation(LinearLayout.VERTICAL);
            TextView cT1 = new TextView(this);
            cT1.setText("Continuer");
            cT1.setTextColor(0xFF4C8DF6);
            cT1.setTextSize(12);
            TextView cT2 = new TextView(this);
            cT2.setText(cLast.title);
            cT2.setTextColor(0xFFFFFFFF);
            cT2.setTextSize(16);
            cT2.setSingleLine(true);
            cCol.addView(cT1);
            cCol.addView(cT2);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, -2, 1f);
            cLp.leftMargin = (int) (12 * dd);
            cBanner.addView(cCol, cLp);
            LinearLayout.LayoutParams cLp2 = new LinearLayout.LayoutParams(-1, -2);
            cLp2.setMargins((int) (4 * dd), (int) (4 * dd), (int) (4 * dd), (int) (12 * dd));
            projectList.addView(cBanner, cLp2);
            loadThumbnail(cLast, cThumb);
            cBanner.setOnClickListener(v -> openProject(cLast));
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        DateFormat df = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);

        float d = getResources().getDisplayMetrics().density;
        LinearLayout row = null;
        int idx = 0;
        for (final Project p : projects) {
            if (idx % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                projectList.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            idx++;
            View item = inflater.inflate(R.layout.item_artwork, row, false);
            final ImageView thumb = item.findViewById(R.id.artThumb);
            TextView title = item.findViewById(R.id.artTitle);
            TextView meta = item.findViewById(R.id.artMeta);
            ImageButton btnEdit = item.findViewById(R.id.artEdit);
            ImageButton btnTime = item.findViewById(R.id.artTime);
            final ImageButton btnMenu = item.findViewById(R.id.artMenu);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins((int) (4 * d), 0, (int) (4 * d), (int) (8 * d));
            item.setLayoutParams(lp);
            item.setPadding((int) (6 * d), (int) (6 * d), (int) (6 * d), (int) (6 * d));
            thumb.getLayoutParams().height = (int) (150 * d);
            title.setTextSize(14);
            meta.setTextSize(11);
            item.setTag(p.key());
decorateManga(item, thumb, p, d);

            styleButton(btnEdit, true);
            styleButton(btnTime, false);
            styleButton(btnMenu, false);

            title.setText(p.title);
            meta.setText(buildMeta(p, df));

            btnEdit.setOnClickListener(v -> openProject(p));
            btnTime.setOnClickListener(v -> startTimelapse(p));
            btnMenu.setOnClickListener(v -> showMenu(btnMenu, p));
            item.setOnClickListener(v -> showArtPanel(p));
            item.setOnLongClickListener(v -> {
                new android.app.AlertDialog.Builder(this).setItems(new String[]{"Déplacer dans un dossier", "Supprimer"}, (dg, w) -> { if (w == 0) moveTo(p); else confirmDelete(p); }).show();
                return true;
            });

            loadThumbnail(p, thumb);
            row.addView(item);
        }
        if (row != null && idx % 2 == 1) {
            View spacer = new View(this);
            row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        }
        applySelection();
        updateBar();
    }

    private List<Project> shownList = new java.util.ArrayList<>();
    private int panelIdx;
    private android.app.Dialog panel;

    private Bitmap grandeImage(Project p) {
        String f = store.pageFile(p, 0).getPath();
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(f, o);
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / s > 2048) s *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = s;
        return android.graphics.BitmapFactory.decodeFile(f, o);
    }

    private void showArtPanel(Project start) {
        if (shownList.isEmpty()) { openProject(start); return; }
        panelIdx = Math.max(0, shownList.indexOf(start));
        final float dd = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (16 * dd), (int) (16 * dd), (int) (16 * dd), (int) (16 * dd));
        box.setBackgroundColor(0xFF1A1A1A);
        final ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        box.addView(img, new LinearLayout.LayoutParams(-1, 0, 1f));
        final TextView head = new TextView(this);
        head.setTextColor(Color.WHITE);
        head.setTextSize(16);
        head.setGravity(android.view.Gravity.CENTER);
        box.addView(head);
        final TextView sub = new TextView(this);
        sub.setTextColor(0xFFAAAAAA);
        sub.setTextSize(12);
        sub.setGravity(android.view.Gravity.CENTER);
        sub.setPadding(0, 0, 0, (int) (10 * dd));
        box.addView(sub);
        int[] order = {1, 2, 0};
        int[] icons = {R.drawable.ic_art_edit, R.drawable.ic_art_play, R.drawable.ic_art_menu};
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER);
        for (int i = 0; i < 3; i++) {
            final int act = order[i];
            ImageButton bt = new ImageButton(this);
            bt.setImageResource(icons[act]);
            bt.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            bt.setBackgroundColor(Color.TRANSPARENT);
            bt.setPadding((int) (8 * dd), (int) (8 * dd), (int) (8 * dd), (int) (8 * dd));
            bt.setOnClickListener(v -> {
                Project cur = shownList.get(panelIdx);
                panel.dismiss();
                if (act == 0) {
                    openProject(cur);
                } else if (act == 1) {
                    playOrTimelapse(cur);
                } else {
                    View anc = getWindow().getDecorView().findViewWithTag(cur.key());
                    showMenu(anc != null ? anc : getWindow().getDecorView(), cur);
                }
            });
            row.addView(bt, new LinearLayout.LayoutParams(0, (int) (48 * dd), 1f));
        }
        box.addView(row);
        final Runnable show = () -> {
            Project cur = shownList.get(panelIdx);
            img.setImageBitmap(grandeImage(cur));
            head.setText(cur.title);
            sub.setText((panelIdx + 1) + " / " + shownList.size());
        };
        show.run();
        final android.view.GestureDetector gd = new android.view.GestureDetector(this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(android.view.MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float vx, float vy) {
                        if (e1 == null || e2 == null || Math.abs(vx) < Math.abs(vy)
                                || Math.abs(e2.getX() - e1.getX()) < 80 * dd) {
                            return false;
                        }
                        int n = panelIdx + (vx < 0 ? 1 : -1);
                        if (n >= 0 && n < shownList.size()) {
                            panelIdx = n;
                            show.run();
                        }
                        return true;
                    }
                });
        box.setOnTouchListener((v, e) -> gd.onTouchEvent(e));
        img.setOnTouchListener((v, e) -> gd.onTouchEvent(e));
        panel = new android.app.Dialog(this);
        panel.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        panel.setContentView(box);
        panel.show();
        panel.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF1A1A1A));
        panel.getWindow().getDecorView().setPadding(0, 0, 0, 0);
        panel.getWindow().setLayout(-1, -1);
    }

    private void openProject(Project p) {
        if (Project.TYPE_3D.equals(p.type) || Project.TYPE_ANIM3D.equals(p.type)) { Studio3DActivity.open(MainActivity.this, p.key()); return; }
selectedKey = p.key();
        Intent i = new Intent(MainActivity.this, WorkspaceActivity.class);
        i.putExtra(WorkspaceActivity.EXTRA_KEY, p.key());
        startActivity(i);
    }

    // ------------------------------------------------------------------
    // Time-lapse
    // ------------------------------------------------------------------

    private void playOrTimelapse(Project p) {
        if (Project.TYPE_3D.equals(p.type) || Project.TYPE_ANIM3D.equals(p.type)) { Studio3DActivity.open(MainActivity.this, p.key()); return; }
        if (Project.TYPE_ANIMATION.equals(p.type)) {
            Intent i = new Intent(MainActivity.this, WorkspaceActivity.class);
            i.putExtra(WorkspaceActivity.EXTRA_KEY, p.key());
            i.putExtra("autoplay", true);
            startActivity(i);
        } else {
            startTimelapse(p);
        }
    }

    private void startTimelapse(final Project p) {
        if (p.pageCount <= 1) {
            openTimelapse(p, 0);
            return;
        }
        String[] items = new String[p.pageCount];
        for (int i = 0; i < items.length; i++) {
            items[i] = "Page " + (i + 1);
        }
        new AlertDialog.Builder(this)
                .setTitle("Time-lapse : quelle page ?")
                .setItems(items, (d, which) -> openTimelapse(p, which))
                .show();
    }

    private void openTimelapse(Project p, int page) {
        Intent i = new Intent(this, TimelapseActivity.class);
        i.putExtra(TimelapseActivity.EXTRA_KEY, p.key());
        i.putExtra(TimelapseActivity.EXTRA_PAGE, page);
        startActivity(i);
    }

    // ------------------------------------------------------------------
    // Menu ☰ : supprimer, partager, informations
    // ------------------------------------------------------------------

    private void showMenu(View anchor, final Project p) {
        PopupMenu pm = new PopupMenu(this, anchor);
        android.text.SpannableString del = new android.text.SpannableString("Supprimer");
        del.setSpan(new android.text.style.ForegroundColorSpan(0xFF3B82F6), 0, del.length(), 0);
        pm.getMenu().add(0, 1, 0, del);
        pm.getMenu().add(0, 2, 1, "Partager");
        pm.getMenu().add(0, 4, 2, "Enregistrer sur l'appareil");
pm.getMenu().add(0, 5, 3, "Enregistrer le time-lapse (vidéo)");
        pm.getMenu().add(0, 3, 3, "Informations sur l'œuvre");
        pm.getMenu().add(0, 6, 4, "Renommer");
        pm.getMenu().add(0, 9, 4, "Dupliquer");
        pm.getMenu().add(0, 8, 5, "Virtix Comics");
        pm.setOnMenuItemClickListener(mi -> {
            int id = mi.getItemId();
            if (id == 1) {
                confirmDelete(p);
            } else if (id == 9) {
                duplicateProject(p);
            } else if (id == 6) {
                renameProject(p);
            } else if (id == 8) {
                Links.open(this, "comics");
            } else if (id == 5) {
                startTimelapseExport(p);
            } else if (id == 4) {
                saveToDevice(p);
            } else if (id == 2) {
                shareProject(p);
            } else {
                showInfo(p);
            }
            return true;
        });
        pm.show();
    }

    private void renameProject(final Project p) {
        final android.widget.EditText in = new android.widget.EditText(this);
        in.setSingleLine(true);
        in.setText(p.title);
        new AlertDialog.Builder(this)
                .setTitle("Renommer")
                .setView(in)
                .setPositiveButton("OK", (d, w) -> {
                    String t = in.getText().toString().trim();
                    if (t.length() > 0) {
                        p.title = t;
                        try { store.save(p); } catch (Exception e) { }
                        refresh();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void duplicateProject(final Project p) {
        try {
            store.duplicate(p);
            Toast.makeText(this, "Œuvre dupliquée", Toast.LENGTH_SHORT).show();
            refresh();
        } catch (java.io.IOException e) {
            Toast.makeText(this, "Duplication impossible", Toast.LENGTH_SHORT).show();
        }
    }

    private HomeViews.Icon barPlay, barEdit, barMore;
    private View barMoreCell;

    private Project selectedProject() {
        if (selectedKey == null) { return null; }
        for (Project q : store.list()) {
            if (selectedKey.equals(q.key())) { return q; }
        }
        return null;
    }

    private void updateBar() {
        if (barPlay == null) { return; }
        float a = selectedKey != null ? 1f : 0.4f;
        barPlay.setAlpha(a);
        barEdit.setAlpha(a);
        barMore.setAlpha(a);
    }

    private View barCell(HomeViews.Icon ic, View.OnClickListener l) {
        float d = getResources().getDisplayMetrics().density;
        android.widget.FrameLayout cell = new android.widget.FrameLayout(this);
        cell.addView(ic, new android.widget.FrameLayout.LayoutParams((int) (26 * d), (int) (26 * d), android.view.Gravity.CENTER));
        cell.setOnClickListener(l);
        return cell;
    }

    private void setupBar() {
        float d = getResources().getDisplayMetrics().density;
        View old = findViewById(R.id.navGallery);
        if (old != null) { ((View) old.getParent()).setVisibility(View.GONE); }
        int w = 0xFFFFFFFF;
        HomeViews.Icon globe = new HomeViews.Icon(this, HomeViews.Icon.GLOBE).tint(w);
        HomeViews.Icon plus = new HomeViews.Icon(this, HomeViews.Icon.PLUS).tint(w);
        barPlay = new HomeViews.Icon(this, HomeViews.Icon.PLAY).tint(w);
        barEdit = new HomeViews.Icon(this, HomeViews.Icon.PENCIL).tint(w);
        barMore = new HomeViews.Icon(this, HomeViews.Icon.DOTS).tint(w);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFF000000);
        bar.addView(barCell(globe, v -> Links.open(this, "comics")), new LinearLayout.LayoutParams(0, -1, 1f));
        bar.addView(barCell(plus, v -> findViewById(R.id.navNew).performClick()), new LinearLayout.LayoutParams(0, -1, 1f));
        bar.addView(barCell(barPlay, v -> { Project p = selectedProject(); if (p != null) { playOrTimelapse(p); } }), new LinearLayout.LayoutParams(0, -1, 1f));
        barMoreCell = barCell(barMore, v -> { Project p = selectedProject(); if (p != null) { showMenu(barMoreCell, p); } });
        bar.addView(barMoreCell, new LinearLayout.LayoutParams(0, -1, 1f));
        bar.addView(barCell(barEdit, v -> { Project p = selectedProject(); if (p != null) { openProject(p); } }), new LinearLayout.LayoutParams(0, -1, 1f));
        android.view.ViewGroup content = (android.view.ViewGroup) findViewById(android.R.id.content);
        ((android.widget.FrameLayout) content.getChildAt(0)).addView(bar, new android.widget.FrameLayout.LayoutParams(-1, (int) (60 * d), android.view.Gravity.BOTTOM));
        updateBar();
    }

    private Project pendingSave;

    private String selectedKey;

    private void startTimelapseExport(final Project p) {
        if (p.pageCount <= 1) {
            openTimelapseExport(p, 0);
            return;
        }
        String[] items = new String[p.pageCount];
        for (int i = 0; i < items.length; i++) {
            items[i] = "Page " + (i + 1);
        }
        new AlertDialog.Builder(this)
                .setTitle("Enregistrer le time-lapse : quelle page ?")
                .setItems(items, (dd, which) -> openTimelapseExport(p, which))
                .show();
    }

    private void openTimelapseExport(Project p, int page) {
        Intent i = new Intent(this, TimelapseActivity.class);
        i.putExtra(TimelapseActivity.EXTRA_KEY, p.key());
        i.putExtra(TimelapseActivity.EXTRA_PAGE, page);
        i.putExtra("export", true);
        startActivity(i);
    }

    private void decorateManga(View item, ImageView thumb, Project p, float d) {
        if (!"manga".equals(Project.dirOf(p.type))) {
            return;
        }
        android.view.ViewGroup parent = (android.view.ViewGroup) thumb.getParent();
        int index = parent.indexOfChild(thumb);
        android.view.ViewGroup.LayoutParams lp = thumb.getLayoutParams();
        parent.removeView(thumb);

        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setLayoutParams(lp);
        int folder = 0xFFFFFFFF;

        View body = new View(this);
        android.graphics.drawable.GradientDrawable gb =
                new android.graphics.drawable.GradientDrawable();
        gb.setColor(folder);
        gb.setCornerRadii(new float[]{0, 0, 8 * d, 8 * d, 8 * d, 8 * d, 8 * d, 8 * d});
        body.setBackground(gb);
        android.widget.FrameLayout.LayoutParams bp =
                new android.widget.FrameLayout.LayoutParams(-1, -1);
        bp.topMargin = (int) (12 * d);
        box.addView(body, bp);

        View tab = new View(this);
        android.graphics.drawable.GradientDrawable gt =
                new android.graphics.drawable.GradientDrawable();
        gt.setColor(folder);
        gt.setCornerRadii(new float[]{8 * d, 8 * d, 8 * d, 8 * d, 0, 0, 0, 0});
        tab.setBackground(gt);
        android.widget.FrameLayout.LayoutParams tp =
                new android.widget.FrameLayout.LayoutParams((int) (64 * d), (int) (16 * d));
        tp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        box.addView(tab, tp);

        android.widget.FrameLayout.LayoutParams ip =
                new android.widget.FrameLayout.LayoutParams(-1, -1);
        ip.setMargins((int) (6 * d), (int) (18 * d), (int) (6 * d), (int) (6 * d));
        box.addView(thumb, ip);

        TextView badge = new TextView(this);
        badge.setText(p.pageCount + " p.");
        badge.setTextSize(11);
        badge.setTextColor(0xFFFFFFFF);
        badge.setPadding((int) (6 * d), (int) (2 * d), (int) (6 * d), (int) (2 * d));
        android.graphics.drawable.GradientDrawable gk =
                new android.graphics.drawable.GradientDrawable();
        gk.setColor(0xCC000000);
        gk.setCornerRadius(8 * d);
        badge.setBackground(gk);
        android.widget.FrameLayout.LayoutParams kp =
                new android.widget.FrameLayout.LayoutParams(-2, -2);
        kp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.RIGHT;
        kp.setMargins(0, 0, (int) (12 * d), (int) (12 * d));
        box.addView(badge, kp);

        parent.addView(box, index);
    }

    private void applySelection() {
        if (true) {
            return;
        }
        for (int r = 0; r < projectList.getChildCount(); r++) {
            View rowView = projectList.getChildAt(r);
            if (!(rowView instanceof LinearLayout)) { continue; }
            LinearLayout rl = (LinearLayout) rowView;
            for (int c = 0; c < rl.getChildCount(); c++) {
                View it = rl.getChildAt(c);
                Object tag = it.getTag();
                if (tag == null) { continue; }
                boolean sel = tag.equals(selectedKey);
                View edit = it.findViewById(R.id.artEdit);
                if (edit != null) {
                    ((View) edit.getParent()).setVisibility(View.GONE);
                }
                it.setBackgroundColor(sel ? 0xFF400000 : 0xFF000000);
            }
        }
    }

    private void openPreview(Project p) {
        Intent i = new Intent(MainActivity.this, PreviewActivity.class);
        i.putExtra(PreviewActivity.EXTRA_KEY, p.key());
        startActivityForResult(i, 77);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 77 && resultCode == RESULT_OK && data != null) {
            String k = data.getStringExtra(PreviewActivity.EXTRA_MENU);
            if (k == null) {
                return;
            }
            for (Project p : store.list()) {
                if (k.equals(p.key())) {
                    showMenu(fabAdd, p);
                    break;
                }
            }
        }
    }

    private void saveToDevice(final Project p) {
        if (android.os.Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingSave = p;
            requestPermissions(new String[]{
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 77);
            return;
        }

        final ArrayList<File> pages = new ArrayList<>();
        for (int i = 0; i < p.pageCount; i++) {
            File f = store.pageFile(p, i);
            if (f.exists()) {
                pages.add(f);
            }
        }
        if (pages.isEmpty()) {
            Toast.makeText(this, "Rien à enregistrer : dessine d'abord quelque chose.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        final String base = ProjectStore.sanitize(p.title);
        final long stamp = System.currentTimeMillis();
        try {
            thumbExecutor.execute(() -> {
                int ok = 0;
                for (int i = 0; i < pages.size(); i++) {
                    String name = base + (pages.size() > 1 ? "_page" + (i + 1) : "")
                            + "_" + stamp;
                    if (SaveHelper.savePng(MainActivity.this, pages.get(i), name)) {
                        ok++;
                    }
                }
                final int done = ok;
                final int total = pages.size();
                runOnUiThread(() -> Toast.makeText(MainActivity.this,
                        done == total
                                ? "Enregistré dans Pictures/NASTA-PAINT"
                                : "Échec de l'enregistrement (" + done + "/" + total + ")",
                        Toast.LENGTH_LONG).show());
            });
        } catch (RuntimeException ignored) {
            // L'activité se ferme : rien à afficher.
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != 77) {
            return;
        }
        Project p = pendingSave;
        pendingSave = null;
        if (p != null && res.length > 0
                && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            saveToDevice(p);
        } else {
            Toast.makeText(this, "Autorisation refusée : impossible d'enregistrer.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void shareProject(Project p) {
        ArrayList<Uri> uris = new ArrayList<>();
        for (int i = 0; i < p.pageCount; i++) {
            File f = store.pageFile(p, i);
            if (f.exists()) {
                uris.add(new Uri.Builder()
                        .scheme("content")
                        .authority(getPackageName() + ".share")
                        .appendPath(p.typeDir())
                        .appendPath(p.folder)
                        .appendPath(f.getName())
                        .build());
            }
        }
        if (uris.isEmpty()) {
            Toast.makeText(this, "Rien à partager : dessine d'abord quelque chose.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        Intent s;
        if (uris.size() == 1) {
            s = new Intent(Intent.ACTION_SEND);
            s.putExtra(Intent.EXTRA_STREAM, uris.get(0));
        } else {
            s = new Intent(Intent.ACTION_SEND_MULTIPLE);
            s.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        }
        s.setType("image/png");

        ClipData clip = ClipData.newRawUri(p.title, uris.get(0));
        for (int i = 1; i < uris.size(); i++) {
            clip.addItem(new ClipData.Item(uris.get(i)));
        }
        s.setClipData(clip);
        s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(s, "Partager l'œuvre"));
    }

    private void showInfo(final Project p) {
        try {
            thumbExecutor.execute(() -> {
                final String text = buildInfo(p);
                runOnUiThread(() -> {
                    if (isFinishing()) {
                        return;
                    }
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Informations sur l'œuvre")
                            .setMessage(text)
                            .setPositiveButton("OK", null)
                            .show();
                });
            });
        } catch (RuntimeException ignored) {
            // L'activité se ferme : rien à afficher.
        }
    }

    private String buildInfo(Project p) {
        DateFormat df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        File dir = store.projectDir(p);
        long bytes = sizeOf(dir);
        int strokes = countStrokes(new File(dir, "timelapse.log"));

        StringBuilder sb = new StringBuilder();
        sb.append("Titre : ").append(p.title).append('\n');
        sb.append("Type : ");
        if (Project.TYPE_ANIMATION.equals(p.type)) {
            sb.append("Animation");
        } else if (Project.TYPE_ILLUSTRATION.equals(p.type)) {
            sb.append("Illustration");
        } else {
            sb.append("Manga (one shot)");
        }
        sb.append('\n');
        sb.append("Format : ").append(p.width).append(" x ").append(p.height).append(" px\n");
        sb.append(Project.TYPE_ANIMATION.equals(p.type) ? "Images : " : "Pages : ")
                .append(p.pageCount).append('\n');
        if (Project.TYPE_ANIMATION.equals(p.type)) {
            sb.append("Vitesse : ").append(p.fps).append(" images/s\n");
        }
        sb.append("Créée le : ").append(df.format(new Date(p.createdAt))).append('\n');
        sb.append("Modifiée le : ").append(df.format(new Date(p.updatedAt))).append('\n');
        sb.append("Traits enregistrés : ").append(strokes).append('\n');
        sb.append("Taille : ").append(formatSize(bytes));
        return sb.toString();
    }

    private static long sizeOf(File f) {
        if (f.isFile()) {
            return f.length();
        }
        long total = 0;
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                total += sizeOf(c);
            }
        }
        return total;
    }

    private static int countStrokes(File log) {
        if (!log.exists()) {
            return 0;
        }
        int count = 0;
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(
                    new FileInputStream(log), StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.contains("\"a\":\"stroke\"")) {
                    count++;
                }
            }
        } catch (Exception ignored) {
            // On rend ce qui a été compté.
        } finally {
            if (r != null) {
                try {
                    r.close();
                } catch (Exception ignored) {
                    // Rien à faire.
                }
            }
        }
        return count;
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024L * 1024L) {
            return (bytes / 1024L) + " Ko";
        }
        return String.format(Locale.getDefault(), "%.1f Mo", bytes / 1048576.0);
    }

    // ------------------------------------------------------------------
    // Cartes et miniatures
    // ------------------------------------------------------------------

    private String buildMeta(Project p, DateFormat df) {
        StringBuilder sb = new StringBuilder();
        if (Project.TYPE_ANIMATION.equals(p.type)) {
            sb.append(getString(R.string.label_animation));
            sb.append(" · ");
            if (p.pageCount == 1) {
                sb.append(getString(R.string.images_one));
            } else {
                sb.append(getString(R.string.images_many, p.pageCount));
            }
            sb.append(" · ").append(p.fps).append(" i/s");
        } else if (Project.TYPE_ILLUSTRATION.equals(p.type)) {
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
            while (o.outWidth / (sample * 2) >= 480 && o.outHeight / (sample * 2) >= 480) {
                sample *= 2;
            }
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            Bitmap raw = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (raw == null) {
                return null;
            }
            Bitmap out = Bitmap.createBitmap(raw.getWidth(), raw.getHeight(),
                    Bitmap.Config.ARGB_8888);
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
