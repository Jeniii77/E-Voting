package com.example.evotingsystem.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.example.evotingsystem.R;
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.utils.SharedPrefManager;

public class VoterDashboardActivity extends BaseActivity {

    private TextView tvWelcome;
    private Button btnRegister, btnVote, btnResults, btnVerify, btnLogout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voter_dashboard);

        initializeViews();
        setupUserWelcome();
        setupClickListeners();
    }

    private void initializeViews() {
        tvWelcome = findViewById(R.id.tvWelcome);
        btnRegister = findViewById(R.id.btnRegister);
        btnVote = findViewById(R.id.btnVote);
        btnResults = findViewById(R.id.btnResults);
        btnVerify = findViewById(R.id.btnVerify);
        btnLogout = findViewById(R.id.btnLogout);

        // REMOVE btnLanguage reference if it exists
    }

    private void setupUserWelcome() {
        User user = SharedPrefManager.getInstance(this).getUser();
        if (user != null) {
            String welcomeMessage = getString(R.string.welcome_voter) + " " + user.getUsername() + "!";
            tvWelcome.setText(welcomeMessage);
        }
    }

    private void setupClickListeners() {
        btnRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, VoterRegistrationActivity.class));
        });

        btnVote.setOnClickListener(v -> {
            startActivity(new Intent(this, ElectionsActivity.class));
        });

        btnResults.setOnClickListener(v -> {
            Intent intent = new Intent(this, ElectionsActivity.class);
            intent.putExtra("showResultsOnly", true);
            startActivity(intent);
        });

        btnVerify.setOnClickListener(v -> {
            startActivity(new Intent(this, VerificationActivity.class));
        });

        btnLogout.setOnClickListener(v -> {
            SharedPrefManager.getInstance(this).logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();
        });
    }
}