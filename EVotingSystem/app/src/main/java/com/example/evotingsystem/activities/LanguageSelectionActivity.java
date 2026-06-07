package com.example.evotingsystem.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.MainActivity;

import java.util.Locale;

public class LanguageSelectionActivity extends AppCompatActivity {

    private Button btnEnglish, btnTamil;
    private SharedPreferences sharedPreferences;
    private static final String PREF_NAME = "LanguagePrefs";
    private static final String KEY_LANGUAGE = "selected_language";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ALWAYS show language selection - NO SKIPPING
        setContentView(R.layout.activity_language_selection);

        sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);

        initializeViews();
        setupClickListeners();
    }

    private void initializeViews() {
        btnEnglish = findViewById(R.id.btnEnglish);
        btnTamil = findViewById(R.id.btnTamil);
    }

    private void setupClickListeners() {
        btnEnglish.setOnClickListener(v -> selectLanguage("en"));
        btnTamil.setOnClickListener(v -> selectLanguage("ta"));
    }

    private void selectLanguage(String languageCode) {
        // Save language preference
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_LANGUAGE, languageCode);
        editor.apply();

        // Set language immediately
        setAppLocale(languageCode);

        // Go to MainActivity
        proceedToMainActivity();
    }

    private void setAppLocale(String languageCode) {
        Locale locale = new Locale(languageCode);
        Locale.setDefault(locale);

        android.content.res.Configuration config = new android.content.res.Configuration();
        config.locale = locale;
        getResources().updateConfiguration(config, getResources().getDisplayMetrics());
    }

    private void proceedToMainActivity() {
        Intent intent = new Intent(LanguageSelectionActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}