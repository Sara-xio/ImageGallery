package com.example.imagegallery;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImageAdapter extends BaseAdapter {

    private static final int THUMBNAIL_TARGET_SIZE = 300;
    private static final ExecutorService DECODE_EXECUTOR = Executors.newFixedThreadPool(
            Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors())),
            runnable -> {
                Thread thread = new Thread(runnable, "gallery-thumb-decoder");
                thread.setDaemon(true);
                return thread;
            }
    );

    private final Context context;
    private final int[] imageList;
    private final LruCache<Integer, Bitmap> bitmapCache;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Constructor
    public ImageAdapter(Context context, int[] imageList) {
        this.context = context;
        this.imageList = imageList;

        int maxMemoryKb = (int) (Runtime.getRuntime().maxMemory() / 1024);
        int cacheSizeKb = Math.max(1, maxMemoryKb / 8);
        this.bitmapCache = new LruCache<>(cacheSizeKb) {
            @Override
            protected int sizeOf(Integer key, Bitmap bitmap) {
                return bitmap.getByteCount() / 1024;
            }
        };
    }

    // Returns total number of images
    @Override
    public int getCount() {
        return imageList.length;
    }

    // Returns image at a particular position
    @Override
    public Object getItem(int position) {
        return imageList[position];
    }

    // Returns item ID
    @Override
    public long getItemId(int position) {
        return position;
    }

    // ViewHolder class
    static class ViewHolder {
        ImageView imageView;
        int boundResId;
    }

    // Displays each image
    @Override
    public View getView(int position, View convertView,
                        ViewGroup parent) {

        final View itemView;
        final ViewHolder holder;

        if (convertView == null) {
            itemView = LayoutInflater.from(context)
                    .inflate(R.layout.item_image, parent, false);

            holder = new ViewHolder();
            holder.imageView = itemView.findViewById(R.id.galleryImage);
            itemView.setTag(holder);
        } else {
            itemView = convertView;
            holder = (ViewHolder) itemView.getTag();
        }

        final int imageResId = imageList[position];
        holder.boundResId = imageResId;

        Bitmap cached = bitmapCache.get(imageResId);
        if (cached != null) {
            holder.imageView.setImageBitmap(cached);
        } else {
            holder.imageView.setImageDrawable(null);
            final Resources resources = context.getResources();
            DECODE_EXECUTOR.execute(() -> {
                Bitmap decoded = ImageUtils.decodeSampledBitmap(
                        resources,
                        imageResId,
                        THUMBNAIL_TARGET_SIZE,
                        THUMBNAIL_TARGET_SIZE
                );
                if (decoded != null) {
                    bitmapCache.put(imageResId, decoded);
                    mainHandler.post(() -> {
                        if (holder.boundResId == imageResId) {
                            holder.imageView.setImageBitmap(decoded);
                        }
                    });
                }
            });
        }

        return itemView;
    }
}
