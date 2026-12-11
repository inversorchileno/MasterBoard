package org.masterboard.app;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Saves Master Board screenshots into the system Pictures/Screenshots folder
 * so they appear immediately in Android Gallery and system screenshot albums.
 */
public final class ScreenshotHelper {
    private ScreenshotHelper() {}

    public static boolean saveToScreenshots(Activity activity, byte[] pngBytes, String displayName) {
        if (activity == null || pngBytes == null || pngBytes.length == 0 || displayName == null) {
            return false;
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, displayName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + File.separator + "Screenshots");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);

                ContentResolver resolver = activity.getContentResolver();
                Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    return false;
                }
                try (OutputStream out = resolver.openOutputStream(uri)) {
                    if (out == null) {
                        resolver.delete(uri, null, null);
                        return false;
                    }
                    out.write(pngBytes);
                    out.flush();
                }
                values.clear();
                values.put(MediaStore.Images.Media.IS_PENDING, 0);
                resolver.update(uri, values, null, null);
                return true;
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_PICTURES), "Screenshots");
                if (!dir.exists() && !dir.mkdirs()) {
                    return false;
                }
                File outFile = new File(dir, displayName);
                try (FileOutputStream out = new FileOutputStream(outFile)) {
                    out.write(pngBytes);
                    out.flush();
                }
                MediaScannerConnection.scanFile(
                        activity.getApplicationContext(),
                        new String[]{ outFile.getAbsolutePath() },
                        new String[]{ "image/png" },
                        null);
                return true;
            }
        } catch (Exception e) {
            return false;
        }
    }
}
