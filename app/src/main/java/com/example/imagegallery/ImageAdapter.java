
package com.example.imagegallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;

public class ImageAdapter extends BaseAdapter {

    private final Context context;
    private final int[] imageList;
    private final LruCache<Integer, Bitmap> bitmapCache;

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

            holder.imageView = itemView.findViewById(
                    R.id.galleryImage);

            itemView.setTag(holder);

        } else {
            itemView = convertView;
            holder = (ViewHolder) itemView.getTag();
        }

        int imageResId = imageList[position];
        Bitmap cached = bitmapCache.get(imageResId);
        if (cached == null) {
            // Load a resized bitmap
            cached = ImageUtils.decodeSampledBitmap(
                    context.getResources(),
                    imageResId,
                    300,
                    300
            );
            if (cached != null) {
                bitmapCache.put(imageResId, cached);
            }
        }
        holder.imageView.setImageBitmap(cached);

        return itemView;
    }
}
