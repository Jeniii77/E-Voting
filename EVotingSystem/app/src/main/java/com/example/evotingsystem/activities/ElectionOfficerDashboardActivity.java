package com.example.evotingsystem.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.Election;
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.utils.SharedPrefManager;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ElectionOfficerDashboardActivity extends BaseActivity  {

    private TextView tvWelcome, tvTotalElections, tvActiveElections, tvTotalVotes, tvAwaitingThreshold;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_election_officer_dashboard);

        initializeViews();
        loadOfficerStats();
        loadThresholdStatus();

        User user = SharedPrefManager.getInstance(this).getUser();
        tvWelcome.setText("Welcome Election Officer, " + user.getUsername() + "!");

        setupClickListeners();
    }

    private void initializeViews() {
        tvWelcome = findViewById(R.id.tvWelcome);

        // These should match your XML IDs
        tvTotalElections = findViewById(R.id.tvTotalElections);
        tvActiveElections = findViewById(R.id.tvActiveElections);
        tvTotalVotes = findViewById(R.id.tvTotalVotes);

        // If you don't have tvTokenUtilization in XML, remove or create it
        // For now, let's create a placeholder TextView
        tvAwaitingThreshold = findViewById(R.id.tvAwaitingThreshold);

        // If tvAwaitingThreshold doesn't exist in XML, create it programmatically
        if (tvAwaitingThreshold == null) {
            // Create TextView programmatically
            tvAwaitingThreshold = new TextView(this);
            tvAwaitingThreshold.setText("0 awaiting");
            // Add it to your layout
        }
    }

    private void setupClickListeners() {
        Button btnManageElections = findViewById(R.id.btnManageElections);
        Button btnViewResults = findViewById(R.id.btnViewResults);
        Button btnTokenStats = findViewById(R.id.btnTokenStats);
        Button btnThresholdStatus = findViewById(R.id.btnThresholdStatus);
        Button btnLogout = findViewById(R.id.btnLogout);

        btnManageElections.setOnClickListener(v -> {
            startActivity(new Intent(this, ElectionsActivity.class));
        });

        btnViewResults.setOnClickListener(v -> {
            Intent intent = new Intent(this, ElectionsActivity.class);
            intent.putExtra("showResultsOnly", true);
            startActivity(intent);
        });

        btnTokenStats.setOnClickListener(v -> {
            showTokenStatistics();
        });

        btnThresholdStatus.setOnClickListener(v -> {
            Intent intent = new Intent(this, ThresholdDecryptionActivity.class);
            startActivity(intent);
        });

        btnLogout.setOnClickListener(v -> {
            SharedPrefManager.getInstance(this).logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();
        });
    }

    private void loadOfficerStats() {
        RetrofitClient.getInstance(this).getApiService().getOfficerStats()
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> stats = response.body().getData();
                            updateStatsUI(stats);
                        } else {
                            Toast.makeText(ElectionOfficerDashboardActivity.this,
                                    "Failed to load stats", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(ElectionOfficerDashboardActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void loadThresholdStatus() {
        RetrofitClient.getInstance(this).getApiService().getElectionsAwaitingThreshold()
                .enqueue(new Callback<ApiResponse<List<Election>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<Election>>> call,
                                           Response<ApiResponse<List<Election>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            List<Election> elections = response.body().getData();
                            int awaitingCount = elections.size();
                            tvAwaitingThreshold.setText(awaitingCount + " awaiting decryption");
                        } else {
                            tvAwaitingThreshold.setText("Error loading");
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<Election>>> call, Throwable t) {
                        tvAwaitingThreshold.setText("Network error");
                    }
                });
    }

    private void updateStatsUI(Map<String, Object> stats) {
        if (tvTotalElections != null) {
            Object totalElections = stats.get("totalElections");
            tvTotalElections.setText(totalElections != null ? totalElections.toString() : "0");
        }
        if (tvActiveElections != null) {
            Object activeElections = stats.get("activeElections");
            tvActiveElections.setText(activeElections != null ? activeElections.toString() : "0");
        }
        if (tvTotalVotes != null) {
            Object totalVotes = stats.get("totalVotesCast");
            tvTotalVotes.setText(totalVotes != null ? totalVotes.toString() : "0");
        }

        // Handle token utilization if it exists
        if (stats.containsKey("tokensIssued") && stats.containsKey("tokensUsed")) {
            try {
                int tokensIssued = (int) stats.get("tokensIssued");
                int tokensUsed = (int) stats.get("tokensUsed");
                double utilization = (tokensUsed * 100.0) / tokensIssued;
                // If you have a TextView for this, update it
            } catch (Exception e) {
                // Ignore
            }
        }
    }

    private void showTokenStatistics() {
        RetrofitClient.getInstance(this).getApiService().getTokenAnalytics()
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> analytics = response.body().getData();
                            showTokenAnalyticsDialog(analytics);
                        } else {
                            Toast.makeText(ElectionOfficerDashboardActivity.this,
                                    "Failed to load token analytics", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(ElectionOfficerDashboardActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showTokenAnalyticsDialog(Map<String, Object> analytics) {
        StringBuilder analyticsText = new StringBuilder("Token Analytics:\n\n");
        analyticsText.append("Total Tokens Issued: ").append(analytics.get("totalTokensIssued")).append("\n");
        analyticsText.append("Tokens Used: ").append(analytics.get("tokensUsed")).append("\n");
        analyticsText.append("Tokens Expired: ").append(analytics.get("tokensExpired")).append("\n");
        analyticsText.append("Tokens Remaining: ").append(analytics.get("tokensRemaining")).append("\n");
        analyticsText.append("Utilization Rate: ").append(analytics.get("utilizationRate")).append("\n");

        new android.app.AlertDialog.Builder(this)
                .setTitle("Token Statistics")
                .setMessage(analyticsText.toString())
                .setPositiveButton("Close", null)
                .show();
    }
}