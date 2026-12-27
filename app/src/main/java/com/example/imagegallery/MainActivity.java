package com.example.imagegallery;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.GridView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    GridView imageGridView;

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
                this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        View mainRoot = findViewById(R.id.mainRoot);
        View headerContainer = findViewById(R.id.headerContainer);
        imageGridView = findViewById(R.id.imageGridView);

        applySystemInsets(mainRoot, headerContainer, imageGridView);

        ImageAdapter adapter = new ImageAdapter(this, images);

        imageGridView.setAdapter(adapter);

        imageGridView.setOnItemClickListener(
                (parent, view, position, id) -> {

                    Intent intent = new Intent(
                            MainActivity.this,
                            ImagePreviewActivity.class
                    );

                    intent.putExtra("image", images[position]);

                    startActivity(intent);
                }
        );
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
