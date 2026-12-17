package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class NastaFileActivity extends Activity {
    static final int REQ_PICK = 71, REQ_CAM = 72;
    public static Uri lastVideo;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        float d = getResources().getDisplayMetrics().density;
        int p = (int) (24 * d);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setGravity(Gravity.CENTER);
        root.setPadding(p, p, p, p);
        TextView t = new TextView(this);
        t.setText("NF · Nasta File");
        t.setTextColor(Color.WHITE);
        t.setTextSize(22);
        t.setGravity(Gravity.CENTER);
        root.addView(t);
        root.addView(btn("Importer une vidéo", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("video/*");
            startActivityForResult(i, REQ_PICK);
        }, d));
        root.addView(btn("Capture caméra", v ->
                startActivityForResult(new Intent(MediaStore.ACTION_VIDEO_CAPTURE), REQ_CAM), d));
        NastaArchive.addButtons(this, root, d);
        setContentView(root);
    }

    private Button btn(String s, View.OnClickListener l, float d) {
        Button bt = new Button(this);
        bt.setText(s);
        bt.setTextColor(Color.WHITE);
        bt.setBackgroundColor(0xFF1C1C1C);
        bt.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (56 * d));
        lp.topMargin = (int) (16 * d);
        bt.setLayoutParams(lp);
        return bt;
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (NastaArchive.onResult(this, req, res, data)) {
            return;
        }
        if ((req != REQ_PICK && req != REQ_CAM) || res != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        lastVideo = data.getData();
        Toast.makeText(this, "Vidéo reçue", Toast.LENGTH_SHORT).show();
    }
}
