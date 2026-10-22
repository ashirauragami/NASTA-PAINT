package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Stack;

public class DrawingView extends View {

    private static class Stroke {
        Path path;
        Paint paint;

        Stroke(Path path, Paint paint) {
            this.path = path;
            this.paint = paint;
        }
    }

    private final ArrayList<Stroke> strokes = new ArrayList<>();
    private final Stack<Stroke> undoneStrokes = new Stack<>();

    private Path currentPath;
    private Paint currentPaint;
    private int brushColor = Color.BLACK;
    private float brushSize = 8f;

    public DrawingView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setBackgroundColor(Color.WHITE);
        createPaint();
    }

    private void createPaint() {
        currentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        currentPaint.setColor(brushColor);
        currentPaint.setStyle(Paint.Style.STROKE);
        currentPaint.setStrokeWidth(brushSize);
        currentPaint.setStrokeCap(Paint.Cap.ROUND);
        currentPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setBrushColor(int color) {
        brushColor = color;
        createPaint();
    }

    public void setBrushSize(float size) {
        brushSize = Math.max(1f, Math.min(size, 100f));
        createPaint();
    }

    public void undo() {
        if (!strokes.isEmpty()) {
            undoneStrokes.push(strokes.remove(strokes.size() - 1));
            invalidate();
        }
    }

    public void redo() {
        if (!undoneStrokes.isEmpty()) {
            strokes.add(undoneStrokes.pop());
            invalidate();
        }
    }

    public void clearDrawing() {
        strokes.clear();
        undoneStrokes.clear();
        currentPath = null;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        for (Stroke stroke : strokes) {
            canvas.drawPath(stroke.path, stroke.paint);
        }

        if (currentPath != null) {
            canvas.drawPath(currentPath, currentPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                currentPath = new Path();
                currentPath.moveTo(x, y);
                undoneStrokes.clear();

                Paint savedPaint = new Paint(currentPaint);
                strokes.add(new Stroke(currentPath, savedPaint));

                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (currentPath != null) {
                    for (int i = 0; i < event.getHistorySize(); i++) {
                        currentPath.lineTo(
                            event.getHistoricalX(i),
                            event.getHistoricalY(i)
                        );
                    }

                    currentPath.lineTo(x, y);
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (currentPath != null) {
                    currentPath.lineTo(x, y);
                    currentPath = null;
                    invalidate();
                }
                performClick();
                return true;

            case MotionEvent.ACTION_CANCEL:
                currentPath = null;
                invalidate();
                return true;
        }

        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
EO
cat > app/src/main/res/layout/activity_main.xml <<'EOF'
<?xml version="1.0" encoding="utf-8"?>
<FrameLayout
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="#F8F9FC">

    <TextView
        android:id="@+id/app_title"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_gravity="top|center_horizontal"
        android:layout_marginTop="32dp"
        android:text="NASTA PAINT"
        android:textColor="#171923"
        android:textSize="25sp"
        android:textStyle="bold"
        android:letterSpacing="0.08" />

    <TextView
        android:id="@+id/studio_label"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_gravity="top|center_horizontal"
        android:layout_marginTop="72dp"
        android:text="VIRTIX STUDIO"
        android:textColor="#64748B"
        android:textSize="12sp"
        android:letterSpacing="0.18" />

    <Button
        android:id="@+id/create_drawing_button"
        android:layout_width="82dp"
        android:layout_height="82dp"
        android:layout_gravity="center"
        android:backgroundTint="#2457F5"
        android:elevation="8dp"
        android:text="+"
        android:textColor="#FFFFFF"
        android:textSize="42sp"
        android:stateListAnimator="@null" />

    <TextView
        android:id="@+id/empty_message"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_gravity="bottom|center_horizontal"
        android:layout_marginBottom="38dp"
        android:text="Aucune illustration"
        android:textColor="#64748B"
        android:textSize="15sp" />

</FrameLayout>
