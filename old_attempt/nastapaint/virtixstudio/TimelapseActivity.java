package com.nastapaint.virtixstudio;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

public class TimelapseActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ProjectStore.Data d = ProjectStore.load(this, getIntent().getStringExtra("id"));
        if (d == null) { finish(); return; }
        setContentView(new TV(this, d));
        Toast.makeText(this, "Touche l'écran pour rejouer", Toast.LENGTH_SHORT).show();
    }

    static class TV extends View {
        ProjectStore.Data d;
        int shown = 0, step;
        Handler h = new Handler();
        Runnable tick = new Runnable() {
            public void run() {
                shown += step;
                invalidate();
                if (shown < d.meta.count) h.postDelayed(this, 16);
            }
        };

        TV(Context c, ProjectStore.Data d) {
            super(c);
            this.d = d;
            step = Math.max(1, d.meta.count / 300);
            h.postDelayed(tick, 400);
        }

        @Override
        protected void onDraw(Canvas cv) {
            cv.drawColor(Color.DKGRAY);
            float sw = Math.max(d.meta.w, 1), sh = Math.max(d.meta.h, 1);
            float sc = Math.min(getWidth() / sw, getHeight() / sh);
            cv.save();
            cv.translate((getWidth() - sw * sc) / 2f, (getHeight() - sh * sc) / 2f);
            cv.scale(sc, sc);
            cv.clipRect(0, 0, sw, sh);
            cv.drawColor(Color.WHITE);
            ProjectStore.draw(cv, d.strokes, shown);
            cv.restore();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                h.removeCallbacks(tick);
                shown = 0;
                invalidate();
                h.postDelayed(tick, 400);
            }
            return true;
        }

        @Override
        protected void onDetachedFromWindow() {
            h.removeCallbacks(tick);
            super.onDetachedFromWindow();
        }
    }
}
