package zone.yby.edgemusic;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import java.util.EnumMap;
import java.util.Map;

public final class QrCode {
    /** A data image is already a QR. Decode locally with size bounds, never fetch it. */
    public static Bitmap render(String payload) throws NetEaseAuth.Failure {
        Bitmap result;
        if (payload.startsWith("data:")) {
            byte[] bytes = android.util.Base64.decode(payload.substring(payload.indexOf(',') + 1), android.util.Base64.NO_WRAP);
            BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            if (options.outWidth < 21 || options.outHeight < 21 || options.outWidth > 2048 || options.outHeight > 2048
                    || !("image/png".equals(options.outMimeType) || "image/jpeg".equals(options.outMimeType)
                    || "image/webp".equals(options.outMimeType))) throw new NetEaseAuth.Failure("INVALID_IMAGE");
            options.inJustDecodeBounds = false;
            result = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        } else result = make(payload, 540);
        if (result == null) throw new NetEaseAuth.Failure("INVALID_IMAGE");
        return result;
    }
    public static Bitmap make(String text, int size) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.MARGIN, 1);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            BitMatrix matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            int[] pixels = new int[size * size];
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++)
                pixels[y * size + x] = matrix.get(x, y) ? Color.BLACK : Color.WHITE;
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            bmp.setPixels(pixels, 0, size, 0, 0, size, size);
            return bmp;
        } catch (Exception e) { return null; }
    }
}
