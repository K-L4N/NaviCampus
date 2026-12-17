package com.example.navicampus;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.content.Intent;
import android.widget.EditText;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

public class timetable extends AppCompatActivity {

    private ImageButton logout_button, home_button, campus_map_button;

    @Override
    protected void onCreate(Bundle saved_instance_state) {
        super.onCreate(saved_instance_state);

        setContentView(R.layout.timetable);

        logout_button = findViewById(R.id.logout_button);
        home_button = findViewById(R.id.home_button);
        campus_map_button = findViewById(R.id.campus_map_button);

        logout_button.setOnClickListener(view -> {

            Intent logout_intent = new Intent(timetable.this, login.class);
            startActivity(logout_intent);
            finish();
        });

        campus_map_button.setOnClickListener(view -> {

            Intent navigation_intent = new Intent(timetable.this, campus_map.class);
            navigation_intent.putExtra("previous_page", "timetable");
            startActivity(navigation_intent);
            finish();
            overridePendingTransition(0, 0);
        });

        home_button.setOnClickListener(view -> {

            Intent home_intent = new Intent(timetable.this, home.class);
            startActivity(home_intent);
            finish();
            overridePendingTransition(0, 0);
        });
    }
}