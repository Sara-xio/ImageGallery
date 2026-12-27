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
import android.widget.ImageButton;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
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

    public interface OnItemClickListener {
        void onItemClick(@NonNull GalleryItem item);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(@NonNull GalleryItem item);
    }

    private final Context appContext;
    private final LayoutInflater inflater;
    private final List<GalleryItem> items = new ArrayList<>();
    private final LruCache<String, Bitmap> bitmapCache;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    @Nullable
    private final OnItemClickListener onItemClickListener;
    @Nullable
    private final OnDeleteClickListener onDeleteClickListener;

    public ImageAdapter(
            @NonNull Context context,
            @NonNull List<GalleryItem> initialItems,
            @Nullable OnItemClickListener onItemClickListener,
            @Nullable OnDeleteClickListener onDeleteClickListener) {
        this.appContext = context.getApplicationContext();
        this.inflater = LayoutInflater.from(context);
        this.items.addAll(initialItems);
        this.onItemClickListener = onItemClickListener;
        this.onDeleteClickListener = onDeleteClickListener;

        int maxMemoryKb = (int) (Runtime.getRuntime().maxMemory() / 1024);
        int cacheSizeKb = Math.max(1, maxMemoryKb / 8);
        this.bitmapCache = new LruCache<>(cacheSizeKb) {
            @Override
            protected int sizeOf(String key, Bitmap bitmap) {
                return bitmap.getByteCount() / 1024;
            }
        };
    }

    public void updateItems(@NonNull List<GalleryItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    public void evictFromCache(@Nullable String cacheKey) {
        if (cacheKey != null) {
            bitmapCache.remove(cacheKey);
        }
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public GalleryItem getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    static class ViewHolder {
        ImageView imageView;
        ImageButton deleteButton;
        String boundCacheKey;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        final View itemView;
        final ViewHolder holder;

        if (convertView == null) {
            itemView = inflater.inflate(R.layout.item_image, parent, false);
            holder = new ViewHolder();
            holder.imageView = itemView.findViewById(R.id.galleryImage);
            holder.deleteButton = itemView.findViewById(R.id.deletePhotoButton);
            itemView.setTag(holder);
        } else {
            itemView = convertView;
            holder = (ViewHolder) itemView.getTag();
        }

        final GalleryItem item = items.get(position);
        final String cacheKey = item.getCacheKey();
        holder.boundCacheKey = cacheKey;

        itemView.setOnClickListener(v -> {
            if (onItemClickListener != null) {
                onItemClickListener.onItemClick(item);
            }
        });

        itemView.setOnLongClickListener(v -> {
            if (item.isUserAdded() && onDeleteClickListener != null) {
                onDeleteClickListener.onDeleteClick(item);
                return true;
            }
            return false;
        });

        if (item.isUserAdded()) {
            holder.deleteButton.setVisibility(View.VISIBLE);
            holder.deleteButton.setOnClickListener(v -> {
                if (onDeleteClickListener != null) {
                    onDeleteClickListener.onDeleteClick(item);
                }
            });
        } else {
            holder.deleteButton.setVisibility(View.GONE);
            holder.deleteButton.setOnClickListener(null);
        }

        Bitmap cached = bitmapCache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            holder.imageView.setImageBitmap(cached);
        } else {
            holder.imageView.setImageDrawable(null);
            final Resources resources = appContext.getResources();
            DECODE_EXECUTOR.execute(() -> {
                Bitmap decoded = item.isUserAdded()
                        ? ImageUtils.decodeSampledBitmapFromFile(
                                item.getFilePath(),
                                THUMBNAIL_TARGET_SIZE,
                                THUMBNAIL_TARGET_SIZE
                        )
                        : ImageUtils.decodeSampledBitmap(
                                resources,
                                item.getDrawableResId(),
                                THUMBNAIL_TARGET_SIZE,
                                THUMBNAIL_TARGET_SIZE
                        );

                if (decoded != null) {
                    bitmapCache.put(cacheKey, decoded);
                    mainHandler.post(() -> {
                        if (cacheKey.equals(holder.boundCacheKey)) {
                            holder.imageView.setImageBitmap(decoded);
                        }
                    });
                }
            });
        }

        return itemView;
    }
}
