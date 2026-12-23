package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Histoires : une liste et un éditeur plein écran. Un fichier texte par histoire (files/stories). */
public class StoryActivity extends Activity {
    private static final int BG = 0xFF1C1C1E, BAR = 0xFF3A3A3C, ACCENT = 0xFF2D9CFF, DIM = 0xFF9A9AA0;
    private File dir;
    private File current;
    private EditText title, body;
    private TextView linkBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(BAR);
        dir = new File(getFilesDir(), "stories");
        dir.mkdirs();
        showList();
        String sf = getIntent().getStringExtra("story");
        if (sf != null && new File(dir, sf).exists()) {
            current = new File(dir, sf);
            showEditor();
            int pg = getIntent().getIntExtra("page", 0);
            if (pg > 0) { goToPage(pg); }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveCurrent();
    }

    @Override
    public void onBackPressed() {
        if (current != null) { showList(); } else { super.onBackPressed(); }
    }

    static File storyDir(android.content.Context c) {
        File d = new File(c.getFilesDir(), "stories");
        d.mkdirs();
        return d;
    }

    static String slurp(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) { break; }
                off += n;
            }
            return new String(buf, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    /** Histoire liée à un projet (fichier .lnk posé à côté du .txt), ou null. */
    static File linkedStory(android.content.Context c, String folder) {
        File[] ls = storyDir(c).listFiles((d, n) -> n.endsWith(".txt.lnk"));
        if (ls == null) { return null; }
        for (File l : ls) {
            if (slurp(l).trim().equals(folder)) {
                File t = new File(l.getPath().substring(0, l.getPath().length() - 4));
                if (t.exists()) { return t; }
            }
        }
        return null;
    }

    /** Texte écrit pour une page : tout ce qui suit « ## Page N » jusqu'au titre suivant. */
    static String pageText(String body, int page) {
        java.util.regex.Pattern h = java.util.regex.Pattern.compile("^##\\s*[Pp]age\\s+(\\d{1,4})\\b.*");
        StringBuilder sb = new StringBuilder();
        boolean in = false;
        for (String line : body.split("\n", -1)) {
            java.util.regex.Matcher m = h.matcher(line);
            if (m.matches()) { in = Integer.parseInt(m.group(1)) == page; continue; }
            if (line.startsWith("##")) { in = false; continue; }
            if (in) { sb.append(line).append('\n'); }
        }
        return sb.toString().trim();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView barButton(String t, View.OnClickListener l) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(ACCENT);
        v.setTextSize(16f);
        v.setPadding(dp(14), dp(14), dp(14), dp(14));
        v.setOnClickListener(l);
        return v;
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundColor(BG);
        return c;
    }

    private LinearLayout topBar() {
        LinearLayout t = new LinearLayout(this);
        t.setBackgroundColor(BAR);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private static String[] split(String raw) {
        int i = raw.indexOf('\n');
        return i < 0 ? new String[]{raw, ""} : new String[]{raw.substring(0, i), raw.substring(i + 1)};
    }

    private String[] read(File f) {
        try {
            byte[] buf = new byte[(int) f.length()];
            try (FileInputStream in = new FileInputStream(f)) {
                int off = 0;
                while (off < buf.length) {
                    int n = in.read(buf, off, buf.length - off);
                    if (n < 0) { break; }
                    off += n;
                }
            }
            return split(new String(buf, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new String[]{"", ""};
        }
    }

    private void saveCurrent() {
        if (current == null || title == null || body == null) { return; }
        String ti = title.getText().toString().replace('\n', ' ').trim();
        String bo = body.getText().toString();
        if (ti.isEmpty() && bo.trim().isEmpty()) { current.delete(); new File(current.getPath() + ".lnk").delete(); return; }
        try (FileOutputStream out = new FileOutputStream(current)) {
            out.write((ti + "\n" + bo).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            // l'enregistrement sera retenté à la prochaine pause
        }
    }

    private static int words(String s) {
        String t = s.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    private void showList() {
        saveCurrent();
        current = null;
        title = null;
        body = null;
        LinearLayout root = column();
        LinearLayout top = topBar();
        top.addView(barButton("‹", v -> finish()));
        TextView t = new TextView(this);
        t.setText("Histoires");
        t.setTextColor(Color.WHITE);
        t.setTextSize(17f);
        top.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(barButton("Nouvelle", v -> {
            current = new File(dir, System.currentTimeMillis() + ".txt");
            showEditor();
        }));
        root.addView(top);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        File[] fs = dir.listFiles((d, n) -> n.endsWith(".txt"));
        if (fs == null || fs.length == 0) {
            TextView e = new TextView(this);
            e.setText("Rien d'écrit pour l'instant. Touche Nouvelle pour commencer.");
            e.setTextColor(DIM);
            e.setTextSize(14f);
            e.setPadding(dp(18), dp(24), dp(18), dp(24));
            list.addView(e);
        } else {
            Arrays.sort(fs, (a, c) -> Long.compare(c.lastModified(), a.lastModified()));
            for (File f : fs) { list.addView(row(f)); }
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private View row(File f) {
        String[] tb = read(f);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(dp(18), dp(12), dp(18), dp(12));
        TextView a = new TextView(this);
        a.setText(tb[0].isEmpty() ? "Sans titre" : tb[0]);
        a.setTextColor(Color.WHITE);
        a.setTextSize(16f);
        a.setSingleLine(true);
        r.addView(a);
        TextView p = new TextView(this);
        p.setText(tb[1].trim().replace('\n', ' '));
        p.setTextColor(DIM);
        p.setTextSize(13f);
        p.setMaxLines(2);
        r.addView(p);
        TextView n = new TextView(this);
        n.setText(words(tb[1]) + " mots");
        n.setTextColor(ACCENT);
        n.setTextSize(11f);
        r.addView(n);
        r.setOnClickListener(v -> { current = f; showEditor(); });
        r.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setMessage("Supprimer cette histoire ?")
                    .setPositiveButton("Supprimer", (d, w) -> { f.delete(); new File(f.getPath() + ".lnk").delete(); showList(); })
                    .setNegativeButton("Annuler", null)
                    .show();
            return true;
        });
        return r;
    }

    private void showEditor() {
        String[] tb = current.exists() ? read(current) : new String[]{"", ""};
        LinearLayout root = column();
        LinearLayout top = topBar();
        top.addView(barButton("‹", v -> showList()));
        title = new EditText(this);
        title.setHint("Titre");
        title.setHintTextColor(DIM);
        title.setTextColor(Color.WHITE);
        title.setTextSize(17f);
        title.setSingleLine(true);
        title.setBackground(null);
        title.setText(tb[0]);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(barButton("Partager", v -> share()));
        root.addView(top);

        body = new EditText(this);
        body.setHint("L'histoire commence ici");
        body.setHintTextColor(DIM);
        body.setTextColor(0xFFF2F2F2);
        body.setTextSize(17f);
        body.setLineSpacing(dp(4), 1f);
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        body.setBackground(null);
        body.setPadding(dp(16), dp(12), dp(16), dp(12));
        body.setText(tb[1]);
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout foot = new LinearLayout(this);
        foot.setBackgroundColor(BAR);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        TextView count = new TextView(this);
        count.setTextColor(DIM);
        count.setTextSize(12f);
        count.setPadding(dp(16), dp(8), dp(8), dp(8));
        foot.addView(count, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        foot.addView(barButton("+ Page", v -> insertPage()));
        linkBtn = barButton("Projet", v -> pickProject());
        foot.addView(linkBtn);
        root.addView(foot);
        refreshLink();
        body.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                count.setText(words(s.toString()) + " mots · " + s.length() + " signes");
            }
        });
        count.setText(words(tb[1]) + " mots · " + tb[1].length() + " signes");
        setContentView(root);
    }

    private void insertPage() {
        if (body == null) { return; }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?m)^##\\s*[Pp]age\\s+(\\d{1,4})").matcher(body.getText());
        int max = 0;
        while (m.find()) { max = Math.max(max, Integer.parseInt(m.group(1))); }
        int at = Math.max(0, body.getSelectionStart());
        body.getText().insert(at, (at > 0 ? "\n\n" : "") + "## Page " + (max + 1) + "\n");
        body.requestFocus();
    }

    private void goToPage(int pg) {
        if (body == null) { return; }
        String t = body.getText().toString();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?m)^##\\s*[Pp]age\\s+" + pg + "\\b.*$").matcher(t);
        int at = m.find() ? m.end() : t.length();
        body.requestFocus();
        body.setSelection(Math.min(at, t.length()));
    }

    private void refreshLink() {
        if (linkBtn == null || current == null) { return; }
        File l = new File(current.getPath() + ".lnk");
        String label = "Projet";
        if (l.exists()) {
            label = "Lié";
            try {
                Project p = new ProjectStore(this).load(slurp(l).trim());
                if (p != null && p.title != null && !p.title.isEmpty()) { label = p.title; }
            } catch (Exception e) {
                // on garde « Lié »
            }
        }
        if (label.length() > 14) { label = label.substring(0, 13) + "…"; }
        linkBtn.setText(label);
    }

    private void pickProject() {
        if (current == null) { return; }
        final java.util.List<Project> ps = new ProjectStore(this).list();
        final String[] names = new String[ps.size() + 1];
        for (int i = 0; i < ps.size(); i++) {
            String t = ps.get(i).title;
            names[i] = t == null || t.isEmpty() ? "Sans titre" : t;
        }
        names[ps.size()] = "Aucun (délier)";
        new AlertDialog.Builder(this).setTitle("Lier à un projet").setItems(names, (d, k) -> {
            File l = new File(current.getPath() + ".lnk");
            if (k == ps.size()) {
                l.delete();
            } else {
                String folder = ps.get(k).folder;
                File[] old = dir.listFiles((dd, n) -> n.endsWith(".txt.lnk"));
                if (old != null) {
                    for (File o2 : old) { if (slurp(o2).trim().equals(folder)) { o2.delete(); } }
                }
                try (FileOutputStream o = new FileOutputStream(l)) {
                    o.write(folder.getBytes(StandardCharsets.UTF_8));
                } catch (Exception e) {
                    // lien non enregistré
                }
            }
            refreshLink();
        }).show();
    }

    private void share() {
        if (title == null || body == null) { return; }
        String ti = title.getText().toString().trim();
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, ti);
        i.putExtra(Intent.EXTRA_TEXT, (ti.isEmpty() ? "" : ti + "\n\n") + body.getText());
        startActivity(Intent.createChooser(i, "Partager"));
    }
}
