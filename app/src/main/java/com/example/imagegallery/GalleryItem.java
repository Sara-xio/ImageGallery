package com.example.imagegallery;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import java.util.Objects;

public final class GalleryItem {

    private final int drawableResId;
    @Nullable
    private final String filePath;

    private GalleryItem(int drawableResId, @Nullable String filePath) {
        this.drawableResId = drawableResId;
        this.filePath = filePath;
    }

    public static GalleryItem fromDrawable(@DrawableRes int drawableResId) {
        return new GalleryItem(drawableResId, null);
    }

    public static GalleryItem fromFile(String filePath) {
        return new GalleryItem(0, filePath);
    }

    public boolean isUserAdded() {
        return filePath != null && !filePath.isEmpty();
    }

    public int getDrawableResId() {
        return drawableResId;
    }

    @Nullable
    public String getFilePath() {
        return filePath;
    }

    public String getCacheKey() {
        return isUserAdded() ? "file:" + filePath : "res:" + drawableResId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GalleryItem)) return false;
        GalleryItem that = (GalleryItem) o;
        return drawableResId == that.drawableResId && Objects.equals(filePath, that.filePath);
    }

    @Override
    public int hashCode() {
        return Objects.hash(drawableResId, filePath);
    }
}
