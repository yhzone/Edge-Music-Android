package zone.yby.edgemusic;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.util.Locale;

/** Shared settings/lyric-sheet controls corresponding to Core LyricOptions. */
public final class LyricOptionsView extends LinearLayout {
    public interface Changed { void apply(LyricsPane.Style style); }
    private final LyricsPane.Style style;
    private final Changed changed;
    private boolean details;

    public LyricOptionsView(Context context, LyricsPane.Style style, Changed changed) {
        super(context); setOrientation(VERTICAL); this.style = style; this.changed = changed; rebuild();
    }

    private void rebuild() {
        removeAllViews();
        label(R.string.core_lyric_extra);
        choices(new int[]{R.string.core_lyric_original, R.string.core_lyric_translation, R.string.core_lyric_phonetic},
            new int[]{0, 1, 2}, style.secondary, value -> style.secondary = value);
        toggle(R.string.core_lyric_center, 0, style.centered, value -> style.centered = value);
        label(R.string.core_lyric_size);
        choices(new int[]{R.string.core_text_small, R.string.core_text_normal, R.string.core_text_large},
            new int[]{19, 23, 28}, style.size, value -> style.size = value);
        label(R.string.core_lyric_gap);
        choices(new int[]{R.string.core_gap_tight, R.string.core_text_normal, R.string.core_gap_wide},
            new int[]{35, 60, 85}, style.gap, value -> style.gap = value);
        View divider = new View(getContext()); divider.setBackgroundColor(Palette.withAlpha(Ui.colors.muted, 0x33));
        LayoutParams dividerParams = new LayoutParams(-1, Ui.dp(getContext(), 1)); dividerParams.topMargin = Ui.dp(getContext(), 4);
        addView(divider, dividerParams);
        label(R.string.core_settings_motion);
        toggle(R.string.core_lyric_still, R.string.core_lyric_still_hint, style.still, value -> style.still = value);
        if (!style.still && !style.reduceMotion) toggle(R.string.core_lyric_sweep, 0, style.sweep, value -> style.sweep = value);
        if (!style.still) {
            label(R.string.core_spring_title);
            int selected = style.mass == .4 && style.stiffness == 140 && style.damping == 20 ? 0
                : style.mass == .3 && style.stiffness == 200 && style.damping == 15 ? 1
                : style.mass == .22 && style.stiffness == 280 && style.damping == 12 ? 2 : -1;
            choices(new int[]{R.string.core_spring_smooth, R.string.core_text_normal, R.string.core_spring_snappy},
                new int[]{0, 1, 2}, selected, value -> {
                    style.mass = value == 0 ? .4 : value == 2 ? .22 : .3;
                    style.stiffness = value == 0 ? 140 : value == 2 ? 280 : 200;
                    style.damping = value == 0 ? 20 : value == 2 ? 12 : 15;
                });
            TextView tune = Ui.ghost(getContext(), getContext().getString(R.string.core_spring_tune), view -> { details = !details; rebuild(); });
            add(tune);
            if (details) {
                slider(R.string.core_spring_mass, 20, 50, 1, (int) Math.round(style.mass * 100), value -> style.mass = value / 100d);
                slider(R.string.core_spring_strength, 100, 320, 5, (int) style.stiffness, value -> style.stiffness = value);
                slider(R.string.core_spring_damping, 8, 30, 1, (int) style.damping, value -> style.damping = value);
            }
        }
    }

    private interface Choose { void value(int value); }
    private interface Toggle { void value(boolean value); }
    private void label(int resource) { add(Ui.label(getContext(), getContext().getString(resource))); }
    private void add(View child) {
        LayoutParams params = new LayoutParams(-1, -2); params.topMargin = Ui.dp(getContext(), 14); addView(child, params);
    }
    private void choices(int[] resources, int[] values, int selected, Choose action) {
        LinearLayout row = Ui.row(getContext());
        for (int i = 0; i < values.length; i++) {
            final int value = values[i];
            TextView choice = Ui.button(getContext(), getContext().getString(resources[i]), selected == value, view -> {
                action.value(value); changed.apply(style); rebuild();
            });
            choice.setSelected(selected == value);
            choice.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info); info.setCheckable(true); info.setChecked(host.isSelected());
                }
            });
            LayoutParams params = new LayoutParams(0, -2, 1); if (i > 0) params.leftMargin = Ui.dp(getContext(), 8);
            row.addView(choice, params);
        }
        add(row);
    }
    private void toggle(int title, int description, boolean value, Toggle action) {
        LinearLayout box = Ui.column(getContext());
        Switch control = new Switch(getContext()); control.setText(getContext().getString(title));
        control.setTextColor(Ui.colors.ink); control.setTextSize(15); control.setChecked(value);
        control.setOnCheckedChangeListener((button, checked) -> { action.value(checked); changed.apply(style); rebuild(); });
        box.addView(control, new LayoutParams(-1, -2));
        if (description != 0) box.addView(Ui.muted(getContext(), getContext().getString(description), 12));
        add(box);
    }
    private String sliderLabel(int resource, int value) {
        return resource == R.string.core_spring_mass
            ? getContext().getString(resource, String.format(Locale.US, "%.2f", value / 100d))
            : getContext().getString(resource, value);
    }
    private void slider(int resource, int min, int max, int step, int value, Choose action) {
        TextView label = Ui.text(getContext(), sliderLabel(resource, value), 14, Ui.colors.ink, false); add(label);
        SeekBar slider = new SeekBar(getContext()); slider.setMax((max - min) / step); slider.setProgress((value - min) / step);
        slider.setProgressTintList(ColorStateList.valueOf(Ui.colors.accent));
        slider.setContentDescription(label.getText());
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                int current = min + progress * step;
                label.setText(sliderLabel(resource, current)); bar.setContentDescription(label.getText());
                if (user) action.value(current);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { changed.apply(style); }
        });
        addView(slider, new LayoutParams(-1, Ui.dp(getContext(), 36)));
    }
}
