package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** LyricsPanel.bar row: 5 bars, 4dp spacing, max 20dp, driven by real audio bands. */
final class RhythmMeterView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float bass, mids, treble;
    private int accent;
    private boolean active = true;
    private int dp(float value) { return Ui.dp(getContext(), value); }

    RhythmMeterView(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
    }

    void setBands(float bass, float mids, float treble) {
        this.bass = bass; this.mids = mids; this.treble = treble;
        invalidate();
    }

    void setAccent(int color) { accent = color; invalidate(); }
    void setActive(boolean value) { active = value; invalidate(); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(resolveSize(dp(5 * 5 + 4 * 4), widthSpec), resolveSize(dp(20), heightSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!active) return;
        float barWidth = dp(5), gap = dp(4), radius = dp(3);
        float startX = (getWidth() - (5 * barWidth + 4 * gap)) / 2f;
        float bottom = getHeight() / 2f + dp(10);
        for (int i = 0; i < 5; i++) {
            float level = RhythmRules.level(i, bass, mids, treble);
            float height = dp(RhythmRules.heightDp(level));
            paint.setColor(accent);
            paint.setAlpha(Math.round(255 * RhythmRules.opacity(level)));
            canvas.drawRoundRect(startX + i * (barWidth + gap), bottom - height,
                startX + i * (barWidth + gap) + barWidth, bottom, radius, radius, paint);
        }
    }
}
