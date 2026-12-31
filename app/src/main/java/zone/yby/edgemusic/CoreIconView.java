package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Offline, font-independent line icons on a 24-unit viewport.
 * These Canvas geometries approximate SparkUI's Lucide-style SIcon vocabulary;
 * they are not claimed to be the original paths from the compiled SparkUI HAR.
 * Icons are decorative: their containing actionable view supplies its label.
 */
public final class CoreIconView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final String name;
    private final int desiredSize;

    public CoreIconView(Context context, String name, int color, float sizeDp) {
        super(context);
        this.name = name == null ? "" : name;
        desiredSize = Math.max(1, Ui.dp(context, sizeDp));
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);
        setClickable(false);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(resolveSize(desiredSize, widthMeasureSpec),
                resolveSize(desiredSize, heightMeasureSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int save = canvas.save();
        float side = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(),
                getHeight() - getPaddingTop() - getPaddingBottom());
        if (side <= 0) { canvas.restoreToCount(save); return; }
        canvas.translate(getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight() - side) / 2f,
                getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom() - side) / 2f);
        canvas.scale(side / 24f, side / 24f);
        drawIcon(canvas);
        canvas.restoreToCount(save);
    }

    private void drawIcon(Canvas c) {
        switch (name) {
            case "compass":
                circle(c, 12, 12, 10); polygon(c, 16.2f, 7.8f, 14, 14, 7.8f, 16.2f, 10, 10); break;
            case "search":
                circle(c, 10.5f, 10.5f, 7.5f); line(c, 16, 16, 21, 21); break;
            case "user":
                circle(c, 12, 8, 4); path.reset(); path.moveTo(4, 21); path.lineTo(4, 19);
                path.cubicTo(4, 15.7f, 7, 14, 12, 14); path.cubicTo(17, 14, 20, 15.7f, 20, 19);
                path.lineTo(20, 21); c.drawPath(path, paint); break;
            case "settings": drawGear(c); break;
            case "chevron-left": polyline(c, 15, 18, 9, 12, 15, 6); break;
            case "chevron-right": polyline(c, 9, 18, 15, 12, 9, 6); break;
            case "chevron-down": polyline(c, 6, 9, 12, 15, 18, 9); break;
            case "chevron-up": polyline(c, 6, 15, 12, 9, 18, 15); break;
            case "arrow-left": line(c, 20, 12, 4, 12); polyline(c, 11, 5, 4, 12, 11, 19); break;
            case "arrow-right": line(c, 4, 12, 20, 12); polyline(c, 13, 5, 20, 12, 13, 19); break;
            case "folder":
                path.reset(); path.moveTo(3, 7); path.lineTo(3, 18); path.quadTo(3, 20, 5, 20);
                path.lineTo(19, 20); path.quadTo(21, 20, 21, 18); path.lineTo(21, 8);
                path.quadTo(21, 6, 19, 6); path.lineTo(11, 6); path.lineTo(9, 4);
                path.lineTo(5, 4); path.quadTo(3, 4, 3, 7); path.close(); c.drawPath(path, paint); break;
            case "heart-filled": case "heart":
                if ("heart-filled".equals(name)) paint.setStyle(Paint.Style.FILL_AND_STROKE);
                path.reset(); path.moveTo(20.8f, 4.6f);
                path.cubicTo(18.6f, 2.4f, 15, 2.4f, 12, 5.5f);
                path.cubicTo(9, 2.4f, 5.4f, 2.4f, 3.2f, 4.6f);
                path.cubicTo(.9f, 6.9f, 1.2f, 10.4f, 3.5f, 12.7f);
                path.lineTo(12, 21); path.lineTo(20.5f, 12.7f);
                path.cubicTo(22.8f, 10.4f, 23.1f, 6.9f, 20.8f, 4.6f);
                path.close(); c.drawPath(path, paint); break;
            case "cloud":
                path.reset(); path.moveTo(6, 19); path.cubicTo(0, 19, -.6f, 11, 5.1f, 9.5f);
                path.cubicTo(5.2f, 2.2f, 15.7f, 1.2f, 18.2f, 8);
                path.cubicTo(24.9f, 8.3f, 24.6f, 19, 18, 19); path.close(); c.drawPath(path, paint); break;
            case "download":
                polyline(c, 21, 15, 21, 20, 3, 20, 3, 15); line(c, 12, 3, 12, 15);
                polyline(c, 7, 10, 12, 15, 17, 10); break;
            case "clock": circle(c, 12, 12, 10); polyline(c, 12, 6, 12, 12, 16, 14); break;
            case "users":
                circle(c, 9, 7, 4); path.reset(); path.moveTo(2, 21); path.lineTo(2, 18);
                path.cubicTo(2, 12.6f, 16, 12.6f, 16, 18); path.lineTo(16, 21); c.drawPath(path, paint);
                arc(c, 12, 3, 20, 11, -75, 150); path.reset(); path.moveTo(18, 14);
                path.cubicTo(21, 14.4f, 22, 16, 22, 18); path.lineTo(22, 21); c.drawPath(path, paint); break;
            case "play": polygon(c, 6, 3, 21, 12, 6, 21); break;
            case "pause": roundRect(c, 6, 4, 9, 20, .5f); roundRect(c, 15, 4, 18, 20, .5f); break;
            case "skip-back": line(c, 5, 4, 5, 20); polygon(c, 19, 4, 9, 12, 19, 20); break;
            case "skip-forward": line(c, 19, 4, 19, 20); polygon(c, 5, 4, 15, 12, 5, 20); break;
            case "music":
                polyline(c, 9, 18, 9, 5, 21, 3, 21, 16); line(c, 9, 9, 21, 7);
                c.drawOval(new RectF(3, 16, 9, 21), paint); c.drawOval(new RectF(15, 14, 21, 19), paint); break;
            case "list":
                for (int y = 6; y <= 18; y += 6) { dot(c, 3, y, 1); line(c, 8, y, 21, y); } break;
            case "list-music":
                line(c, 4, 6, 15, 6); line(c, 4, 10, 15, 10); line(c, 4, 14, 10, 14);
                polyline(c, 17, 18, 17, 10, 21, 9); c.drawOval(new RectF(11, 16, 17, 21), paint); break;
            case "refresh-cw":
                arc(c, 3, 3, 21, 21, -155, 145); arc(c, 3, 3, 21, 21, 25, 145);
                polyline(c, 21, 3, 21, 9, 15, 9); polyline(c, 3, 21, 3, 15, 9, 15); break;
            case "more-horizontal":
                circle(c, 5, 12, 1); circle(c, 12, 12, 1); circle(c, 19, 12, 1); break;
            case "mic":
                roundRect(c, 9, 2, 15, 14, 3); arc(c, 5, 4, 19, 18, 0, 180);
                line(c, 12, 18, 12, 22); line(c, 8, 22, 16, 22); break;
            case "volume-2":
                polygon(c, 11, 5, 6, 9, 3, 9, 3, 15, 6, 15, 11, 19);
                arc(c, 2, 2, 22, 22, -45, 90); arc(c, 7, 7, 17, 17, -45, 90); break;
            case "moon":
                path.reset(); path.moveTo(21, 12.8f); path.cubicTo(18.9f, 14, 15, 14.1f, 12.5f, 11.6f);
                path.cubicTo(10, 9.1f, 10, 5.2f, 11.2f, 3); path.cubicTo(6.6f, 3.4f, 3, 7.2f, 3, 12);
                path.cubicTo(3, 17, 7, 21, 12, 21); path.cubicTo(16.8f, 21, 20.6f, 17.4f, 21, 12.8f);
                path.close(); c.drawPath(path, paint); break;
            case "sliders-horizontal":
                line(c, 3, 6, 7, 6); line(c, 11, 6, 21, 6); circle(c, 9, 6, 2);
                line(c, 3, 12, 13, 12); line(c, 17, 12, 21, 12); circle(c, 15, 12, 2);
                line(c, 3, 18, 5, 18); line(c, 9, 18, 21, 18); circle(c, 7, 18, 2); break;
            case "palette":
                path.reset(); path.moveTo(12, 3); path.cubicTo(0, 3, 0, 21, 12, 21);
                path.cubicTo(16, 21, 15, 17, 13, 16); path.cubicTo(11, 14, 15, 12, 18, 13);
                path.cubicTo(24, 15, 23, 3, 12, 3); path.close(); c.drawPath(path, paint);
                dot(c, 7.5f, 10, 1); dot(c, 11, 6.8f, 1); dot(c, 15.5f, 7.7f, 1); break;
            case "monitor":
                roundRect(c, 2, 3, 22, 17, 2); line(c, 12, 17, 12, 21); line(c, 8, 21, 16, 21); break;
            case "archive":
                roundRect(c, 3, 3, 21, 7, 1); polyline(c, 5, 7, 5, 21, 19, 21, 19, 7);
                line(c, 10, 12, 14, 12); break;
            case "shield":
                path.reset(); path.moveTo(12, 2); path.lineTo(21, 6); path.lineTo(21, 12);
                path.cubicTo(21, 17, 16, 20.5f, 12, 22); path.cubicTo(8, 20.5f, 3, 17, 3, 12);
                path.lineTo(3, 6); path.close(); c.drawPath(path, paint); break;
            case "info":
                circle(c, 12, 12, 10); line(c, 12, 11, 12, 17); dot(c, 12, 7, 1); break;
            case "activity": polyline(c, 2, 12, 6, 12, 9, 3, 15, 21, 18, 12, 22, 12); break;
            case "hard-drive":
                roundRect(c, 2, 12, 22, 21, 2); polyline(c, 2, 14, 5, 4, 19, 4, 22, 14);
                dot(c, 17, 16.5f, .8f); dot(c, 13, 16.5f, .8f); break;
            case "timer":
                circle(c, 12, 14, 8); line(c, 12, 14, 12, 10); line(c, 9, 2, 15, 2);
                line(c, 12, 2, 12, 6); line(c, 18, 8, 20, 6); break;
            case "x": case "close": line(c, 6, 6, 18, 18); line(c, 6, 18, 18, 6); break;
            case "check": polyline(c, 4, 12, 9, 17, 20, 6); break;
            case "plus": line(c, 12, 5, 12, 19); line(c, 5, 12, 19, 12); break;
            default: break; // Unknown names remain decorative rather than displaying a misleading glyph.
        }
    }

    private void drawGear(Canvas c) {
        path.reset();
        for (int i = 0; i < 48; i++) {
            double angle = Math.PI * 2 * i / 48d - Math.PI / 2;
            float radius = (i % 8 == 0 || i % 8 == 7 || i % 8 == 1) ? 10f : 8f;
            float x = 12 + (float) Math.cos(angle) * radius;
            float y = 12 + (float) Math.sin(angle) * radius;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close(); c.drawPath(path, paint); circle(c, 12, 12, 3);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2) { c.drawLine(x1, y1, x2, y2, paint); }
    private void circle(Canvas c, float x, float y, float radius) { c.drawCircle(x, y, radius, paint); }
    private void arc(Canvas c, float l, float t, float r, float b, float start, float sweep) {
        c.drawArc(new RectF(l, t, r, b), start, sweep, false, paint);
    }
    private void roundRect(Canvas c, float l, float t, float r, float b, float radius) {
        c.drawRoundRect(new RectF(l, t, r, b), radius, radius, paint);
    }
    private void dot(Canvas c, float x, float y, float radius) {
        paint.setStyle(Paint.Style.FILL); circle(c, x, y, radius); paint.setStyle(Paint.Style.STROKE);
    }
    private void polyline(Canvas c, float... coordinates) { drawPolyline(c, false, coordinates); }
    private void polygon(Canvas c, float... coordinates) { drawPolyline(c, true, coordinates); }
    private void drawPolyline(Canvas c, boolean close, float... coordinates) {
        path.reset(); path.moveTo(coordinates[0], coordinates[1]);
        for (int i = 2; i + 1 < coordinates.length; i += 2) path.lineTo(coordinates[i], coordinates[i + 1]);
        if (close) path.close();
        c.drawPath(path, paint);
    }
}
