package com.example.evotingsystem.activities;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VerificationActivity extends BaseActivity  {

    private EditText etTrackingCode;
    private Button btnVerify;
    private TextView tvVerificationResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_verification);

        etTrackingCode = findViewById(R.id.etTrackingCode);
        btnVerify = findViewById(R.id.btnVerify);
        tvVerificationResult = findViewById(R.id.tvVerificationResult);

        // Clear previous results
        tvVerificationResult.setText("Enter tracking code to verify your vote");

        btnVerify.setOnClickListener(v -> verifyVote());
    }

    // In your VerificationActivity.java, update the verifyVote method:

    private void verifyVote() {
        String trackingCode = etTrackingCode.getText().toString().trim();

        if (trackingCode.isEmpty()) {
            etTrackingCode.setError("Enter tracking code");
            return;
        }

        // ✅ ADDED: Debug input tracking code
        Log.d("VERIFY_DEBUG", "=== VERIFICATION INPUT DEBUG ===");
        Log.d("VERIFY_DEBUG", "Input tracking code: " + trackingCode);
        Log.d("VERIFY_DEBUG", "Input length: " + trackingCode.length());
        Log.d("VERIFY_DEBUG", "Input characters: " + java.util.Arrays.toString(trackingCode.toCharArray()));
        Log.d("VERIFY_DEBUG", "=== END DEBUG ===");

        btnVerify.setEnabled(false);
        tvVerificationResult.setText("Verifying... Please wait");

        Log.d("VERIFY_DEBUG", "Starting verification for tracking code: " + trackingCode);

        RetrofitClient.getInstance(this).getApiService().verifyVote(trackingCode)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        btnVerify.setEnabled(true);

                        Log.d("VERIFY_DEBUG", "Response code: " + response.code());

                        if (response.isSuccessful() && response.body() != null) {
                            Map<String, Object> verificationData = response.body();

                            // Debug: Print all received data
                            Log.d("VERIFY_DEBUG", "Full response received");
                            for (Map.Entry<String, Object> entry : verificationData.entrySet()) {
                                Log.d("VERIFY_DEBUG", entry.getKey() + ": " + entry.getValue());
                            }

                            displayVerificationResult(verificationData);
                        } else {
                            Log.e("VERIFY_DEBUG", "Response not successful. Code: " + response.code());
                            tvVerificationResult.setText("Verification failed. Please try again.");
                            Toast.makeText(VerificationActivity.this, "Verification failed", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        btnVerify.setEnabled(true);
                        Log.e("VERIFY_DEBUG", "Network error: " + t.getMessage());
                        tvVerificationResult.setText("Network error. Please check connection.");
                        Toast.makeText(VerificationActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void displayVerificationResult(Map<String, Object> verificationData) {
        try {
            Log.d("VERIFY_DEBUG", "Displaying verification results...");

            // Extract values safely
            Object verifiedObj = verificationData.get("verified");
            Object voteExistsObj = verificationData.get("voteExists");
            Object inBulletinBoardObj = verificationData.get("inBulletinBoard");
            Object voteMatchesObj = verificationData.get("voteMatches");
            Object electionObj = verificationData.get("election");
            Object candidateObj = verificationData.get("candidate");
            Object verificationTimeObj = verificationData.get("verificationTime");
            Object messageObj = verificationData.get("message");

            // Convert to proper types with null checks
            boolean verified = verifiedObj instanceof Boolean ? (Boolean) verifiedObj : false;
            boolean voteExists = voteExistsObj instanceof Boolean ? (Boolean) voteExistsObj : false;
            boolean inBulletinBoard = inBulletinBoardObj instanceof Boolean ? (Boolean) inBulletinBoardObj : false;
            boolean voteMatches = voteMatchesObj instanceof Boolean ? (Boolean) voteMatchesObj : false;

            String election = electionObj != null ? electionObj.toString() : "Unknown";
            String candidate = candidateObj != null ? candidateObj.toString() : "Unknown";
            String verificationTime = verificationTimeObj != null ? verificationTimeObj.toString() : "Unknown";
            String message = messageObj != null ? messageObj.toString() : "";

            StringBuilder result = new StringBuilder();
            result.append("🔍 VERIFICATION RESULTS\n\n");

            result.append("Status: ").append(verified ? "✅ VERIFIED" : "❌ NOT VERIFIED").append("\n\n");
            result.append("Vote Exists: ").append(voteExists ? "✅ Yes" : "❌ No").append("\n");
            result.append("In Bulletin Board: ").append(inBulletinBoard ? "✅ Yes" : "❌ No").append("\n");
            result.append("Vote Matches: ").append(voteMatches ? "✅ Yes" : "❌ No").append("\n\n");

            result.append("Election: ").append(election).append("\n");
            result.append("Candidate: ").append(candidate).append("\n");
            result.append("Verified At: ").append(verificationTime).append("\n");

            if (!message.isEmpty()) {
                result.append("\nMessage: ").append(message);
            }

            tvVerificationResult.setText(result.toString());
            Log.d("VERIFY_DEBUG", "Results displayed successfully");

        } catch (Exception e) {
            Log.e("VERIFY_DEBUG", "Error displaying results: " + e.getMessage());
            e.printStackTrace();

            // Show raw data for debugging
            StringBuilder errorResult = new StringBuilder();
            errorResult.append("⚠️ Error displaying formatted results\n\n");
            errorResult.append("Raw data received:\n\n");

            for (Map.Entry<String, Object> entry : verificationData.entrySet()) {
                errorResult.append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
            }

            errorResult.append("\nError: ").append(e.getMessage());
            tvVerificationResult.setText(errorResult.toString());
        }
    }

}