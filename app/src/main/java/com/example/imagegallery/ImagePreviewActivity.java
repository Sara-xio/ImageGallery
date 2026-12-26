package com.example.imagegallery;

import android.os.Bundle;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

public class ImagePreviewActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_preview);

        ImageView previewImageView = findViewById(R.id.previewImageView);
        int imageResId = getIntent().getIntExtra("image", 0);

        if (imageResId != 0) {
            previewImageView.setImageBitmap(
                    ImageUtils.decodeSampledBitmap(
                            getResources(),
                            imageResId,
                            1200,
                            1600
                    )
            );
        } else {
            finish();
        }
    }
}

