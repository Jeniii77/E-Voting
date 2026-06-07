package com.example.evotingsystem.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.LoginRequest;
import com.example.evotingsystem.models.LoginResponse;
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.utils.SharedPrefManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends BaseActivity  {

    private static final String TAG = "LoginActivity";
    private EditText etUsername, etPassword;
    private Button btnLogin;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        Log.d(TAG, "LoginActivity created");

        initializeViews();

        // Check if already logged in
        if (SharedPrefManager.getInstance(this).isLoggedIn()) {
            User user = SharedPrefManager.getInstance(this).getUser();
            Log.d(TAG, "Already logged in, redirecting to: " + user.getRole());
            redirectBasedOnRole(user);
            finish();
            return;
        }

        setupClickListeners();
    }

    private void initializeViews() {
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        progressBar = findViewById(R.id.progressBar);
    }

    private void setupClickListeners() {
        btnLogin.setOnClickListener(v -> loginUser());
    }

    private void loginUser() {
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (username.isEmpty()) {
            etUsername.setError("Username required");
            return;
        }
        if (password.isEmpty()) {
            etPassword.setError("Password required");
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnLogin.setEnabled(false);

        LoginRequest loginRequest = new LoginRequest(username, password);
        Log.d(TAG, "Attempting login for user: " + username);

        Call<ApiResponse<LoginResponse>> call = RetrofitClient.getInstance(this).getApiService().login(loginRequest);

        call.enqueue(new Callback<ApiResponse<LoginResponse>>() {
            @Override
            public void onResponse(Call<ApiResponse<LoginResponse>> call, Response<ApiResponse<LoginResponse>> response) {
                progressBar.setVisibility(View.GONE);
                btnLogin.setEnabled(true);

                Log.d(TAG, "Login response code: " + response.code());

                if (response.isSuccessful() && response.body() != null) {
                    ApiResponse<LoginResponse> apiResponse = response.body();

                    if (apiResponse.isSuccess()) {
                        LoginResponse loginData = apiResponse.getData();
                        Log.d(TAG, "Login successful for: " + loginData.getUsername());

                        // Initialize User object properly
                        User user = new User();
                        user.setUsername(loginData.getUsername());
                        user.setRole(loginData.getRole());
                        user.setToken(loginData.getToken());

                        // Save user to SharedPrefManager
                        SharedPrefManager.getInstance(LoginActivity.this).saveUser(user);

                        redirectBasedOnRole(user);
                        finish();

                    } else {
                        Log.w(TAG, "Login failed: " + apiResponse.getMessage());
                        Toast.makeText(LoginActivity.this, apiResponse.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                } else {
                    Log.e(TAG, "Login HTTP error: " + response.code());
                    String errorMsg = "Login failed: " + response.code();
                    if (response.code() == 401) {
                        errorMsg = "Invalid credentials";
                    } else if (response.code() == 500) {
                        errorMsg = "Server error, please try again";
                    }
                    Toast.makeText(LoginActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<LoginResponse>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                btnLogin.setEnabled(true);
                Log.e(TAG, "Login network error: " + t.getMessage(), t);
                Toast.makeText(LoginActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();

                // Clear the call to prevent memory leaks
                call.cancel();
            }
        });
    }

    private void redirectBasedOnRole(User user) {
        Intent intent;
        String role = user.getRole();

        Log.d(TAG, "Redirecting user with role: " + role);

        if (role != null) {
            // Normalize role string for better matching
            String normalizedRole = role.toUpperCase().trim();

            if (normalizedRole.contains("ELECTION_OFFICER") || normalizedRole.equals("ROLE_ELECTION_OFFICER")) {
                intent = new Intent(LoginActivity.this, ElectionOfficerDashboardActivity.class);
                Log.d(TAG, "Redirecting to ElectionOfficerDashboard");
            } else if (normalizedRole.contains("TRUSTEE") || normalizedRole.equals("ROLE_TRUSTEE")) {
                intent = new Intent(LoginActivity.this, TrusteeDashboardActivity.class);
                Log.d(TAG, "Redirecting to TrusteeDashboard");
            } else if (normalizedRole.contains("VOTER") || normalizedRole.equals("ROLE_VOTER")) {
                intent = new Intent(LoginActivity.this, VoterDashboardActivity.class);
                Log.d(TAG, "Redirecting to VoterDashboard");
            } else {
                // Default fallback based on username pattern
                if (user.getUsername().toLowerCase().contains("trustee")) {
                    intent = new Intent(LoginActivity.this, TrusteeDashboardActivity.class);
                } else if (user.getUsername().toLowerCase().contains("officer")) {
                    intent = new Intent(LoginActivity.this, ElectionOfficerDashboardActivity.class);
                } else {
                    intent = new Intent(LoginActivity.this, VoterDashboardActivity.class);
                }
                Log.w(TAG, "Unknown role '" + role + "', using fallback redirection");
            }
        } else {
            intent = new Intent(LoginActivity.this, VoterDashboardActivity.class);
            Log.e(TAG, "User role is null, defaulting to VoterDashboard");
        }

        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Error starting activity", e);
            Toast.makeText(this, "Error redirecting: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "LoginActivity destroyed");
    }

    // Add this method to LoginActivity or create a SettingsActivity
    private void showLanguageResetOption() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Reset Language / மொழியை மீட்டமைக்கவும்");
        builder.setMessage("Do you want to reset language selection? / மொழி தேர்வை மீட்டமைக்க விரும்புகிறீர்களா?");

        builder.setPositiveButton("Yes / ஆம்", (dialog, which) -> {
            // Clear language preference
            SharedPreferences sharedPreferences = getSharedPreferences("LanguagePrefs", MODE_PRIVATE);
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.remove("selected_language");
            editor.apply();

            // Go back to language selection
            Intent intent = new Intent(this, LanguageSelectionActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        builder.setNegativeButton("No / இல்லை", null);
        builder.show();
    }
}