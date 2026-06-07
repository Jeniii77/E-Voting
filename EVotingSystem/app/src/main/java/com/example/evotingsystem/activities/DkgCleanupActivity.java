package com.example.evotingsystem.activities;

import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.utils.SharedPrefManager;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DkgCleanupActivity extends BaseActivity  {

    private LinearLayout layoutContent;
    private TextView tvStatus;
    private Long currentElectionId;
    private String currentElectionTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dkg_cleanup);

        // Check if user is election officer
        User user = SharedPrefManager.getInstance(this).getUser();
        if (user == null || !user.getRole().equals("ELECTION_OFFICER")) {
            Toast.makeText(this, "Election officer access required", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Get election data from intent
        currentElectionId = getIntent().getLongExtra("electionId", -1);
        currentElectionTitle = getIntent().getStringExtra("electionTitle");

        if (currentElectionId == -1) {
            Toast.makeText(this, "Invalid election", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        layoutContent = findViewById(R.id.layoutContent);
        tvStatus = findViewById(R.id.tvStatus);
        Button btnCheck = findViewById(R.id.btnCheckDkg);
        Button btnClean = findViewById(R.id.btnCleanDkg);
        Button btnCleanShares = findViewById(R.id.btnCleanShares); // ✅ NEW
        Button btnBack = findViewById(R.id.btnBack);

        // ✅ UPDATE title
        TextView tvTitle = findViewById(R.id.tvTitle);
        tvTitle.setText("Fix Share Submission Issues");

        tvStatus.setText("Election: " + (currentElectionTitle != null ? currentElectionTitle : "ID: " + currentElectionId));

        btnCheck.setOnClickListener(v -> checkDkgIssues());
        btnClean.setOnClickListener(v -> cleanDkgData());
        btnCleanShares.setOnClickListener(v -> cleanSharesOnly()); // ✅ NEW
        btnBack.setOnClickListener(v -> finish());

        // Auto-check on start
        checkDkgIssues();
    }

    private void checkDkgIssues() {
        tvStatus.setText("Checking share issues...");
        layoutContent.removeAllViews();

        RetrofitClient.getInstance(this).getApiService()
                .checkDkgIssues(currentElectionId) // ✅ Uses officer endpoint
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> result = response.body().getData();
                            displayDkgStatus(result);
                        } else {
                            tvStatus.setText("Failed to check share issues");
                            Toast.makeText(DkgCleanupActivity.this,
                                    "Failed to check share issues", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        tvStatus.setText("Network error");
                        Toast.makeText(DkgCleanupActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void displayDkgStatus(Map<String, Object> status) {
        layoutContent.removeAllViews();

        Object totalTrusteesObj = status.get("totalTrustees");
        Object corruptedSharesObj = status.get("corruptedShares");
        Object hasDkgIssueObj = status.get("hasDkgIssue");

        int totalTrustees = 0;
        int corruptedShares = 0;
        boolean hasIssue = false;

        try {
            if (totalTrusteesObj instanceof Number) totalTrustees = ((Number) totalTrusteesObj).intValue();
            if (corruptedSharesObj instanceof Number) corruptedShares = ((Number) corruptedSharesObj).intValue();
            if (hasDkgIssueObj instanceof Boolean) hasIssue = (Boolean) hasDkgIssueObj;
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Display status
        TextView tvSummary = new TextView(this);
        tvSummary.setText("Share Status Summary:\n\n" +
                "Total Trustees: " + totalTrustees + "\n" +
                "Corrupted Shares: " + corruptedShares + "\n" +
                "Has Issue: " + (hasIssue ? "YES ⚠️" : "NO ✓"));
        tvSummary.setTextSize(16);
        tvSummary.setPadding(0, 0, 0, 20);
        layoutContent.addView(tvSummary);

        // Display recommendations
        TextView tvRecommendation = new TextView(this);
        if (hasIssue) {
            tvRecommendation.setText("⚠️ SHARE ISSUE DETECTED!\n\n" +
                    "Problem: Some trustees have corrupted shares.\n\n" +
                    "Symptoms:\n" +
                    "• Trustees cannot submit shares\n" +
                    "• Error: 'Invalid BigInteger'\n" +
                    "• Shares contain spaces or pipe characters\n\n" +
                    "Solution:\n" +
                    "1. Try 'Quick Fix Shares' (Recommended)\n" +
                    "2. If that fails, use 'Full Cleanup'");
            tvRecommendation.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        } else {
            tvRecommendation.setText("✓ No share issues detected.\n\n" +
                    "Trustees should be able to submit shares normally.");
            tvRecommendation.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
        }
        tvRecommendation.setTextSize(14);
        tvRecommendation.setPadding(0, 0, 0, 30);
        layoutContent.addView(tvRecommendation);

        tvStatus.setText("Check Complete - " + (hasIssue ? corruptedShares + " Corrupted Shares" : "No Issues"));
    }

    private void cleanDkgData() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("⚠️ Full Cleanup")
                .setMessage("This will:\n\n" +
                        "1. Remove all DKG data\n" +
                        "2. Regenerate ALL shares\n" +
                        "3. Trustees need to logout/login\n\n" +
                        "Use this if Quick Fix fails.")
                .setPositiveButton("Run Full Cleanup", (dialog, which) -> {
                    performDkgCleanup();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void cleanSharesOnly() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Quick Fix Shares")
                .setMessage("This will:\n\n" +
                        "1. Clean corrupted share formatting\n" +
                        "2. Keep existing shares if possible\n" +
                        "3. Trustees can submit immediately\n\n" +
                        "Try this first!")
                .setPositiveButton("Run Quick Fix", (dialog, which) -> {
                    performCleanSharesOnly();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performDkgCleanup() {
        android.app.ProgressDialog progressDialog = new android.app.ProgressDialog(this);
        progressDialog.setMessage("Running full cleanup...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        RetrofitClient.getInstance(this).getApiService()
                .cleanDkgData(currentElectionId) // ✅ Uses officer endpoint
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        progressDialog.dismiss();
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> result = response.body().getData();
                            showCleanupSuccess(result, "Full Cleanup");
                        } else {
                            Toast.makeText(DkgCleanupActivity.this,
                                    "Failed to run cleanup", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        progressDialog.dismiss();
                        Toast.makeText(DkgCleanupActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void performCleanSharesOnly() {
        android.app.ProgressDialog progressDialog = new android.app.ProgressDialog(this);
        progressDialog.setMessage("Running quick fix...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        RetrofitClient.getInstance(this).getApiService()
                .cleanSharesOnly(currentElectionId) // ✅ Uses officer endpoint
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        progressDialog.dismiss();
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> result = response.body().getData();
                            showCleanupSuccess(result, "Quick Fix");
                        } else {
                            Toast.makeText(DkgCleanupActivity.this,
                                    "Failed to run quick fix", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        progressDialog.dismiss();
                        Toast.makeText(DkgCleanupActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showCleanupSuccess(Map<String, Object> result, String fixType) {
        Object cleanedObj = result.get(fixType.equals("Quick Fix") ? "sharesCleaned" : "sharesRegenerated");
        Object totalTrusteesObj = result.get("totalTrustees");
        Object messageObj = result.get("message");

        int cleaned = 0;
        int totalTrustees = 0;
        String message = "Cleanup successful";

        try {
            if (cleanedObj instanceof Number) cleaned = ((Number) cleanedObj).intValue();
            if (totalTrusteesObj instanceof Number) totalTrustees = ((Number) totalTrusteesObj).intValue();
            if (messageObj instanceof String) message = (String) messageObj;
        } catch (Exception e) {
            e.printStackTrace();
        }

        new android.app.AlertDialog.Builder(this)
                .setTitle("✅ " + fixType + " Complete")
                .setMessage("Successfully fixed " + cleaned + "/" + totalTrustees + " shares!\n\n" +
                        message + "\n\n" +
                        (fixType.equals("Full Cleanup") ?
                                "Please inform trustees to:\n1. Logout and login again\n2. Get their new share\n3. Submit the share" :
                                "Trustees can now submit their shares!"))
                .setPositiveButton("OK", (dialog, which) -> {
                    // Refresh the check
                    checkDkgIssues();
                })
                .show();
    }
}