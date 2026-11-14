package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class EditorActivity extends Activity {
    private static final int REQ_IMAGE = 11;
    private PaintView paint;
    private ImageButton btnBrush, btnEraser, btnHand, btnColor;
    private final float[] hsv = {0f, 0f, 0f};
    private AlertDialog layersDialog;

    private interface Change { void on(int p); }

    private static SeekBar.OnSeekBarChangeListener seek(final Change c) {
        return new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { c.on(p); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        };
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_editor);
        paint = (PaintView) findViewById(R.id.paint);
        btnBrush = (ImageButton) findViewById(R.id.btnBrush);
        btnEraser = (ImageButton) findViewById(R.id.btnEraser);
        btnHand = (ImageButton) findViewById(R.id.btnHand);
        btnColor = (ImageButton) findViewById(R.id.btnColor);

        SeekBar sz = (SeekBar) findViewById(R.id.seekSize);
        sz.setMax(299);
        sz.setProgress((int) paint.size - 1);
        sz.setOnSeekBarChangeListener(seek(p -> paint.size = p + 1));
        SeekBar op = (SeekBar) findViewById(R.id.seekOpacity);
        op.setMax(100);
        op.setProgress(100);
        op.setOnSeekBarChangeListener(seek(p -> paint.opacity = Math.max(0.03f, p / 100f)));

        btnBrush.setOnClickListener(v -> {
            if (paint.tool == PaintView.TOOL_BRUSH) showBrushes();
            else { paint.tool = PaintView.TOOL_BRUSH; refreshTools(); }
        });
        btnEraser.setOnClickListener(v -> { paint.tool = PaintView.TOOL_ERASER; refreshTools(); });
        btnHand.setOnClickListener(v -> { paint.tool = PaintView.TOOL_HAND; refreshTools(); });
        btnHand.setOnLongClickListener(v -> { paint.resetView(); return true; });
        btnColor.setOnClickListener(v -> showColor());
        findViewById(R.id.btnLayers).setOnClickListener(v -> showLayers());
        findViewById(R.id.btnUndo).setOnClickListener(v -> paint.undo());
        findViewById(R.id.btnRedo).setOnClickListener(v -> paint.redo());
        findViewById(R.id.btnSave).setOnClickListener(v -> save());
        updateColorButton();
        refreshTools();
    }

    private void refreshTools() {
        btnBrush.setAlpha(paint.tool == PaintView.TOOL_BRUSH ? 1f : 0.45f);
        btnEraser.setAlpha(paint.tool == PaintView.TOOL_ERASER ? 1f : 0.45f);
        btnHand.setAlpha(paint.tool == PaintView.TOOL_HAND ? 1f : 0.45f);
    }

    private void showBrushes() {
        final List<Brush> all = BrushLibrary.all();
        String[] names = new String[all.size()];
        for (int i = 0; i < names.length; i++) names[i] = all.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle("Pinceaux (" + names.length + ")")
                .setItems(names, (d, which) -> paint.brush = all.get(which))
                .show();
    }

    private void updateColorButton() {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(paint.color);
        g.setStroke(dp(2), Color.WHITE);
        g.setSize(dp(32), dp(32));
        btnColor.setImageDrawable(g);
    }

    private void addSlider(LinearLayout root, String label, int max, int value, Change c) {
        TextView t = new TextView(this);
        t.setText(label);
        root.addView(t);
        SeekBar s = new SeekBar(this);
        s.setMax(max);
        s.setProgress(value);
        s.setOnSeekBarChangeListener(seek(c));
        root.addView(s);
    }

    private void showColor() {
        Color.colorToHSV(paint.color, hsv);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(12), dp(20), 0);
        final View prev = new View(this);
        prev.setBackgroundColor(paint.color);
        root.addView(prev, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        final Runnable apply = () -> {
            paint.color = Color.HSVToColor(hsv);
            prev.setBackgroundColor(paint.color);
            updateColorButton();
        };
        addSlider(root, "Teinte", 360, (int) hsv[0], p -> { hsv[0] = p; apply.run(); });
        addSlider(root, "Saturation", 100, (int) (hsv[1] * 100), p -> { hsv[1] = p / 100f; apply.run(); });
        addSlider(root, "Luminosité", 100, (int) (hsv[2] * 100), p -> { hsv[2] = p / 100f; apply.run(); });
        new AlertDialog.Builder(this).setTitle("Couleur").setView(root).setPositiveButton("OK", null).show();
    }

    private ImageButton iconBtn(int res, View.OnClickListener l) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setColorFilter(0xFF9E9E9E);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(48), 1f));
        return b;
    }

    private void showLayers() {
        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), 0);
        final ListView list = new ListView(this);
        final ArrayAdapter<String> ad = new ArrayAdapter<String>(this,
                android.R.layout.simple_list_item_single_choice, new ArrayList<String>());
        list.setAdapter(ad);
        list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));
        TextView t = new TextView(this);
        t.setText("Opacité du calque");
        root.addView(t);
        final SeekBar op = new SeekBar(this);
        op.setMax(100);
        root.addView(op);

        final Runnable refresh = new Runnable() {
            public void run() {
                ad.clear();
                int n = paint.layers.size();
                for (int i = n - 1; i >= 0; i--) {
                    Layer l = paint.layers.get(i);
                    ad.add((l.visible ? "" : "(masqué) ") + l.name + (l.isReference ? " [réf.]" : "")
                            + " - " + Math.round(l.opacity * 100) + "%");
                }
                list.setItemChecked(n - 1 - paint.active, true);
                op.setProgress(Math.round(paint.layers.get(paint.active).opacity * 100));
                paint.invalidate();
            }
        };
        list.setOnItemClickListener((a, v, pos, id) -> {
            paint.active = paint.layers.size() - 1 - pos;
            refresh.run();
        });
        op.setOnSeekBarChangeListener(seek(p -> {
            paint.layers.get(paint.active).opacity = p / 100f;
            paint.invalidate();
        }));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(iconBtn(R.drawable.ic_add, v -> { paint.addLayer(); refresh.run(); }));
        row.addView(iconBtn(R.drawable.ic_copy, v -> { paint.duplicateLayer(); refresh.run(); }));
        row.addView(iconBtn(R.drawable.ic_up, v -> { paint.moveLayer(1); refresh.run(); }));
        row.addView(iconBtn(R.drawable.ic_down, v -> { paint.moveLayer(-1); refresh.run(); }));
        row.addView(iconBtn(R.drawable.ic_eye, v -> {
            Layer l = paint.layers.get(paint.active);
            l.visible = !l.visible;
            refresh.run();
        }));
        row.addView(iconBtn(R.drawable.ic_image, v -> {
            if (layersDialog != null) layersDialog.dismiss();
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            startActivityForResult(i, REQ_IMAGE);
        }));
        row.addView(iconBtn(R.drawable.ic_delete, v -> { paint.deleteLayer(); refresh.run(); }));
        root.addView(row);
        refresh.run();
        layersDialog = new AlertDialog.Builder(this).setTitle("Calques").setView(root)
                .setPositiveButton("OK", null).show();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMAGE && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                paint.importReference(decode(data.getData()));
                Toast.makeText(this, "Image ajoutée comme référence (non exportée)", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Image impossible à ouvrir", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private Bitmap decode(Uri u) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = getContentResolver().openInputStream(u);
        BitmapFactory.decodeStream(in, null, o);
        in.close();
        int ss = 1;
        while (o.outWidth / ss > 2400 || o.outHeight / ss > 2400) ss *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = ss;
        in = getContentResolver().openInputStream(u);
        Bitmap b = BitmapFactory.decodeStream(in, null, o);
        in.close();
        return b;
    }

    private void save() {
        try {
            Bitmap b = paint.export();
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "NASTA_" + System.currentTimeMillis() + ".png");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (Build.VERSION.SDK_INT >= 29) {
                v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NASTA-PAINT");
            }
            Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            OutputStream o = getContentResolver().openOutputStream(u);
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
            o.close();
            b.recycle();
            Toast.makeText(this, "Enregistré dans Images/NASTA-PAINT", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Échec de l'enregistrement", Toast.LENGTH_LONG).show();
        }
    }
}
