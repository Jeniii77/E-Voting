package com.example.evotingsystem;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.activities.ElectionOfficerDashboardActivity;
import com.example.evotingsystem.activities.LoginActivity;
import com.example.evotingsystem.activities.TrusteeDashboardActivity;
import com.example.evotingsystem.activities.VoterDashboardActivity;
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.utils.SharedPrefManager;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final String PREF_NAME = "LanguagePrefs";
    private static final String KEY_LANGUAGE = "selected_language";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Apply saved language before setting content view
        applySavedLanguage();

        setContentView(R.layout.activity_main);
        Log.d(TAG, "MainActivity created");

        try {
            // Check if user is logged in
            if (SharedPrefManager.getInstance(this).isLoggedIn()) {
                User user = SharedPrefManager.getInstance(this).getUser();
                Log.d(TAG, "User logged in: " + user.getUsername() + ", Role: " + user.getRole());
                redirectBasedOnRole(user);
            } else {
                Log.d(TAG, "No user logged in, redirecting to LoginActivity");
                startActivity(new Intent(this, LoginActivity.class));
            }
            finish();

        } catch (Exception e) {
            Log.e(TAG, "Error in MainActivity", e);
            // Fallback to login screen
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        }
    }

    private void applySavedLanguage() {
        SharedPreferences sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String languageCode = sharedPreferences.getString(KEY_LANGUAGE, "en");

        Locale locale = new Locale(languageCode);
        Locale.setDefault(locale);

        android.content.res.Configuration config = new android.content.res.Configuration();
        config.locale = locale;
        getBaseContext().getResources().updateConfiguration(config,
                getBaseContext().getResources().getDisplayMetrics());
    }

    private void redirectBasedOnRole(User user) {
        Intent intent;
        String role = user.getRole();

        Log.d(TAG, "Redirecting based on role: " + role);

        if (role != null) {
            // Normalize role string for better matching
            String normalizedRole = role.toUpperCase().trim();

            if (normalizedRole.contains("ELECTION_OFFICER") || normalizedRole.equals("ROLE_ELECTION_OFFICER")) {
                intent = new Intent(this, ElectionOfficerDashboardActivity.class);
                Log.d(TAG, "Redirecting to ElectionOfficerDashboard");
            } else if (normalizedRole.contains("TRUSTEE") || normalizedRole.equals("ROLE_TRUSTEE")) {
                intent = new Intent(this, TrusteeDashboardActivity.class);
                Log.d(TAG, "Redirecting to TrusteeDashboard");
            } else if (normalizedRole.contains("VOTER") || normalizedRole.equals("ROLE_VOTER")) {
                intent = new Intent(this, VoterDashboardActivity.class);
                Log.d(TAG, "Redirecting to VoterDashboard");
            } else {
                // Default fallback based on username pattern
                if (user.getUsername().toLowerCase().contains("trustee")) {
                    intent = new Intent(this, TrusteeDashboardActivity.class);
                } else if (user.getUsername().toLowerCase().contains("officer")) {
                    intent = new Intent(this, ElectionOfficerDashboardActivity.class);
                } else {
                    intent = new Intent(this, VoterDashboardActivity.class);
                }
                Log.w(TAG, "Unknown role '" + role + "', using fallback redirection");
            }
        } else {
            intent = new Intent(this, LoginActivity.class);
            Log.e(TAG, "User role is null, redirecting to login");
        }

        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Error starting activity", e);
            // Final fallback
            startActivity(new Intent(this, LoginActivity.class));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "MainActivity destroyed");
    }
}