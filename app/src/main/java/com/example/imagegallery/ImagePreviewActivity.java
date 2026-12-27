package com.example.imagegallery;

import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImagePreviewActivity extends AppCompatActivity {

    public static final String EXTRA_IMAGE_RES_ID = "image";
    public static final String EXTRA_FILE_PATH = "image_file_path";
    public static final String EXTRA_DELETED_FILE_PATH = "deleted_file_path";

    private static final int PREVIEW_MAX_WIDTH = 1200;
    private static final int PREVIEW_MAX_HEIGHT = 1600;
    private static final ExecutorService PREVIEW_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "gallery-preview-decoder");
        thread.setDaemon(true);
        return thread;
    });

    private ImageView previewImageView;
    private String userFilePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_preview);

        View previewRoot = findViewById(R.id.previewRoot);
        View previewTopBar = findViewById(R.id.previewTopBar);
        previewImageView = findViewById(R.id.previewImageView);
        MaterialButton backToGalleryButton = findViewById(R.id.backToGalleryButton);
        MaterialButton deletePreviewButton = findViewById(R.id.deletePreviewButton);

        applyTopBarInsets(previewRoot, previewTopBar);

        backToGalleryButton.setOnClickListener(v -> finish());

        int imageResId = getIntent().getIntExtra(EXTRA_IMAGE_RES_ID, 0);
        userFilePath = getIntent().getStringExtra(EXTRA_FILE_PATH);

        if (userFilePath != null && !userFilePath.isEmpty()) {
            deletePreviewButton.setVisibility(View.VISIBLE);
            deletePreviewButton.setOnClickListener(v -> confirmDeleteUserPhoto());
            loadPreviewBitmap(0, userFilePath);
        } else if (imageResId != 0) {
            deletePreviewButton.setVisibility(View.GONE);
            loadPreviewBitmap(imageResId, null);
        } else {
            finish();
        }
    }

    private void loadPreviewBitmap(int imageResId, String filePath) {
        final WeakReference<ImagePreviewActivity> activityRef = new WeakReference<>(this);
        final Resources appResources = getApplicationContext().getResources();

        PREVIEW_EXECUTOR.execute(() -> {
            Bitmap bitmap = filePath != null
                    ? ImageUtils.decodeSampledBitmapFromFile(
                            filePath, PREVIEW_MAX_WIDTH, PREVIEW_MAX_HEIGHT
                    )
                    : ImageUtils.decodeSampledBitmap(
                            appResources, imageResId, PREVIEW_MAX_WIDTH, PREVIEW_MAX_HEIGHT
                    );

            ImagePreviewActivity activity = activityRef.get();
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                if (bitmap != null) {
                    activity.previewImageView.setImageBitmap(bitmap);
                } else {
                    Toast.makeText(activity, R.string.photo_preview_error, Toast.LENGTH_SHORT).show();
                    activity.finish();
                }
            });
        });
    }

    private void confirmDeleteUserPhoto() {
        if (userFilePath == null || userFilePath.isEmpty()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_dialog_title)
                .setMessage(R.string.delete_dialog_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete_confirm, (dialog, which) -> deleteCurrentPhoto())
                .show();
    }

    private void deleteCurrentPhoto() {
        final String targetPath = userFilePath;
        final WeakReference<ImagePreviewActivity> activityRef = new WeakReference<>(this);
        final UserPhotoRepository repo = new UserPhotoRepository(this);

        PREVIEW_EXECUTOR.execute(() -> {
            boolean deleted = repo.deleteUserPhoto(targetPath);
            ImagePreviewActivity activity = activityRef.get();
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                if (deleted) {
                    Toast.makeText(activity, R.string.photo_deleted, Toast.LENGTH_SHORT).show();
                    Intent result = new Intent();
                    result.putExtra(EXTRA_DELETED_FILE_PATH, targetPath);
                    activity.setResult(RESULT_OK, result);
                    activity.finish();
                }
            });
        });
    }

    private void applyTopBarInsets(View root, View topBar) {
        final int baseLeft = topBar.getPaddingLeft();
        final int baseTop = topBar.getPaddingTop();
        final int baseRight = topBar.getPaddingRight();
        final int baseBottom = topBar.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
            );
            topBar.setPadding(
                    baseLeft + insets.left,
                    baseTop + insets.top,
                    baseRight + insets.right,
                    baseBottom
            );
            return windowInsets;
        });

        ViewCompat.requestApplyInsets(root);
    }
}
