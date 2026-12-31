package zone.yby.edgemusic;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.DisplayCutout;

/** Core WindowUtils: transparent system bars, full-window background, safe foreground insets. */
final class SystemBars {
    static final class Insets {
        final int top, bottom, left, right;
        Insets(int top, int bottom, int left, int right) {
            this.top = top; this.bottom = bottom; this.left = left; this.right = right;
        }
    }
    interface Listener { void onInsets(Insets insets); }

    private SystemBars() { }

    static void edgeToEdge(Activity activity) {
        Window window = activity.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
            | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        } else {
            View decor = window.getDecorView();
            int flags = decor.getSystemUiVisibility();
            flags |= View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            decor.setSystemUiVisibility(flags);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.setStatusBarContrastEnforced(false);
                window.setNavigationBarContrastEnforced(false);
            }
        }
    }

    static Insets read(WindowInsets insets) {
        if (insets == null) return new Insets(0, 0, 0, 0);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.graphics.Insets bars = insets.getInsets(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new Insets(bars.top, bars.bottom, bars.left, bars.right);
        }
        int top = insets.getSystemWindowInsetTop(), bottom = insets.getSystemWindowInsetBottom();
        int left = insets.getSystemWindowInsetLeft(), right = insets.getSystemWindowInsetRight();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout != null) {
                top = Math.max(top, cutout.getSafeInsetTop());
                bottom = Math.max(bottom, cutout.getSafeInsetBottom());
                left = Math.max(left, cutout.getSafeInsetLeft());
                right = Math.max(right, cutout.getSafeInsetRight());
            }
        }
        return new Insets(top, bottom, left, right);
    }

    static Insets read(View view) {
        return read(view.getRootWindowInsets());
    }

    static void listen(View view, Listener listener) {
        view.setOnApplyWindowInsetsListener((target, insets) -> {
            listener.onInsets(read(insets));
            return insets;
        });
        view.requestApplyInsets();
    }
}
