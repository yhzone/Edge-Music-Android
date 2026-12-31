import zone.yby.edgemusic.QrAttempt;
import zone.yby.edgemusic.NetEaseAuth;
import static zone.yby.edgemusic.QrAttempt.Phase.*;
import java.util.Arrays;

/** Synthetic responses only. No credentials, live QR, service calls, or Android dependencies. */
public final class QrAttemptTest {
    private static int checks;
    static void check(boolean v) { if (!v) throw new AssertionError("check " + (checks+1)); checks++; }
    interface Throwing { void run() throws Exception; }
    static void rejects(Throwing x, String code) throws Exception {
        try { x.run(); throw new AssertionError("accepted malformed input"); }
        catch (NetEaseAuth.Failure safe) { check(safe.code.equals(code)); }
    }
    static QrAttempt poll(String endpoint) {
        QrAttempt a = new QrAttempt(endpoint);
        check(a.phase() == LOADING && !a.poll(0)); check(a.issued(10)); check(!a.issued(20));
        check(a.poll(3010)); check(!a.poll(3011)); return a;
    }
    public static void main(String[] args) throws Exception {
        check(QrAttempt.POLL_MS == 3000 && QrAttempt.TTL_MS == 180000);
        for (String route : new String[]{"", QrAttempt.BALANCED, QrAttempt.RAIN, QrAttempt.QQ, QrAttempt.WECHAT, "https://example.org/sub?client=a"}) {
            QrAttempt capture = new QrAttempt(route);
            check(!capture.canCapture(true));
            check(capture.issued(0) && capture.canCapture(true) && !capture.canCapture(false));
            check(capture.poll(3000) && capture.canCapture(true));
            check(!capture.expire(35000) && capture.canCapture(true));
            check(capture.retry("TIMEOUT", 38000) && capture.canCapture(true));
            check(capture.poll(41000) && capture.result(1, 42000) && capture.canCapture(true));
            check(capture.poll(45000) && capture.result(2, 46000) && !capture.canCapture(true));
            check(capture.verified() && !capture.canCapture(true));
            check(capture.saved(true) && !capture.canCapture(true));
            capture = new QrAttempt(route); capture.issued(0); capture.cancel(); check(!capture.canCapture(true));
            capture = new QrAttempt(route); capture.issued(0); capture.fail(); check(!capture.canCapture(true));
            capture = new QrAttempt(route); capture.issued(0); check(capture.expire(180000) && !capture.canCapture(true));
            capture = new QrAttempt(route); capture.manual(); check(!capture.canCapture(true));
            QrAttempt a = poll(route);
            check(a.result(0, 4000) && a.phase() == WAITING); check(!a.result(2, 5000));
            check(a.poll(7000)); check(a.result(1, 7001) && a.phase() == CONFIRM);
            for (String transientError : new String[]{"NETWORK", "TIMEOUT", "HTTP_503"}) {
                check(a.poll(11000)); check(a.retry(transientError, 13000)); check(a.phase() == RETRY);
            }
            check(a.poll(16000)); check(a.result(2, 179999) && a.phase() == VERIFYING);
            check(!a.expire(180011) && !a.poll(190000)); check(a.verified()); check(!a.verified());
            check(a.saved(true) && a.phase() == CONNECTED); check(!a.saved(false));
            a.fail(); a.cancel(); check(a.phase() == CONNECTED && a.endpoint.equals(route));
            a = poll(route); check(!a.result(2, 180010) && a.phase() == EXPIRED); check(!a.verified());
            a = poll(route); check(a.result(-1, 4000) && a.phase() == EXPIRED); check(!a.poll(7000));
            a = poll(route); check(!a.retry("TIMEOUT", 180010) && a.phase() == EXPIRED);
            a = poll(route); check(a.result(2, 8000)); a.cancel(); check(!a.verified() && !a.saved(true));
            a = poll(route); a.cancel(); check(!a.result(2, 6020) && a.phase() == CANCELLED);
            a = new QrAttempt(route); a.cancel(); check(!a.issued(1000) && !a.manual());
            a = poll(route); check(a.result(2, 5000) && a.verified() && a.saved(false) && a.phase() == FAILED);
            for (String failure : new String[]{"API_8821", "HTTP_429", "HTTP_302", "HTTP_401", "INVALID_RESPONSE"}) {
                a = poll(route); check(!a.retry(failure, 7000)); check(a.phase() == FAILED && !a.poll(10000));
            }
            a = new QrAttempt(route); check(a.manual() == !route.isEmpty());
        }
        for (String bad : new String[]{null, "", "//a.test", "http://a.test", "https:///bad", "https://user@a.test/", "https://a.test/#", "https://a.test:0", "https://a.test:99999", "https://a.test/\\p", "https://a.test/\nfoo"}) check(!QrAttempt.validEndpoint(bad));
        check(QrAttempt.validEndpoint("https://example.test:8000/qq/?abc=xy%20z"));
        for (int i = -1; i <= 2; i++) { check(QrAttempt.status(i) == i); check(QrAttempt.status(String.valueOf(i)) == i); }
        for (Object x : new Object[]{"", null, true, 1.1, 3, 803, "2.0", " 2", Double.NaN}) rejects(() -> QrAttempt.status(x), "INVALID_STATUS");
        rejects(() -> QrAttempt.status(8821), "API_8821");
        rejects(() -> QrAttempt.status("8821"), "API_8821");
        check(QrAttempt.readTimeout(QrAttempt.WECHAT, "/connect/qr/check") == 35000);
        check(QrAttempt.readTimeout(QrAttempt.WECHAT, "/connect/qr/key") == 15000);
        check(QrAttempt.readTimeout(QrAttempt.QQ, "/connect/qr/check") == 15000);
        for (Object x : new Object[]{null, 12, true, "", "   ", "x\ry", "x\ny", "x\u0000z", "123456"}) rejects(() -> QrAttempt.text(x,5,"INVALID_KEY"), "INVALID_KEY");
        check(QrAttempt.userId("user_a").equals("user_a")); check(QrAttempt.userId(123).equals("123"));
        rejects(() -> QrAttempt.userId(null), "INVALID_ACCOUNT"); rejects(() -> QrAttempt.userId(1.5), "INVALID_ACCOUNT");
        String link="https://example.test/login?opaque=synthetic";
        String png="data:image/png;base64,iVBORw0KGgo=";
        check(QrAttempt.payload(link,png).equals(link)); check(QrAttempt.payload(null,png).equals(png));
        check(QrAttempt.payload("iVBORw0KGgo=",png).equals(png)); check(QrAttempt.payload(png,null).equals(png));
        check(QrAttempt.payload("YWJj", "data:image/png;base64,YWJj").startsWith("data:"));
        char[] bytes = new char[62780]; Arrays.fill(bytes, 'A'); String jpeg = "/9j/" + new String(bytes);
        check(QrAttempt.payload(jpeg, "data:image/jpeg;base64," + jpeg).startsWith("data:image/jpeg"));
        for (Object x : new Object[]{null, "", "data:text/plain;base64,aaa", "data:image/svg+xml;base64,QWJj", "data:image/png;base64,", "data:image/png;base64,a\nx", "data:image/png;base64,AA===", "data:image/png;base64," + new String(new char[524288])})
            rejects(() -> QrAttempt.payload(null,x), "INVALID_QR");
        rejects(() -> QrAttempt.payload("/9j/abc",null), "INVALID_QR");
        System.out.println("QrAttemptTest: " + checks + " checks passed");
    }
}
