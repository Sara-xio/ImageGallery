

package com.example.imagegallery;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

public class ImageUtils {

    public static Bitmap decodeSampledBitmap(
            Resources res,
            int resourceId,
            int reqWidth,
            int reqHeight) {

        BitmapFactory.Options options = new BitmapFactory.Options();

        // Step 1: Read original image dimensions only
        options.inJustDecodeBounds = true;

        BitmapFactory.decodeResource(
                res,
                resourceId,
                options
        );

        // Step 2: Calculate suitable sample size
        options.inSampleSize = calculateSampleSize(
                options,
                reqWidth,
                reqHeight
        );

        // Step 3: Decode the smaller bitmap
        options.inJustDecodeBounds = false;

        // Prevent automatic density upscaling of drawables (res/drawable assumes mdpi)
        options.inScaled = false;

        // Use RGB_565 to reduce memory consumption
        options.inPreferredConfig = Bitmap.Config.RGB_565;

        return BitmapFactory.decodeResource(
                res,
                resourceId,
                options
        );
    }

    // Calculate image resizing factor
    private static int calculateSampleSize(
            BitmapFactory.Options options,
            int reqWidth,
            int reqHeight) {

        int height = options.outHeight;
        int width = options.outWidth;

        int sampleSize = 1;

        if (height <= 0 || width <= 0 || reqWidth <= 0 || reqHeight <= 0) {
            return 1;
        }

        while ((height / (sampleSize * 2)) >= reqHeight &&
                (width / (sampleSize * 2)) >= reqWidth) {

            sampleSize *= 2;
        }

        return sampleSize;
    }
}
