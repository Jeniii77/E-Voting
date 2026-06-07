package com.example.evotingsystem.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.Election;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ThresholdDecryptionActivity extends BaseActivity  {

    private LinearLayout layoutElections;
    private TextView tvStatusMessage;
    private Handler timeoutHandler = new Handler();
    private static final int TIMEOUT_MS = 10000; // 10 seconds

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_threshold_decryption);

        // ✅ FIX FOR "has no registered input channel" error
        try {
            getWindow().setFlags(
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
            );
        } catch (Exception e) {
            Log.e("WindowFix", "Error setting window flags: " + e.getMessage());
        }

        layoutElections = findViewById(R.id.layoutElections);
        tvStatusMessage = findViewById(R.id.tvStatusMessage);
        Button btnRefresh = findViewById(R.id.btnRefresh);
        Button btnBack = findViewById(R.id.btnBack);

        btnRefresh.setOnClickListener(v -> loadElectionsAwaitingThreshold());
        btnBack.setOnClickListener(v -> finish());

        loadElectionsAwaitingThreshold();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Clear any pending timeouts
        timeoutHandler.removeCallbacksAndMessages(null);
    }

    private void loadElectionsAwaitingThreshold() {
        layoutElections.removeAllViews();
        tvStatusMessage.setText("Loading...");

        RetrofitClient.getInstance(this).getApiService().getElectionsAwaitingThreshold()
                .enqueue(new Callback<ApiResponse<List<Election>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<Election>>> call,
                                           Response<ApiResponse<List<Election>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            List<Election> elections = response.body().getData();
                            displayElections(elections);
                        } else {
                            tvStatusMessage.setText("Failed to load elections");
                            Toast.makeText(ThresholdDecryptionActivity.this,
                                    "Failed to load elections", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<Election>>> call, Throwable t) {
                        tvStatusMessage.setText("Network error");
                        Toast.makeText(ThresholdDecryptionActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void displayElections(List<Election> elections) {
        layoutElections.removeAllViews();

        if (elections == null || elections.isEmpty()) {
            tvStatusMessage.setText("No elections awaiting threshold decryption");
            return;
        }

        tvStatusMessage.setText("Elections awaiting threshold decryption: " + elections.size());

        for (Election election : elections) {
            View electionView = getLayoutInflater().inflate(R.layout.item_election_threshold, layoutElections, false);

            TextView tvTitle = electionView.findViewById(R.id.tvElectionTitle);
            TextView tvId = electionView.findViewById(R.id.tvElectionId);
            Button btnCheckStatus = electionView.findViewById(R.id.btnCheckStatus);

            tvTitle.setText(election.getTitle());
            tvId.setText("ID: " + election.getId());

            // Set click listener with timeout protection
            btnCheckStatus.setOnClickListener(v -> {
                checkElectionThresholdStatusWithProgress(election.getId(), election.getTitle());
            });

            layoutElections.addView(electionView);
        }
    }

    private void checkElectionThresholdStatusWithProgress(Long electionId, String electionTitle) {
        // Show progress dialog
        android.app.ProgressDialog progressDialog = new android.app.ProgressDialog(this);
        progressDialog.setMessage("Checking threshold status...");
        progressDialog.setCancelable(true);
        progressDialog.setOnCancelListener(dialog -> {
            // User cancelled, clear timeout
            timeoutHandler.removeCallbacksAndMessages(null);
        });
        progressDialog.show();

        // Set timeout
        Runnable timeoutRunnable = new Runnable() {
            @Override
            public void run() {
                if (progressDialog.isShowing()) {
                    progressDialog.dismiss();
                    Toast.makeText(ThresholdDecryptionActivity.this,
                            "Request timeout. Server may be busy. Try again.", Toast.LENGTH_LONG).show();
                }
            }
        };
        timeoutHandler.postDelayed(timeoutRunnable, TIMEOUT_MS);

        RetrofitClient.getInstance(this).getApiService().getThresholdStatus(electionId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        // Remove timeout
                        timeoutHandler.removeCallbacks(timeoutRunnable);

                        if (progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }

                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> status = response.body().getData();
                            showThresholdStatusDialog(electionId,electionTitle, status);
                        } else {
                            String errorMsg = "Failed to get threshold status";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                            }

                            // Check if this is a DKG-related error
                            if (errorMsg.contains("DKG") || errorMsg.contains("polynomial") ||
                                    errorMsg.contains("BigInteger") || errorMsg.contains("Invalid")) {
                                showDkgErrorDialog(electionId, electionTitle);
                            } else {
                                Toast.makeText(ThresholdDecryptionActivity.this,
                                        errorMsg, Toast.LENGTH_SHORT).show();
                            }
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        // Remove timeout
                        timeoutHandler.removeCallbacks(timeoutRunnable);

                        if (progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }

                        Toast.makeText(ThresholdDecryptionActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showThresholdStatusDialog(Long electionId,String electionTitle, Map<String, Object> status) {
        StringBuilder message = new StringBuilder();
        message.append("Election: ").append(electionTitle).append("\n\n");
        message.append("Threshold Status:\n");

        // Safely extract values
        Object totalTrusteesObj = status.get("totalTrustees");
        Object requiredThresholdObj = status.get("requiredThreshold");
        Object availableSharesObj = status.get("availableShares");
        Object canDecryptObj = status.get("canDecrypt");

        message.append("Total Trustees: ").append(totalTrusteesObj != null ? totalTrusteesObj : "N/A").append("\n");
        message.append("Required Threshold: ").append(requiredThresholdObj != null ? requiredThresholdObj : "N/A").append("\n");
        message.append("Shares Provided: ").append(availableSharesObj != null ? availableSharesObj : "N/A").append("\n");
        message.append("Can Decrypt: ").append(canDecryptObj != null ? canDecryptObj : "N/A").append("\n\n");

        boolean canDecrypt = false;
        if (canDecryptObj instanceof Boolean) {
            canDecrypt = (Boolean) canDecryptObj;
        } else if (canDecryptObj != null) {
            String canDecryptStr = canDecryptObj.toString().toLowerCase();
            canDecrypt = canDecryptStr.equals("true") || canDecryptStr.equals("yes");
        }

        if (canDecrypt) {
            message.append("✅ Ready for decryption!\n");
            message.append("Click 'Trigger Decryption' to publish results.");

            android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
            builder.setTitle("Threshold Decryption Status");
            builder.setMessage(message.toString());
            builder.setPositiveButton("Trigger Decryption", (dialog, which) -> {
                triggerThresholdDecryption(electionId);

            });
            builder.setNegativeButton("Close", null);
            builder.show();
        } else {
            try {
                int required = requiredThresholdObj != null ?
                        Integer.parseInt(requiredThresholdObj.toString()) : 0;
                int available = availableSharesObj != null ?
                        Integer.parseInt(availableSharesObj.toString()) : 0;
                int missing = Math.max(0, required - available);
                message.append("⏳ Waiting for ").append(missing).append(" more trustee(s)");
            } catch (NumberFormatException e) {
                message.append("⏳ Waiting for more trustees");
            }

            new android.app.AlertDialog.Builder(this)
                    .setTitle("Threshold Decryption Status")
                    .setMessage(message.toString())
                    .setPositiveButton("Close", null)
                    .show();
        }
    }

    private void showDkgErrorDialog(Long electionId, String electionTitle) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("⚠️ Share Submission Issue")
                .setMessage("This election has share format issues.\n\n" +
                        "Trustees cannot submit shares because:\n" +
                        "• Shares contain invalid characters\n" +
                        "• DKG data is mixed with regular shares\n\n" +
                        "Solution:\n" +
                        "1. Go back to Elections screen\n" +
                        "2. Click '⚡ Fix Share Issues' button\n" +
                        "3. Run the cleanup tool")
                .setPositiveButton("Go Back", (dialog, which) -> {
                    finish();
                })
                .setNegativeButton("Try Anyway", (dialog, which) -> {
                    // Optional: Directly open cleanup activity
                    Intent intent = new Intent(this, DkgCleanupActivity.class);
                    intent.putExtra("electionId", electionId);
                    intent.putExtra("electionTitle", electionTitle);
                    startActivity(intent);
                })
                .show();
    }

    private void triggerThresholdDecryption(Long electionId) {
        android.app.ProgressDialog progressDialog = new android.app.ProgressDialog(this);
        progressDialog.setMessage("Triggering decryption...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        // Set timeout for decryption too
        Runnable decryptionTimeout = () -> {
            if (progressDialog.isShowing()) {
                progressDialog.dismiss();
                Toast.makeText(ThresholdDecryptionActivity.this,
                        "Decryption timeout. Try again.", Toast.LENGTH_SHORT).show();
            }
        };
        timeoutHandler.postDelayed(decryptionTimeout, 15000); // 15 seconds for decryption

        Log.d("TRIGGER_DEBUG", "Triggering decryption for election: " + electionId);

        RetrofitClient.getInstance(this).getApiService().triggerThresholdDecryption(electionId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        timeoutHandler.removeCallbacks(decryptionTimeout);
                        progressDialog.dismiss();

                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(ThresholdDecryptionActivity.this,
                                    "Threshold decryption triggered successfully", Toast.LENGTH_SHORT).show();
                            loadElectionsAwaitingThreshold(); // Refresh list
                        } else {
                            Toast.makeText(ThresholdDecryptionActivity.this,
                                    "Failed to trigger decryption", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        timeoutHandler.removeCallbacks(decryptionTimeout);
                        progressDialog.dismiss();
                        Toast.makeText(ThresholdDecryptionActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }
}