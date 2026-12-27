package com.example.imagegallery;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;

import androidx.annotation.Nullable;

import java.io.IOException;

public class ImageUtils {

    private static final int MAX_CANVAS_SAFE_BYTES = 32 * 1024 * 1024;

    @Nullable
    public static Bitmap decodeSampledBitmap(
            Resources res,
            int resourceId,
            int reqWidth,
            int reqHeight) {

        BitmapFactory.Options options = new BitmapFactory.Options();

        // Step 1: Read original image dimensions only
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(res, resourceId, options);

        // Step 2: Calculate suitable sample size
        options.inSampleSize = calculateSampleSize(options, reqWidth, reqHeight);

        // Step 3: Decode the smaller bitmap
        options.inJustDecodeBounds = false;

        // Prevent automatic density upscaling of drawables (res/drawable assumes mdpi)
        options.inScaled = false;

        // Use RGB_565 to reduce memory consumption
        options.inPreferredConfig = Bitmap.Config.RGB_565;

        Bitmap bitmap = BitmapFactory.decodeResource(res, resourceId, options);
        return ensureCanvasSafeSize(bitmap, reqWidth, reqHeight);
    }

    @Nullable
    public static Bitmap decodeSampledBitmapFromFile(
            @Nullable String filePath,
            int reqWidth,
            int reqHeight) {

        if (filePath == null || filePath.isEmpty()) {
            return null;
        }

        int orientation = readExifOrientation(filePath);
        boolean rotated90Or270 = orientation == ExifInterface.ORIENTATION_ROTATE_90
                || orientation == ExifInterface.ORIENTATION_ROTATE_270
                || orientation == ExifInterface.ORIENTATION_TRANSPOSE
                || orientation == ExifInterface.ORIENTATION_TRANSVERSE;

        int targetW = rotated90Or270 ? reqHeight : reqWidth;
        int targetH = rotated90Or270 ? reqWidth : reqHeight;

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(filePath, options);

        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return null;
        }

        options.inSampleSize = calculateSampleSize(options, targetW, targetH);
        options.inJustDecodeBounds = false;
        options.inScaled = false;

        // Keep RGB_565 for JPEGs; use ARGB_8888 for PNG/WebP to preserve transparency
        if ("image/jpeg".equalsIgnoreCase(options.outMimeType)) {
            options.inPreferredConfig = Bitmap.Config.RGB_565;
        } else {
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        }

        Bitmap decoded = BitmapFactory.decodeFile(filePath, options);
        if (decoded == null) {
            return null;
        }

        Bitmap oriented = applyExifOrientation(decoded, orientation);
        return ensureCanvasSafeSize(oriented, reqWidth, reqHeight);
    }

    // Calculate image resizing factor
    private static int calculateSampleSize(
            BitmapFactory.Options options,
            int reqWidth,
            int reqHeight) {

        int height = options.outHeight;
        int width = options.outWidth;

        if (height <= 0 || width <= 0 || reqWidth <= 0 || reqHeight <= 0) {
            return 1;
        }

        int sampleSize = 1;

        while ((height / (sampleSize * 2)) >= reqHeight &&
                (width / (sampleSize * 2)) >= reqWidth) {
            sampleSize *= 2;
        }

        // Guard against extreme aspect ratios (e.g., wide panoramas) exceeding safe Canvas bounds
        int maxAllowedDimension = Math.max(reqWidth, reqHeight) * 2;
        while ((height / sampleSize) > maxAllowedDimension
                || (width / sampleSize) > maxAllowedDimension) {
            sampleSize *= 2;
        }

        return sampleSize;
    }

    private static int readExifOrientation(String filePath) {
        try {
            ExifInterface exif = new ExifInterface(filePath);
            return exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
            );
        } catch (IOException e) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    private static Bitmap applyExifOrientation(Bitmap bitmap, int orientation) {
        Matrix matrix = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                matrix.postRotate(90f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                matrix.postRotate(180f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                matrix.postRotate(270f);
                break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                matrix.preScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                matrix.preScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                matrix.postRotate(90f);
                matrix.preScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                matrix.postRotate(270f);
                matrix.preScale(-1f, 1f);
                break;
            default:
                return bitmap;
        }

        try {
            Bitmap transformed = Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true
            );
            if (transformed != bitmap) {
                bitmap.recycle();
            }
            return transformed;
        } catch (OutOfMemoryError e) {
            return bitmap;
        }
    }

    @Nullable
    private static Bitmap ensureCanvasSafeSize(
            @Nullable Bitmap bitmap,
            int reqWidth,
            int reqHeight) {
        if (bitmap == null) {
            return null;
        }
        if (bitmap.getByteCount() <= MAX_CANVAS_SAFE_BYTES) {
            return bitmap;
        }

        int maxDim = Math.max(1, Math.max(reqWidth, reqHeight));
        float scale = Math.min(
                (float) maxDim / bitmap.getWidth(),
                (float) maxDim / bitmap.getHeight()
        );
        if (scale >= 1f) {
            return bitmap;
        }

        int scaledW = Math.max(1, Math.round(bitmap.getWidth() * scale));
        int scaledH = Math.max(1, Math.round(bitmap.getHeight() * scale));
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, scaledW, scaledH, true);
        if (scaled != bitmap) {
            bitmap.recycle();
        }
        return scaled;
    }
}
