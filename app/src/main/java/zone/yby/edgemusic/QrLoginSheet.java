package zone.yby.edgemusic;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONObject;
import java.util.concurrent.Executor;

/** Native account sheet: the dialog owns exactly one challenge, never a mutable service form. */
final class QrLoginSheet {
    interface Store { boolean save(String endpoint, String credential, String id); }
    private final Activity activity;
    private final Executor worker;
    private final Store store;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final QrAttempt attempt;
    private final NetEaseClient direct;
    private final OmspClient service;
    private final Dialog dialog;
    private final ImageView image;
    private final TextView message;
    private final TextView close;
    private String key;
    private volatile boolean cancelled;

    QrLoginSheet(Activity activity, Executor worker, String endpoint, String label, Store store) {
        this.activity = activity; this.worker = worker; this.store = store;
        attempt = new QrAttempt(endpoint);
        direct = attempt.direct() ? new NetEaseClient("") : null;
        service = attempt.direct() ? null : new OmspClient(endpoint, "");
        dialog = new Dialog(activity); dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(d -> cancel());
        Window window = dialog.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); window.setGravity(Gravity.BOTTOM);
        ScrollView scroll = new ScrollView(activity);
        LinearLayout panel = Ui.card(activity, 22); panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.addView(Ui.title(activity, label, 18));
        if (!attempt.direct()) panel.addView(Ui.muted(activity, "第三方服务 · " + android.net.Uri.parse(endpoint).getHost(), 12));
        panel.addView(Ui.spacer(activity, 14));
        image = new ImageView(activity); image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = Ui.dp(activity, 18), side = Ui.dp(activity, 216);
        image.setPadding(pad, pad, pad, pad); image.setBackground(Ui.round(Color.WHITE, 16, activity));
        image.setContentDescription("登录二维码"); image.setVisibility(View.GONE);
        panel.addView(image, Ui.lp(side, side)); panel.addView(Ui.spacer(activity, 12));
        message = Ui.muted(activity, "", 14); message.setGravity(Gravity.CENTER); panel.addView(message);
        panel.addView(Ui.spacer(activity, 14));
        close = Ui.ghost(activity, activity.getString(R.string.core_account_cancel), v -> dismiss());
        panel.addView(close, Ui.lp(-1, -2)); scroll.addView(panel); dialog.setContentView(scroll);
    }

    void show(String manual) {
        dialog.show();
        int width = Math.min(Ui.dp(activity, 460), activity.getResources().getDisplayMetrics().widthPixels);
        dialog.getWindow().setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
        if (manual != null) {
            if (attempt.manual()) verify(manual); else failure("ACCOUNT", "INVALID_SESSION");
            return;
        }
        message.setText(R.string.core_scan_loading);
        worker.execute(() -> {
            String stage = "ISSUE";
            try {
                if (cancelled) return;
                JSONObject issued = attempt.direct() ? direct.qrKey() : service.qrKey();
                String challenge = QrAttempt.text(issued.opt("unikey"), 8192, "INVALID_KEY");
                if (cancelled) return;
                stage = "CREATE";
                String payload;
                if (attempt.direct()) payload = NetEaseAuth.qrUrl(challenge);
                else {
                    JSONObject created = service.qrCreate(challenge);
                    payload = QrAttempt.payload(created.opt("qrurl"), created.opt("qrimg"));
                }
                Bitmap bitmap = QrCode.render(payload);
                handler.post(() -> {
                    if (!active() || !attempt.issued(now())) return;
                    key = challenge; showChallenge(bitmap);
                    handler.postDelayed(this::expire, QrAttempt.TTL_MS);
                    schedule();
                });
            } catch (Exception error) { report(stage, error); }
        });
    }

    private static long now() { return SystemClock.elapsedRealtime(); }
    private boolean active() {
        return !cancelled && !attempt.finished() && dialog.isShowing() && !activity.isFinishing() && !activity.isDestroyed();
    }
    private void showChallenge(Bitmap bitmap) {
        // Same-device login: the user can capture the QR and use the official app's album scanner.
        // Only change this dialog, never the host Activity or another window.
        image.setImageBitmap(bitmap);
        image.setVisibility(bitmap == null ? View.GONE : View.VISIBLE);
        Window window = dialog.getWindow();
        if (attempt.canCapture(bitmap != null)) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void clearChallenge() {
        handler.removeCallbacksAndMessages(null); key = null;
        showChallenge(null);
    }
    private void cancel() { cancelled = true; attempt.cancel(); clearChallenge(); }
    void dismiss() { cancel(); dialog.dismiss(); }
    void expire() {
        if (active() && attempt.expire(now())) expired();
    }
    private void expired() { clearChallenge(); message.setText(R.string.core_scan_expired); close.setText("返回"); }
    private void schedule() {
        if (!active() || !attempt.waiting()) return;
        if (attempt.phase() == QrAttempt.Phase.CONFIRM) message.setText(R.string.core_scan_confirm);
        else if (attempt.phase() == QrAttempt.Phase.RETRY) message.setText(R.string.core_scan_retry);
        else {
            String app = QrAttempt.QQ.equals(attempt.endpoint) ? "QQ" : QrAttempt.WECHAT.equals(attempt.endpoint) ? "微信"
                : attempt.direct() || QrAttempt.BALANCED.equals(attempt.endpoint) || QrAttempt.RAIN.equals(attempt.endpoint)
                    ? "网易云音乐" : "对应应用";
            message.setText("请用" + app + "扫码。若支持相册识别，可截屏后从“扫一扫”选择截图。\n请勿转发，使用后删除截图。");
        }
        handler.postDelayed(this::poll, QrAttempt.POLL_MS);
    }
    private void poll() {
        if (!active()) return;
        if (!attempt.poll(now())) { if (attempt.phase() == QrAttempt.Phase.EXPIRED) expired(); return; }
        final String challenge = key;
        worker.execute(() -> {
            try {
                if (cancelled) return;
                JSONObject data = attempt.direct() ? direct.qrCheck(challenge) : service.qrCheck(challenge);
                int status = attempt.direct() ? NetEaseAuth.qrStatus(data.opt("code")) : QrAttempt.status(data.opt("status"));
                Object received = status == 2 ? data.opt(attempt.direct() ? "_sessionCookie" : "cookie") : null;
                handler.post(() -> {
                    if (!active()) return;
                    attempt.result(status, now());
                    if (attempt.phase() == QrAttempt.Phase.EXPIRED) expired();
                    else if (attempt.phase() == QrAttempt.Phase.VERIFYING) verify(received);
                    else schedule();
                });
            } catch (Exception error) { report("POLL", error); }
        });
    }
    private void verify(Object raw) {
        clearChallenge();
        final String credential;
        try {
            String value = QrAttempt.text(raw, 65536, "MISSING_SESSION");
            credential = attempt.direct() ? NetEaseAuth.normalizeCredential(value) : value;
            if (credential.isEmpty()) throw new NetEaseAuth.Failure("MISSING_SESSION");
        } catch (NetEaseAuth.Failure invalid) { failure("SESSION", invalid.code); return; }
        message.setText(R.string.core_account_verifying);
        worker.execute(() -> {
            try {
                if (cancelled) return;
                String id;
                if (attempt.direct()) id = new NetEaseClient(credential).accountUid();
                else {
                    JSONObject identity = service.status(credential);
                    id = QrAttempt.userId(identity.opt("id"));
                    QrAttempt.text(identity.opt("name"), 512, "INVALID_PROFILE");
                }
                handler.post(() -> {
                    if (!active() || !attempt.verified()) return;
                    message.setText(R.string.core_account_saving);
                    boolean ok = store.save(attempt.endpoint, credential, id);
                    attempt.saved(ok);
                    if (ok) dismiss();
                    else { message.setText(R.string.core_account_storage_error); close.setText("返回"); }
                });
            } catch (Exception error) { report("ACCOUNT", error); }
        });
    }
    private void report(String stage, Exception error) {
        String safe = NetEaseAuth.safeCode(error);
        handler.post(() -> {
            if (!active()) return;
            if ("POLL".equals(stage)) {
                if (attempt.retry(safe, now())) { schedule(); return; }
                if (attempt.phase() == QrAttempt.Phase.EXPIRED) { expired(); return; }
            }
            failure(stage, safe);
        });
    }
    private void failure(String stage, String code) {
        attempt.fail(); clearChallenge(); close.setText("返回");
        String reason = "API_8821".equals(code) ? "服务未授权，请在官方应用内检查验证提示。无需反复扫码。"
            : "ACCOUNT".equals(stage) ? "账号验证未通过，原连接未更改。" : "本次扫码未完成，原连接未更改。";
        message.setText(reason + "\n" + (attempt.direct() ? "NCM_" : "OMSP_") + stage + "_" + code);
    }
}
