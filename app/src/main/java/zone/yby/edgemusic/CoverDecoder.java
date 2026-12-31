package zone.yby.edgemusic;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import java.io.File;
import java.io.InputStream;

/** Runs only on the artwork executors. Local media is opened by descriptor, never by URL. */
final class CoverDecoder implements CoverRequests.Loader<Bitmap> {
    private volatile ContentResolver resolver;

    void init(Context context) {
        if (resolver == null) resolver = context.getApplicationContext().getContentResolver();
    }

    @Override public byte[] read(String source) throws Exception {
        if (!CoverSource.local(source)) return CoverTransport.fetch(source);
        if (resolver == null) return null;
        Uri uri = source.startsWith("/") ? Uri.fromFile(new File(source)) : Uri.parse(source);
        String type = resolver.getType(uri);
        if (type == null || !type.startsWith("audio/")) {
            // Some providers don't expose a MIME type. Probe dimensions, not the whole audio file.
            BitmapFactory.Options probe = new BitmapFactory.Options();
            probe.inJustDecodeBounds = true;
            try (InputStream in = resolver.openInputStream(uri)) {
                if (in == null) return null;
                BitmapFactory.decodeStream(in, null, probe);
            }
            if (probe.outWidth > 0 && probe.outHeight > 0) {
                try (InputStream in = resolver.openInputStream(uri)) {
                    return in == null ? null : CoverTransport.read(in, CoverTransport.MAX_LOCAL);
                }
            }
        }
        try (AssetFileDescriptor asset = resolver.openAssetFileDescriptor(uri, "r")) {
            if (asset == null) return null;
            MediaMetadataRetriever media = new MediaMetadataRetriever();
            try {
                long length = asset.getLength();
                if (length >= 0) media.setDataSource(asset.getFileDescriptor(), asset.getStartOffset(), length);
                else media.setDataSource(asset.getFileDescriptor());
                byte[] data = media.getEmbeddedPicture();
                return data != null && data.length <= CoverTransport.MAX_LOCAL ? data : null;
            } finally { media.release(); }
        }
    }

    @Override public Bitmap decode(byte[] bytes, int side) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        options.inSampleSize = CoverSource.sample(options.outWidth, options.outHeight, side);
        if (options.inSampleSize == 0) return null;
        options.inJustDecodeBounds = false;
        options.inScaled = false;
        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        if (bitmap == null) return null;
        int width = bitmap.getWidth(), height = bitmap.getHeight();
        int crop = Math.min(width, height), edge = Math.min(crop, side);
        if (width == edge && height == edge) return bitmap;
        int left = (width - crop) / 2, top = (height - crop) / 2;
        Bitmap output = Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888);
        new Canvas(output).drawBitmap(bitmap, new Rect(left, top, left + crop, top + crop),
                new Rect(0, 0, edge, edge), new Paint(Paint.FILTER_BITMAP_FLAG));
        bitmap.recycle(); // Private decode only. Delivered/cache bitmaps are never recycled here.
        return output;
    }

    @Override public int bytes(Bitmap bitmap) { return bitmap.getAllocationByteCount(); }
}
