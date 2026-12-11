package com.virtixstudio.nastapaint.brushes;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import java.util.Random;

public class BrushRenderer {
    private final Random random = new Random(42L);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public void drawSegment(Canvas canvas, BrushItem brush, int baseColor,
                            float x1, float y1, float x2, float y2) {
        if (canvas == null || brush == null) {
            return;
        }

        float dx = x2 - x1;
        float dy = y2 - y1;
        float dist = (float) Math.hypot(dx, dy);
        float angle = (float) Math.atan2(dy, dx);
        int steps = Math.max(1, (int) (dist / Math.max(2f, brush.spacing)));

        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(baseColor);
        paint.setAlpha(brush.alpha);

        for (int i = 0; i <= steps; i++) {
            float t = (steps == 0) ? 1f : (float) i / steps;
            float cx = x1 + dx * t;
            float cy = y1 + dy * t;

            switch (brush.kind) {
                case TOURBILLON:
                    drawTourbillon(canvas, cx, cy, angle, brush.size, i);
                    break;
                case FEUILLES:
                    drawFeuille(canvas, cx, cy, angle, brush.size, brush.spread);
                    break;
                case POISSONS:
                    drawPoisson(canvas, cx, cy, angle, brush.size, brush.spread);
                    break;
                case PLUIE:
                    drawPluie(canvas, cx, cy, brush.size, brush.spread);
                    break;
                default:
                    drawStandard(canvas, brush, cx, cy, angle);
                    break;
            }
        }
    }

    private void drawTourbillon(Canvas canvas, float cx, float cy, float angle, float size, int step) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, size * 0.12f));
        paint.setStrokeCap(Paint.Cap.ROUND);

        path.reset();
        float startAngle = angle + (step * 0.45f);
        for (int a = 0; a <= 18; a++) {
            float theta = startAngle + (a * 0.35f);
            float r = (size * 0.65f) * (a / 18f);
            float px = cx + (float) Math.cos(theta) * r;
            float py = cy + (float) Math.sin(theta) * r;
            if (a == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        canvas.drawPath(path, paint);
    }

    private void drawFeuille(Canvas canvas, float cx, float cy, float angle, float size, float spread) {
        float ox = cx + (random.nextFloat() - 0.5f) * spread;
        float oy = cy + (random.nextFloat() - 0.5f) * spread;
        float leafAngle = angle + (random.nextFloat() - 0.5f) * 1.4f;
        float len = size * (0.7f + random.nextFloat() * 0.5f);
        float wid = len * 0.45f;

        canvas.save();
        canvas.translate(ox, oy);
        canvas.rotate((float) Math.toDegrees(leafAngle));

        paint.setStyle(Paint.Style.FILL);
        path.reset();
        path.moveTo(-len * 0.5f, 0f);
        path.quadTo(0f, -wid, len * 0.5f, 0f);
        path.quadTo(0f, wid, -len * 0.5f, 0f);
        path.close();
        canvas.drawPath(path, paint);

        canvas.restore();
    }

    private void drawPoisson(Canvas canvas, float cx, float cy, float angle, float size, float spread) {
        float ox = cx + (random.nextFloat() - 0.5f) * spread;
        float oy = cy + (random.nextFloat() - 0.5f) * spread;
        float fishAngle = angle + (random.nextFloat() - 0.5f) * 0.5f;
        float len = size * (0.75f + random.nextFloat() * 0.4f);
        float bodyH = len * 0.32f;

        canvas.save();
        canvas.translate(ox, oy);
        canvas.rotate((float) Math.toDegrees(fishAngle));

        paint.setStyle(Paint.Style.FILL);
        path.reset();
        // Corps
        path.moveTo(len * 0.5f, 0f);
        path.quadTo(0f, -bodyH, -len * 0.25f, 0f);
        path.quadTo(0f, bodyH, len * 0.5f, 0f);
        // Queue
        path.moveTo(-len * 0.25f, 0f);
        path.lineTo(-len * 0.55f, -bodyH * 0.8f);
        path.lineTo(-len * 0.55f, bodyH * 0.8f);
        path.close();
        canvas.drawPath(path, paint);

        canvas.restore();
    }

    private void drawPluie(Canvas canvas, float cx, float cy, float size, float spread) {
        int drops = 2;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, size * 0.08f));
        paint.setStrokeCap(Paint.Cap.ROUND);

        for (int d = 0; d < drops; d++) {
            float rx = cx + (random.nextFloat() - 0.5f) * spread * 1.6f;
            float ry = cy + (random.nextFloat() - 0.5f) * spread * 1.6f;
            float dropLen = size * (0.5f + random.nextFloat() * 0.6f);
            float dxDrop = dropLen * 0.28f;
            float dyDrop = dropLen;
            canvas.drawLine(rx, ry, rx + dxDrop, ry + dyDrop, paint);
        }
    }

    private void drawStandard(Canvas canvas, BrushItem brush, float cx, float cy, float angle) {
        float ox = cx + (random.nextFloat() - 0.5f) * (brush.spread * 0.4f);
        float oy = cy + (random.nextFloat() - 0.5f) * (brush.spread * 0.4f);
        float r = Math.max(1.5f, brush.size * 0.35f);

        if (brush.kind == BrushItem.Kind.CALLIGRAPHIE) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, brush.size * 0.25f));
            float nx = (float) Math.cos(angle + Math.PI / 2.0) * r;
            float ny = (float) Math.sin(angle + Math.PI / 2.0) * r;
            canvas.drawLine(ox - nx, oy - ny, ox + nx, oy + ny, paint);
        } else {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(ox, oy, r, paint);
        }
    }
}
