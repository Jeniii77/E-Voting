package com.example.evotingsystem.activities;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class BaseActivity extends AppCompatActivity {

    private static final String PREF_NAME = "LanguagePrefs";
    private static final String KEY_LANGUAGE = "selected_language";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Apply saved language BEFORE super.onCreate
        applySavedLanguage();
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        // Apply language to the base context
        Context context = updateLocale(newBase);
        super.attachBaseContext(context);
    }

    private void applySavedLanguage() {
        SharedPreferences sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String languageCode = sharedPreferences.getString(KEY_LANGUAGE, "en");

        setLocale(this, languageCode);
    }

    private Context updateLocale(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String languageCode = sharedPreferences.getString(KEY_LANGUAGE, "en");

        return setLocale(context, languageCode);
    }

    private Context setLocale(Context context, String languageCode) {
        Locale locale = new Locale(languageCode);
        Locale.setDefault(locale);

        android.content.res.Configuration config = new android.content.res.Configuration();
        config.locale = locale;

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            context = context.createConfigurationContext(config);
        } else {
            context.getResources().updateConfiguration(config, context.getResources().getDisplayMetrics());
        }

        return context;
    }
}