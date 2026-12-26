
package com.example.imagegallery;

import android.content.Intent;
import android.os.Bundle;
import android.widget.GridView;

import androidx.appcompat.app.AppCompatActivity;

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
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        imageGridView = findViewById(R.id.imageGridView);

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
}

