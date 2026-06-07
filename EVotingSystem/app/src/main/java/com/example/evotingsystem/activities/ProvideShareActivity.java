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
import com.example.evotingsystem.models.ApiResponse;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProvideShareActivity extends BaseActivity  {

    private TextView tvElectionId, tvEncryptedShare;
    private EditText etDecryptedShare;
    private Button btnSubmitShare, btnCancel;
    private Button btnVerifyShare;

    private Long electionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_provide_share);

        // Get Election ID
        electionId = getIntent().getLongExtra("electionId", -1);
        if (electionId == -1) {
            Toast.makeText(this, "Invalid election", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Bind UI
        tvElectionId = findViewById(R.id.tvElectionId);
        tvEncryptedShare = findViewById(R.id.tvEncryptedShare);
        etDecryptedShare = findViewById(R.id.etDecryptedShare);
        btnSubmitShare = findViewById(R.id.btnSubmitShare);
        btnCancel = findViewById(R.id.btnCancel);
        btnVerifyShare = findViewById(R.id.btnVerifyShare);

        tvElectionId.setText("Election ID: " + electionId);

        // Load Trustee Share
        loadEncryptedShare();

        // Verify Share Format First
        btnVerifyShare.setOnClickListener(v -> verifyShareFormat());

        // Submit Decrypted Share
        btnSubmitShare.setOnClickListener(v -> submitShare());

        btnCancel.setOnClickListener(v -> finish());
    }

    private void loadEncryptedShare() {
        RetrofitClient.getInstance(this)
                .getApiService()
                .getMyShare(electionId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            Map<String, Object> data = response.body().getData();
                            String encryptedShare = (String) data.get("encryptedShare");

                            if (encryptedShare != null) {
                                // ✅ DECODE BASE64 and show BOTH versions
                                try {
                                    // Check if it's Base64
                                    boolean isBase64 = encryptedShare.matches("^[A-Za-z0-9+/]+[=]{0,2}$");

                                    if (isBase64) {
                                        // Decode Base64 to get plain share
                                        byte[] decodedBytes = android.util.Base64.decode(encryptedShare, android.util.Base64.DEFAULT);
                                        String plainShare = new java.math.BigInteger(1, decodedBytes).toString();

                                        // Display both versions
                                        tvEncryptedShare.setText(
                                                "Base64 (encoded):\n" +
                                                        encryptedShare.substring(0, Math.min(50, encryptedShare.length())) + "...\n\n" +
                                                        "Plain (decoded):\n" +
                                                        plainShare.substring(0, Math.min(50, plainShare.length())) + "...\n\n" +
                                                        "Length: " + plainShare.length() + " digits\n" +
                                                        "✅ AUTO-FILLING PLAIN SHARE"
                                        );

                                        // ✅ AUTO-FILL the plain share in the input field
                                        etDecryptedShare.setText(plainShare);

                                    } else {
                                        // Not Base64, show as-is
                                        tvEncryptedShare.setText("Share (plain):\n" +
                                                encryptedShare.substring(0, Math.min(100, encryptedShare.length())) + "...");
                                    }

                                } catch (Exception e) {
                                    tvEncryptedShare.setText("Error decoding share: " + e.getMessage());
                                }

                            } else {
                                tvEncryptedShare.setText("ERROR: No share in response");
                            }

                        } else {
                            Toast.makeText(ProvideShareActivity.this,
                                    "Unable to load encrypted share",
                                    Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(ProvideShareActivity.this,
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    // Verify share format before submitting
    private void verifyShareFormat() {
        String decryptedShare = etDecryptedShare.getText().toString().trim();

        if (decryptedShare.isEmpty()) {
            etDecryptedShare.setError("Please enter share first");
            return;
        }

        // ✅ CHECK: Is this a Base64 string?
        boolean isBase64 = false;
        String plainShare = decryptedShare;

        try {
            // Try to decode as Base64
            if (decryptedShare.matches("^[A-Za-z0-9+/]+[=]{0,2}$")) {
                byte[] decodedBytes = android.util.Base64.decode(decryptedShare, android.util.Base64.DEFAULT);
                plainShare = new java.math.BigInteger(1, decodedBytes).toString();
                isBase64 = true;
                Log.d("SHARE_DEBUG", "Decoded Base64 to plain share: " + plainShare.substring(0, Math.min(50, plainShare.length())) + "...");
            }
        } catch (Exception e) {
            Log.d("SHARE_DEBUG", "Not a valid Base64 string: " + e.getMessage());
        }

        // Now verify the PLAIN share (not Base64)
        Map<String, String> request = new HashMap<>();
        request.put("electionId", String.valueOf(electionId));
        request.put("share", plainShare); // Send PLAIN share, not Base64

        boolean finalIsBase6 = isBase64;
        String finalPlainShare = plainShare;
        RetrofitClient.getInstance(this)
                .getApiService()
                .verifyShareSimple(request)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            String message = "✓ Share format is valid";
                            if (finalIsBase6) {
                                message += " (was Base64, decoded successfully)";
                            }

                            Toast.makeText(ProvideShareActivity.this,
                                    message,
                                    Toast.LENGTH_LONG).show();
                            etDecryptedShare.setError(null);

                            // If it was Base64, update the field with plain version
                            if (finalIsBase6) {
                                etDecryptedShare.setText(finalPlainShare);
                            }

                        } else {
                            String errorMsg = "Invalid share format";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            etDecryptedShare.setError(errorMsg);
                            Toast.makeText(ProvideShareActivity.this,
                                    errorMsg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(ProvideShareActivity.this,
                                "Verification error: " + t.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void submitShare() {
        String inputShare = etDecryptedShare.getText().toString().trim();

        if (inputShare.isEmpty()) {
            etDecryptedShare.setError("Decrypted share is required");
            return;
        }

        String plainShare;

        // ✅ Check if user pasted Base64 by accident
        try {
            if (inputShare.matches("^[A-Za-z0-9+/]+[=]{0,2}$")) {
                // It's Base64 - decode it
                byte[] decodedBytes = android.util.Base64.decode(inputShare, android.util.Base64.DEFAULT);
                plainShare = new java.math.BigInteger(1, decodedBytes).toString();
                Log.d("SHARE_DEBUG", "Auto-decoded Base64 input");
            } else {
                plainShare = inputShare;
            }
        } catch (Exception e) {
            Toast.makeText(this, "Invalid share format: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        // Clean the plain share (remove spaces, etc.)
        String cleanedShare = cleanShareString(plainShare);

        // Validate as BigInteger
        try {
            new java.math.BigInteger(cleanedShare);
        } catch (NumberFormatException e) {
            etDecryptedShare.setError("Invalid number format: " + e.getMessage());
            Toast.makeText(this, "Invalid share format", Toast.LENGTH_LONG).show();
            return;
        }

        // Submit to backend
        Map<String, String> request = new HashMap<>();
        request.put("electionId", String.valueOf(electionId));
        request.put("decryptedShare", cleanedShare);

        // ✅ ADD DEBUG LOGS HERE - RIGHT BEFORE API CALL
        Log.d("SUBMIT_DEBUG", "=== MAKING API CALL ===");
        Log.d("SUBMIT_DEBUG", "Endpoint: /api/trustee/provide-share");
        Log.d("SUBMIT_DEBUG", "Election ID: " + electionId);
        Log.d("SUBMIT_DEBUG", "Share length: " + cleanedShare.length());
        Log.d("SUBMIT_DEBUG", "First 50 chars of share: " +
                cleanedShare.substring(0, Math.min(50, cleanedShare.length())) + "...");
        Log.d("SUBMIT_DEBUG", "Full request: " + request.toString());

        RetrofitClient.getInstance(this)
                .getApiService()
                .provideShare(request)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {

                        // ✅ ADD RESPONSE DEBUG LOGS
                        Log.d("SUBMIT_DEBUG", "=== API RESPONSE ===");
                        Log.d("SUBMIT_DEBUG", "Response code: " + response.code());
                        Log.d("SUBMIT_DEBUG", "Response successful: " + response.isSuccessful());

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            Log.d("SUBMIT_DEBUG", "SUCCESS: " + response.body().getMessage());
                            Toast.makeText(ProvideShareActivity.this,
                                    "✅ Share submitted successfully!\n" +
                                            "Waiting for other trustees to submit their shares.",
                                    Toast.LENGTH_LONG).show();
                            finish();

                        } else {
                            String errorMsg = "Failed to submit share";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                            }

                            Log.d("SUBMIT_DEBUG", "ERROR: " + errorMsg);

                            // Handle specific errors
                            if (errorMsg.contains("DKG") || errorMsg.contains("Distributed") ||
                                    errorMsg.contains("polynomial") || errorMsg.contains("coefficient")) {
                                showDkgPolynomialErrorDialog();
                            } else if (errorMsg.contains("BigInteger") || errorMsg.contains("Invalid number")) {
                                showInvalidNumberErrorDialog(cleanedShare);
                            } else {
                                Toast.makeText(ProvideShareActivity.this,
                                        errorMsg, Toast.LENGTH_LONG).show();
                            }
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        // ✅ ADD FAILURE DEBUG LOG
                        Log.d("SUBMIT_DEBUG", "=== API FAILURE ===");
                        Log.d("SUBMIT_DEBUG", "Error: " + t.getMessage());
                        t.printStackTrace();

                        Toast.makeText(ProvideShareActivity.this,
                                "Submission error: " + t.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    // ✅ NEW: Clean share string by removing spaces and pipe characters
    private String cleanShareString(String share) {
        if (share == null || share.isEmpty()) {
            return share;
        }

        // Remove all spaces
        String cleaned = share.replaceAll("\\s+", "");

        // Remove pipe character and everything after it
        if (cleaned.contains("|")) {
            cleaned = cleaned.substring(0, cleaned.indexOf("|"));
        }

        // Remove any non-digit characters (except minus sign for negative numbers)
        cleaned = cleaned.replaceAll("[^0-9\\-]", "");

        return cleaned;
    }

    // ✅ NEW: Show dialog for cleaning share
    private void showShareCleaningDialog(String originalShare, String cleanedShare) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("⚠️ Share Cleaning Required")
                .setMessage("Your share contains invalid characters:\n\n" +
                        "Original: " + originalShare.substring(0, Math.min(50, originalShare.length())) + "...\n\n" +
                        "Cleaned: " + cleanedShare.substring(0, Math.min(50, cleanedShare.length())) + "...\n\n" +
                        "Do you want to use the cleaned version?")
                .setPositiveButton("Use Cleaned", (dialog, which) -> {
                    etDecryptedShare.setText(cleanedShare);
                    Toast.makeText(this, "Share cleaned. Click Submit again.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showShareCleaningDialog(String share) {
        String cleaned = cleanShareString(share);
        showShareCleaningDialog(share, cleaned);
    }

    // ✅ NEW: Show DKG polynomial error
    private void showDkgPolynomialErrorDialog() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("❌ DKG Polynomial Detected")
                .setMessage("ERROR: You have a DKG polynomial, not a regular threshold share!\n\n" +
                        "This happens when:\n" +
                        "1. Election was created with DKG option enabled\n" +
                        "2. Trustees were auto-generated with DKG\n\n" +
                        "Solution:\n" +
                        "1. Ask election officer to recreate election WITHOUT DKG\n" +
                        "2. Use manual trustee creation instead\n" +
                        "3. Setup threshold manually after adding trustees")
                .setPositiveButton("OK", null)
                .setNegativeButton("Contact Officer", (dialog, which) -> {
                    Toast.makeText(this, "Please notify election officer about DKG issue",
                            Toast.LENGTH_LONG).show();
                })
                .show();
    }

    // ✅ NEW: Show invalid number error
    private void showInvalidNumberErrorDialog(String share) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("❌ Invalid Share Format")
                .setMessage("The share must be a SINGLE continuous number.\n\n" +
                        "Your share appears to be:\n" +
                        "• Multiple numbers separated by spaces\n" +
                        "• Or contains pipe character (|)\n\n" +
                        "Example of valid share:\n" +
                        "123456789012345678901234567890\n\n" +
                        "Your share (first 50 chars):\n" +
                        share.substring(0, Math.min(50, share.length())) + "...")
                .setPositiveButton("OK", null)
                .show();
    }
}