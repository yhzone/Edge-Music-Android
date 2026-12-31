package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Index.preview / controls. Wrapping controls measure the translated text, not a fixed column count. */
final class AppearancePanel extends LinearLayout {
    interface Change { void select(String key); }
    private final Palette palette;
    private final LinearLayout body;
    private int dp(float value) { return Ui.dp(getContext(), value); }

    AppearancePanel(Context c, Palette colors, String mode, String accent, Change onMode, Change onAccent) {
        super(c);
        palette = colors;
        setOrientation(VERTICAL);
        LinearLayout preview = card(24);
        preview.setGravity(Gravity.CENTER_HORIZONTAL);
        preview.addView(Ui.muted(c,c.getString(R.string.core_preview),14),new LayoutParams(-2,-2));
        preview.addView(Ui.spacer(c,16));
        preview.addView(new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final int[] rings = {126,112,98,84};
            @Override protected void onDraw(Canvas canvas) {
                float center = getWidth() / 2f;
                p.setStyle(Paint.Style.FILL); p.setColor(colors.accent);
                canvas.drawCircle(center,center,center,p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1));
                p.setColor(Palette.withAlpha(colors.surface,71));
                for (int size:rings) canvas.drawCircle(center,center,dp(size-1)/2f,p);
                p.setStyle(Paint.Style.FILL); p.setColor(colors.surface);
                canvas.drawCircle(center,center,dp(28),p);
                p.setColor(colors.accent); canvas.drawCircle(center,center,dp(6),p);
            }
        },new LayoutParams(dp(148),dp(148)));
        preview.addView(Ui.spacer(c,16));
        preview.addView(label(R.string.core_product_name,20),new LayoutParams(-2,-2));
        addView(Ui.spacer(c,16));
        body=card(20);
        item(label(R.string.core_mode,16));
        choices(mode,new String[]{"system","light","dark"},new int[]{R.string.core_system,R.string.core_light,R.string.core_dark},onMode);
        body.addView(Ui.spacer(c,8));
        item(label(R.string.core_accent,16));
        choices(accent,new String[]{"blue","violet","rose","green","orange","red","yellow","none"},
            new int[]{R.string.core_blue,R.string.core_violet,R.string.core_rose,R.string.core_green,R.string.core_accent_orange,
                R.string.core_accent_red,R.string.core_accent_yellow,R.string.core_accent_none},onAccent);
        View divider=new View(c); divider.setBackgroundColor(colors.border);
        body.addView(Ui.spacer(c,20)); body.addView(divider,Ui.lp(-1,dp(1)));
        item(Ui.title(c,c.getString(R.string.core_settings_record),18));
    }
    private LinearLayout card(int padding) {
        LinearLayout card=Ui.column(getContext()); int p=dp(padding);
        card.setPadding(p,p,p,p); card.setBackground(Ui.round(palette.surface,24,getContext()));
        addView(card,Ui.lp(-1,-2)); return card;
    }
    private TextView label(int id, int size) {
        TextView v=Ui.text(getContext(),getContext().getString(id),size,palette.ink,false);
        v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); return v;
    }
    void item(View v) {
        if (body.getChildCount()>0) body.addView(Ui.spacer(getContext(),16));
        body.addView(v,Ui.lp(-1,-2));
    }
    private void choices(String selected,String[] keys,int[] titles,Change change) {
        Flow flow=new Flow(getContext());
        for (int i=0; i<keys.length;i++) {
            String key=keys[i]; boolean on=key.equals(selected);
            TextView b=label(titles[i],14); b.setGravity(Gravity.CENTER); b.setSelected(on);
            b.setPadding(dp(8),0,dp(8),0); b.setMinWidth(dp(36)); b.setMinHeight(dp(36));
            b.setTextColor(on ? palette.secondaryForeground : palette.foreground);
            b.setBackground(Ui.outline(on ? palette.secondary : Color.TRANSPARENT,palette.input,8,getContext()));
            b.setFocusable(true);
            b.setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName("android.widget.ToggleButton");
                    info.setCheckable(true);
                    info.setChecked(on);
                }
            });
            b.setOnClickListener(v -> { if (!on) change.select(key); });
            flow.addView(b,new ViewGroup.LayoutParams(-2,-2));
        }
        item(flow);
    }
    void option(int id,int description,boolean checked,OnClickListener click) {
        Context c=getContext(); boolean card=description!=0;
        LinearLayout row=Ui.row(c); LinearLayout text=Ui.column(c);
        TextView title=label(id,14); title.setTextColor(palette.foreground); text.addView(title);
        if (card) {
            text.addView(Ui.spacer(c,4)); text.addView(Ui.text(c,c.getString(description),14,palette.mutedForeground,false));
            row.setBackground(Ui.outline(checked ? Palette.withAlpha(palette.accent, palette.dark ? 26 : 13) : Color.TRANSPARENT,
                checked ? palette.accent : palette.border,10,c));
            int pad=dp(16); row.setPadding(pad,pad,pad,pad);
        }
        View toggle=new View(c) {
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float h=getHeight(),r=dp(16)/2f;
                p.setColor(checked ? palette.accent : palette.dark ? Palette.alpha(palette.input, .8) : palette.input);
                canvas.drawRoundRect(0,0,getWidth(),h,h/2,h/2,p);
                p.setColor(checked ? (palette.dark ? palette.primaryForeground : palette.background)
                    : (palette.dark ? palette.foreground : palette.background));
                canvas.drawCircle(checked ? getWidth()-dp(1)-r : dp(1)+r,h/2,r,p);
            }
        };
        LayoutParams mark=Ui.lp(dp(32),dp(18.4f));
        if (card) { mark.leftMargin=dp(16); row.addView(text,Ui.weight()); row.addView(toggle,mark); }
        else { mark.rightMargin=dp(8); row.addView(toggle,mark); row.addView(text,Ui.weight()); }
        row.setMinimumHeight(dp(28)); row.setFocusable(true); row.setOnClickListener(click);
        row.setContentDescription(c.getString(id)+(card ? ", "+c.getString(description) : ""));
        text.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        row.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host,AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host,info);
                info.setClassName("android.widget.Switch"); info.setCheckable(true); info.setChecked(checked);
            }
        });
        item(row);
    }
    void setSaveFailed(boolean failed) {
        if (!failed) return;
        TextView warning = Ui.text(getContext(), getContext().getString(R.string.core_save_failed),
            13, palette.mutedForeground, false);
        int pad = dp(12);
        warning.setPadding(pad, dp(10), pad, dp(10));
        warning.setBackground(Ui.outline(Palette.withAlpha(0xFFF59E0B, palette.dark ? 0x26 : 0x1A),
            palette.border, 12, getContext()));
        item(warning);
    }
    private static final class Flow extends ViewGroup {
        final int gap;
        Flow(Context c) { super(c); gap=Ui.dp(c,8); }
        private int rows(int w,boolean layout) {
            int x=0,y=0,h=0;
            for (int i=0;i<getChildCount();i++) {
                View item=getChildAt(i);
                if (!layout) item.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.AT_MOST),MeasureSpec.UNSPECIFIED);
                int width=item.getMeasuredWidth(),height=item.getMeasuredHeight();
                if (x>0 && x+width>w) { x=0; y+=h+gap; h=0; }
                if (layout) item.layout(x,y,x+width,y+height);
                x+=width+gap; h=Math.max(h,height);
            }
            return y+h;
        }
        @Override protected void onMeasure(int ws,int hs) {
            int w=MeasureSpec.getSize(ws); setMeasuredDimension(w,resolveSize(rows(w,false),hs));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b) { rows(r-l,true); }
    }
}
