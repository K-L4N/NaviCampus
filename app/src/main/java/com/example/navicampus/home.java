package com.example.navicampus;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.content.Intent;
import android.widget.ImageButton;

public class home extends AppCompatActivity {

    private ImageButton logout_button, campus_map_button, timetable_button;

    @Override
    protected void onCreate(Bundle saved_instance_state) {
        super.onCreate(saved_instance_state);

        setContentView(R.layout.home);

        logout_button = findViewById(R.id.logout_button);
        campus_map_button = findViewById(R.id.campus_map_button);
        timetable_button = findViewById(R.id.timetable_button);

        logout_button.setOnClickListener(view -> {

            Intent logout_intent = new Intent(home.this, login.class);
            startActivity(logout_intent);
            finish();
        });

        campus_map_button.setOnClickListener(view -> {

            Intent navigation_intent = new Intent(home.this, campus_map.class);
            navigation_intent.putExtra("previous_page", "home");
            startActivity(navigation_intent);
            finish();
            overridePendingTransition(0, 0);
        });

        timetable_button.setOnClickListener(view -> {

            Intent timetable_intent = new Intent(home.this, timetable.class);
            startActivity(timetable_intent);
            finish();
            overridePendingTransition(0, 0);
        });


    }
}