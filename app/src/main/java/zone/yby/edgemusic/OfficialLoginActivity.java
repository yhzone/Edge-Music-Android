package zone.yby.edgemusic;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.SafeBrowsingResponse;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.PermissionRequest;
import android.widget.LinearLayout;
import android.widget.TextView;

/** User-operated official sign-in page; credentials are only read after an explicit tap. */
public final class OfficialLoginActivity extends Activity {
    public static final int REQUEST_CODE = 1003;
    public static final String EXTRA_CREDENTIAL = "netease.web.credential";
    private static final String HOME = "https://music.163.com/";

    private WebView web;
    private TextView status;
    private TextView useButton;
    private TextView retryButton;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final OfficialPageLoad pageLoad = new OfficialPageLoad();
    private Runnable watchdog;
    private long activeGeneration;
    private String mainUrl = HOME;
    private boolean destroyed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        Palette palette = Ui.colors == null ? new Palette(true, "blue") : Ui.colors;
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(palette.canvas);

        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        TextView close = Ui.ghost(this, "×", v -> cancel());
        close.setContentDescription("关闭官方登录页面");
        header.addView(close, Ui.lp(Ui.dp(this, 48), Ui.dp(this, 44)));
        TextView title = Ui.title(this, "网易云官方登录", 18);
        title.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title, Ui.weight());
        root.addView(header, Ui.lp(-1, Ui.dp(this, 56)));

        TextView notice = Ui.text(this,
            "请在官网自行登录/验证；若没有网页登录，请到官方App处理。仅点击“使用此页登录状态”才读取本页会话。",
            12, palette.ink, true);
        notice.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
        notice.setBackgroundColor(palette.accentSoft);
        root.addView(notice, Ui.lp(-1, -2));

        try { web = new WebView(this); }
        catch (RuntimeException unavailable) {
            TextView failure = Ui.muted(this, "系统 WebView 不可用，无法打开官方登录页；请关闭并检查系统组件，原有连接未更改。", 14);
            failure.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
            root.addView(failure, Ui.lp(-1, -2));
            status = failure;
            root.addView(Ui.button(this, "外部打开官网", false, v -> openExternally()), Ui.lp(-1, -2));
            root.addView(Ui.muted(this, "由系统选择应用打开；登录状态不会自动导入。", 12));
            setContentView(root);
            return;
        }
        web.setBackgroundColor(palette.canvas);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setGeolocationEnabled(false);
        settings.setSavePassword(false);
        if (Build.VERSION.SDK_INT >= 26) settings.setSafeBrowsingEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest request) { request.deny(); }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout footer = Ui.column(this);
        footer.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 12));
        status = Ui.muted(this, "顶层页面仅打开网易云官方站点；官网可加载 HTTPS 资源。请自行选择官网提供的登录入口。", 12);
        status.setMaxLines(2);
        footer.addView(status, Ui.lp(-1, -2));
        useButton = Ui.button(this, "使用此页登录状态", true, v -> useCurrentPageCredential());
        useButton.setEnabled(false);
        useButton.setContentDescription("仅在你确认后读取当前网易云官方网页的登录状态，并交回应用验证账号");
        LinearLayout.LayoutParams action = Ui.lp(-1, -2);
        action.topMargin = Ui.dp(this, 8);
        footer.addView(useButton, action);
        LinearLayout pageActions = Ui.row(this);
        retryButton = Ui.button(this, "重新加载", false, v -> loadHome());
        retryButton.setEnabled(false);
        pageActions.addView(retryButton, Ui.weight());
        TextView browser = Ui.button(this, "外部打开官网", false, v -> openExternally());
        browser.setContentDescription("交给系统打开网易云官网，不自动导入登录状态");
        pageActions.addView(browser, Ui.weight());
        footer.addView(pageActions, Ui.lp(-1, -2));
        TextView browserNote = Ui.muted(this,
            "外部打开由系统选择应用，登录状态不会自动导入。", 11);
        footer.addView(browserNote, Ui.lp(-1, -2));
        root.addView(footer, Ui.lp(-1, -2));

        setContentView(root);
        if (!OfficialLoginPolicy.isAllowedTopLevel(HOME)) {
            status.setText("登录首页策略校验失败，请关闭后重试。");
            useButton.setEnabled(false);
        } else loadHome();
    }

    private void openExternally() {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(HOME))); }
        catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            status.setText("NCM_WEB_LOAD_BROWSER_UNAVAILABLE：无法外部打开官网。");
        }
    }

    private void loadHome() {
        if (web == null || destroyed) return;
        clearWatchdog();
        web.stopLoading();
        activeGeneration = pageLoad.retry(android.os.SystemClock.elapsedRealtime());
        mainUrl = HOME;
        useButton.setEnabled(false);
        retryButton.setEnabled(false);
        status.setText("正在加载官网，最多等待 20 秒。白屏可选外部打开。");
        watch(activeGeneration);
        web.loadUrl(HOME);
    }

    private void watch(final long generation) {
        clearWatchdog();
        web.setWebViewClient(new LoginWebViewClient(generation));
        watchdog = () -> {
            if (destroyed || web == null || generation != activeGeneration) return;
            if (pageLoad.timeout(generation, android.os.SystemClock.elapsedRealtime())) {
                web.stopLoading();
                showLoadFailure(pageLoad.code(), true);
            }
        };
        handler.postDelayed(watchdog, OfficialPageLoad.TIMEOUT_MS);
    }

    private void clearWatchdog() {
        if (watchdog != null) handler.removeCallbacks(watchdog);
        watchdog = null;
    }

    private void showLoadFailure(String code, boolean retryAllowed) {
        clearWatchdog();
        useButton.setEnabled(false);
        retryButton.setEnabled(retryAllowed && web != null);
        status.setText(code + "：未能确认页面显示。可重新加载或外部打开。");
    }

    private void useCurrentPageCredential() {
        if (web == null || !pageLoad.canAdopt() || !OfficialLoginPolicy.isAllowedTopLevel(mainUrl)
                || !OfficialLoginPolicy.isAllowedTopLevel(web.getUrl())) {
            status.setText("当前不是安全的网易云官方登录页面，未读取登录状态。");
            return;
        }
        // No cookie access, logging, polling, or JS extraction happens before this explicit tap.
        // The account API is on music.163.com, not the current verification subdomain.
        String raw = CookieManager.getInstance().getCookie(HOME);
        String credential = NetEaseAuth.normalizeCredential(raw);
        if (credential.isEmpty()) {
            status.setText("尚未取得有效登录状态，请在官方网页完成登录/确认后再试。");
            return;
        }
        setResult(RESULT_OK, new Intent().putExtra(EXTRA_CREDENTIAL, credential));
        finish();
    }

    private void cancel() { setResult(RESULT_CANCELED); finish(); }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else cancel();
    }

    @Override protected void onPause() {
        if (web != null) web.onPause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override protected void onDestroy() {
        destroyed = true;
        clearWatchdog();
        handler.removeCallbacksAndMessages(null);
        if (web != null) {
            web.stopLoading(); web.setWebChromeClient(null); web.setWebViewClient(null);
            web.removeAllViews(); web.destroy(); web = null;
        }
        super.onDestroy();
    }

    private final class LoginWebViewClient extends WebViewClient {
        private final long generation;
        LoginWebViewClient(long generation) { this.generation = generation; }

        @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return handleNavigation(url, true);
        }

        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return handleNavigation(request.getUrl().toString(), request.isForMainFrame());
        }

        private boolean handleNavigation(String address, boolean mainFrame) {
            if (destroyed || generation != activeGeneration || pageLoad.state() == OfficialPageLoad.State.FAILED) return true;
            if (mainFrame && OfficialLoginPolicy.isAllowedTopLevel(address)) return false;
            if (!mainFrame && OfficialLoginPolicy.isAllowedSubframe(address)) return false;
            if (mainFrame && !destroyed && status != null)
                status.setText("已拦截非官方站点跳转：" + OfficialLoginPolicy.safeHost(address));
            return true;
        }

        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            String address = request.getUrl().toString();
            // This also gates main-frame POSTs, for which shouldOverrideUrlLoading is not called.
            if (request.isForMainFrame() ? OfficialLoginPolicy.isAllowedTopLevel(address)
                    : OfficialLoginPolicy.isAllowedResource(address)) return null;
            return new WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", null,
                new java.io.ByteArrayInputStream(new byte[0]));
        }

        @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            if (destroyed || view != web || generation != activeGeneration) return;
            if (OfficialLoginPolicy.isAllowedTopLevel(url)) {
                long next = pageLoad.navigation(generation, android.os.SystemClock.elapsedRealtime());
                if (next < 0) { view.stopLoading(); return; }
                if (next != generation) {
                    activeGeneration = next;
                    watch(next);
                }
                useButton.setEnabled(false); retryButton.setEnabled(false);
                mainUrl = url;
                status.setText("正在打开官方站点（NCM_WEB_LOAD_LOADING）：" + OfficialLoginPolicy.safeHost(url));
            } else {
                view.stopLoading();
                if (pageLoad.fail(generation, "NCM_WEB_LOAD_POLICY")) showLoadFailure(pageLoad.code(), true);
            }
        }

        @Override public void onPageCommitVisible(WebView view, String url) {
            pageEvent(view, url, true);
        }

        @Override public void onPageFinished(WebView view, String url) {
            pageEvent(view, url, false);
        }

        private void pageEvent(WebView view, String url, boolean commit) {
            if (destroyed || view != web || generation != activeGeneration || !mainUrl.equals(url)
                    || !OfficialLoginPolicy.isAllowedTopLevel(url)) return;
            if (commit ? pageLoad.committed(generation) : pageLoad.finished(generation)) {
                clearWatchdog();
                useButton.setEnabled(true);
                retryButton.setEnabled(true);
                status.setText("NCM_WEB_LOAD_READY：请核对网页账号。若仍白屏，请勿采用，选外部打开。");
            } else if (pageLoad.state() == OfficialPageLoad.State.LOADING && !commit) {
                status.setText("NCM_WEB_LOAD_WAIT_COMMIT：加载结束，正在等待网页显示。");
            }
        }

        @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame()) {
                if (pageLoad.fail(generation, "NCM_WEB_LOAD_ERROR")) showLoadFailure(pageLoad.code(), true);
            }
        }

        @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse error) {
            if (request.isForMainFrame()) {
                if (pageLoad.fail(generation, "NCM_WEB_HTTP_" + error.getStatusCode())) showLoadFailure(pageLoad.code(), true);
            }
        }

        @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, android.net.http.SslError error) {
            handler.cancel();
            if (pageLoad.fail(generation, "NCM_WEB_LOAD_TLS")) showLoadFailure(pageLoad.code(), true);
        }

        @Override public void onSafeBrowsingHit(WebView view, WebResourceRequest request,
                                                 int threatType, SafeBrowsingResponse response) {
            if (Build.VERSION.SDK_INT >= 27) response.backToSafety(true);
            if (request.isForMainFrame()) {
                if (pageLoad.fail(generation, "NCM_WEB_LOAD_SAFE_BROWSING")) showLoadFailure(pageLoad.code(), true);
            }
        }

        @Override public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
            if (Build.VERSION.SDK_INT < 26) return false;
            if (destroyed || view != web) return true;
            activeGeneration = pageLoad.rendererGone();
            clearWatchdog();
            if (view == web) {
                web = null;
                if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
                view.setWebChromeClient(null); view.setWebViewClient(null);
                view.removeAllViews(); view.destroy();
            }
            useButton.setEnabled(false);
            retryButton.setEnabled(false);
            status.setText("NCM_WEB_RENDERER_GONE：渲染进程已退出，请关闭后重开或外部打开。");
            return true;
        }
    }
}
