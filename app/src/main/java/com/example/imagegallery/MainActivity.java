package com.example.imagegallery;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.GridView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "gallery-photo-io");
        thread.setDaemon(true);
        return thread;
    });

    GridView imageGridView;
    private ImageAdapter adapter;
    private UserPhotoRepository photoRepository;
    private MaterialButton addPhotosButton;

    int[] images = {
            R.drawable.nature,
            R.drawable.mountain,
            R.drawable.puppy,
            R.drawable.beach,
            R.drawable.cat,
            R.drawable.sunrise,
            R.drawable.christmas,
            R.drawable.bird,
            R.drawable.boat,
            R.drawable.building,
            R.drawable.buganvilla,
            R.drawable.dessert,
            R.drawable.nyc,
            R.drawable.rabbit,
            R.drawable.travel,
            R.drawable.snow,
            R.drawable.pinkflower,
            R.drawable.persiancat,
            R.drawable.japan,
            R.drawable.birthday,
            R.drawable.street
    };

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMediaLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.PickMultipleVisualMedia(),
                    this::handlePickedPhotos
            );

    private final ActivityResultLauncher<Intent> previewLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            String deletedPath = result.getData().getStringExtra(
                                    ImagePreviewActivity.EXTRA_DELETED_FILE_PATH
                            );
                            if (deletedPath != null) {
                                adapter.evictFromCache(GalleryItem.fromFile(deletedPath).getCacheKey());
                                refreshGalleryItems();
                            }
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
                this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        photoRepository = new UserPhotoRepository(this);

        View mainRoot = findViewById(R.id.mainRoot);
        View headerContainer = findViewById(R.id.headerContainer);
        addPhotosButton = findViewById(R.id.addPhotosButton);
        imageGridView = findViewById(R.id.imageGridView);

        applySystemInsets(mainRoot, headerContainer, imageGridView);

        adapter = new ImageAdapter(
                this,
                buildGalleryItemList(),
                this::openImagePreview,
                this::confirmDeletePhoto
        );
        imageGridView.setAdapter(adapter);

        addPhotosButton.setOnClickListener(v -> launchPhotoPicker());
    }

    private void openImagePreview(@NonNull GalleryItem item) {
        Intent intent = new Intent(MainActivity.this, ImagePreviewActivity.class);
        if (item.isUserAdded()) {
            intent.putExtra(ImagePreviewActivity.EXTRA_FILE_PATH, item.getFilePath());
        } else {
            intent.putExtra(ImagePreviewActivity.EXTRA_IMAGE_RES_ID, item.getDrawableResId());
        }
        previewLauncher.launch(intent);
    }

    private void launchPhotoPicker() {
        pickMediaLauncher.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()
        );
    }

    private void handlePickedPhotos(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) {
            return;
        }

        addPhotosButton.setEnabled(false);
        final WeakReference<MainActivity> activityRef = new WeakReference<>(this);
        final UserPhotoRepository repo = photoRepository;

        IO_EXECUTOR.execute(() -> {
            UserPhotoRepository.ImportResult result = repo.importPhotos(uris);
            MainActivity activity = activityRef.get();
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                activity.addPhotosButton.setEnabled(true);
                if (result.addedCount > 0) {
                    activity.refreshGalleryItems();
                    activity.imageGridView.setSelection(0);
                    String msg = activity.getResources().getQuantityString(
                            R.plurals.photos_added,
                            result.addedCount,
                            result.addedCount
                    );
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                } else if (result.duplicateCount > 0) {
                    Toast.makeText(
                            activity,
                            R.string.photos_skipped_duplicates,
                            Toast.LENGTH_SHORT
                    ).show();
                } else if (result.failedCount > 0) {
                    Toast.makeText(
                            activity,
                            R.string.photos_import_failed,
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        });
    }

    private void confirmDeletePhoto(@NonNull GalleryItem item) {
        if (!item.isUserAdded()) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_dialog_title)
                .setMessage(R.string.delete_dialog_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete_confirm, (dialog, which) -> deletePhoto(item))
                .show();
    }

    private void deletePhoto(@NonNull GalleryItem item) {
        final String filePath = item.getFilePath();
        final String cacheKey = item.getCacheKey();
        final WeakReference<MainActivity> activityRef = new WeakReference<>(this);
        final UserPhotoRepository repo = photoRepository;

        IO_EXECUTOR.execute(() -> {
            boolean deleted = repo.deleteUserPhoto(filePath);
            MainActivity activity = activityRef.get();
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                if (deleted) {
                    activity.adapter.evictFromCache(cacheKey);
                    activity.refreshGalleryItems();
                    Toast.makeText(activity, R.string.photo_deleted, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void refreshGalleryItems() {
        adapter.updateItems(buildGalleryItemList());
    }

    private List<GalleryItem> buildGalleryItemList() {
        List<GalleryItem> userPhotos = photoRepository.loadUserPhotos();
        List<GalleryItem> combined = new ArrayList<>(userPhotos.size() + images.length);
        combined.addAll(userPhotos);
        for (int resId : images) {
            combined.add(GalleryItem.fromDrawable(resId));
        }
        return combined;
    }

    private void applySystemInsets(View mainRoot, View headerContainer, GridView gridView) {
        final int headerLeft = headerContainer.getPaddingLeft();
        final int headerTop = headerContainer.getPaddingTop();
        final int headerRight = headerContainer.getPaddingRight();
        final int headerBottom = headerContainer.getPaddingBottom();

        final int gridLeft = gridView.getPaddingLeft();
        final int gridTop = gridView.getPaddingTop();
        final int gridRight = gridView.getPaddingRight();
        final int gridBottom = gridView.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(mainRoot, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
            );

            headerContainer.setPadding(
                    headerLeft + insets.left,
                    headerTop + insets.top,
                    headerRight + insets.right,
                    headerBottom
            );

            gridView.setPadding(
                    gridLeft + insets.left,
                    gridTop,
                    gridRight + insets.right,
                    gridBottom + insets.bottom
            );

            return windowInsets;
        });

        ViewCompat.requestApplyInsets(mainRoot);
    }
}
