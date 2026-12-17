package com.example.navicampus;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.content.Intent;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.widget.EditText;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

public class login extends AppCompatActivity {

    private EditText username_entry, password_entry;
    private Button login_button;
    private ImageButton show_password_button;

    boolean password_visible = false;

    @Override
    protected void onCreate(Bundle saved_instance_state) {
        super.onCreate(saved_instance_state);
        setContentView(R.layout.login);

        String username = "st20332485";
        String password = "Password123";

        username_entry = findViewById(R.id.username_entry);
        password_entry = findViewById(R.id.password_entry);
        login_button = findViewById(R.id.login_button);
        show_password_button = findViewById(R.id.show_password_button);

        login_button.setOnClickListener(view -> {


            if (!username_entry.getText().toString().equals(username) || !password_entry.getText().toString().equals(password)) {

                //A message shows and the user's access is denied
                Toast.makeText(login.this, "Incorrect Login Details!", Toast.LENGTH_SHORT).show();

            }

            if (username_entry.getText().toString().equals(username) && password_entry.getText().toString().equals(password)) {

                Intent login_intent = new Intent(login.this, home.class);
                startActivity(login_intent);
                finish();
            }
        });

        show_password_button.setOnClickListener(view -> {

            int cursorStart = password_entry.getSelectionStart();
            int cursorEnd = password_entry.getSelectionEnd();

            password_visible = !password_visible;

            if (password_visible) {
                password_entry.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
                show_password_button.setImageResource(R.drawable.ic_visibility);
            } else {
                password_entry.setTransformationMethod(PasswordTransformationMethod.getInstance());
                show_password_button.setImageResource(R.drawable.ic_visibility_off);
            }

            if (cursorStart >= 0 && cursorEnd >= 0) {
                password_entry.setSelection(cursorStart, cursorEnd);
            }

        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        username_entry.setText("");
        password_entry.setText("");
    }
}

