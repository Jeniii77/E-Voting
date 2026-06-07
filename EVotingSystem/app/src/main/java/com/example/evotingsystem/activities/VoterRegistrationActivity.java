package com.example.evotingsystem.activities;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.utils.BlindSignatureClient;
import com.example.evotingsystem.utils.BiometricUtils;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VoterRegistrationActivity extends BaseActivity  {

    private EditText etGovernmentId, etFullName, etEmail, etPhone;
    private Button btnVerifyIdentity, btnGetAnonymousToken, btnProceedToVote;
    private ProgressBar progressBar;
    private TextView tvStatus;
    private BlindSignatureClient blindSignatureClient;
    private String currentSessionId;
    private BigInteger currentBlindingFactor;
    private Long currentIdentityId;
    private Long currentElectionId = 1L;
    private boolean isIdentityVerified = false;
    private boolean hasAnonymousToken = false;
    private boolean isBiometricVerified = false;
    private BiometricUtils biometricUtils;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voter_registration);

        initializeViews();
        setupClickListeners();
        initializeBiometric();

        if (getIntent().hasExtra("electionId")) {
            currentElectionId = getIntent().getLongExtra("electionId", 1L);
        }

        // Set test data for development
        etGovernmentId.setText("123456789012");
        etFullName.setText("Test Voter");
        etEmail.setText("test@example.com");
        etPhone.setText("9876543210");
    }

    private void initializeViews() {
        etGovernmentId = findViewById(R.id.etGovernmentId);
        etFullName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPhone = findViewById(R.id.etPhone);
        btnVerifyIdentity = findViewById(R.id.btnVerifyIdentity);
        btnGetAnonymousToken = findViewById(R.id.btnGetAnonymousToken);
        btnProceedToVote = findViewById(R.id.btnProceedToVote);
        progressBar = findViewById(R.id.progressBar);
        tvStatus = findViewById(R.id.tvStatus);

        btnGetAnonymousToken.setEnabled(false);
        btnProceedToVote.setEnabled(false);
        updateStatus("Ready to start KYC verification");
    }

    private void setupClickListeners() {
        btnVerifyIdentity.setOnClickListener(v -> startKYCVerification());
        btnGetAnonymousToken.setOnClickListener(v -> getAnonymousToken());
        btnProceedToVote.setOnClickListener(v -> proceedToVoting());
    }

    private void initializeBiometric() {
        biometricUtils = new BiometricUtils(this);
        String biometricStatus = BiometricUtils.getBiometricStatusMessage(this);
        updateStatus("Biometric Status: " + biometricStatus);

        if (BiometricUtils.isBiometricAvailable(this)) {
            Toast.makeText(this, "Biometric authentication available", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Biometric not available - using standard verification", Toast.LENGTH_LONG).show();
        }
    }

    private void startKYCVerification() {
        String governmentId = etGovernmentId.getText().toString().trim();
        String fullName = etFullName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();

        if (governmentId.isEmpty()) {
            etGovernmentId.setError("Government ID required");
            return;
        }
        if (fullName.isEmpty()) {
            etFullName.setError("Full name required");
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnVerifyIdentity.setEnabled(false);
        updateStatus("Starting KYC verification with government records...");

        Map<String, Object> request = new HashMap<>();
        request.put("governmentId", governmentId);
        request.put("fullName", fullName);
        request.put("email", email);
        request.put("phone", phone);
        request.put("electionId", currentElectionId);

        Call<ApiResponse<Map<String, Object>>> call = RetrofitClient.getInstance(this)
                .getApiService().verifyIdentity(request);

        call.enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Object>>> call, Response<ApiResponse<Map<String, Object>>> response) {
                progressBar.setVisibility(View.GONE);
                btnVerifyIdentity.setEnabled(true);

                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    handleKYCVerificationSuccess(response.body().getData());
                } else {
                    updateStatus("KYC verification failed");
                    String errorMessage = "Verification failed";
                    if (response.body() != null) {
                        errorMessage = response.body().getMessage();
                    }
                    Toast.makeText(VoterRegistrationActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                btnVerifyIdentity.setEnabled(true);
                updateStatus("Network error during KYC verification");
                Toast.makeText(VoterRegistrationActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void handleKYCVerificationSuccess(Map<String, Object> responseData) {
        try {
            currentSessionId = (String) responseData.get("sessionId");
            String blindingFactorStr = (String) responseData.get("blindingFactor");

            // ✅ ADD DEBUG LOGGING
            Log.d("REGISTRATION_DEBUG", "KYC Response Session ID: " + currentSessionId);
            Log.d("REGISTRATION_DEBUG", "KYC Response Blinding Factor: " + blindingFactorStr);

            if (currentSessionId == null) {
                Toast.makeText(this, "No session ID in KYC response!", Toast.LENGTH_LONG).show();
                updateStatus("KYC verification failed: No session ID");
                return;
            }

            if (blindingFactorStr == null) {
                Toast.makeText(this, "No blinding factor in KYC response!", Toast.LENGTH_LONG).show();
                updateStatus("KYC verification failed: No blinding factor");
                return;
            }

            // ✅ REMOVE THESE LINES - They don't exist in response!
            // String publicModulusStr = (String) responseData.get("publicModulus");
            // currentIdentityId = ((Number) responseData.get("identityId")).longValue();

            // ✅ You need to get public modulus from a different endpoint
            // For now, let's get it from the elections public key endpoint
            getPublicKeyAndInitialize(blindingFactorStr);

            isIdentityVerified = true;

            // Check if biometric is available
            if (BiometricUtils.isBiometricAvailable(this)) {
                updateStatus("✅ KYC verification successful! Biometric verification required for token.");
                startBiometricAuthentication();
            } else {
                // Fallback: enable token button directly
                btnGetAnonymousToken.setEnabled(true);
                updateStatus("✅ KYC verification successful! You can now get your anonymous voting token.");
            }

            Toast.makeText(this, "Identity verified successfully!", Toast.LENGTH_SHORT).show();

        } catch (Exception e) {
            updateStatus("Error processing KYC response: " + e.getMessage());
            Toast.makeText(this, "Error processing verification response: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            Log.e("REGISTRATION_DEBUG", "KYC response processing error", e);
        }
    }

    private void getPublicKeyAndInitialize(String blindingFactorStr) {
        // Get public key for blind signature
        RetrofitClient.getInstance(this).getApiService().getPublicKey()
                .enqueue(new Callback<Map<String, String>>() {
                    @Override
                    public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            String publicKeyStr = response.body().get("publicKey");
                            if (publicKeyStr != null) {
                                BigInteger publicModulus = new BigInteger(publicKeyStr);
                                blindSignatureClient = new BlindSignatureClient(publicModulus);
                                currentBlindingFactor = new BigInteger(blindingFactorStr);
                            }
                        } else {
                            // Fallback to default modulus for testing
                            initializeWithDefaultModulus(blindingFactorStr);
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, String>> call, Throwable t) {
                        // Fallback to default modulus for testing
                        initializeWithDefaultModulus(blindingFactorStr);
                    }
                });
    }

    private void initializeWithDefaultModulus(String blindingFactorStr) {
        // For testing only - use a default modulus
        try {
            BigInteger defaultModulus = new BigInteger("32317006071311007300714876688669951960444102669715484032130345427524655138867890893197201411522913463688717960921898019494119559150490921095088152386448283120630877367300996091750197750389652106796057638384067568276792218642619756161838094338476170470581645852036305042887575891541065808607552399123930385521914333389668342420684974786564569494856176035326322058077805659331026192708460314150258592864177116725943603718461857357598351152301645904403697613233287231227125684710820209725157101726931323469678542580656697935045997268352998638215525166389437335543602135433229604645318478604952148193555853611059596230656");
            blindSignatureClient = new BlindSignatureClient(defaultModulus);
            currentBlindingFactor = new BigInteger(blindingFactorStr);
        } catch (Exception e) {
            Toast.makeText(this, "Failed to initialize cryptographic client", Toast.LENGTH_LONG).show();
        }
    }

    private void startBiometricAuthentication() {
        biometricUtils.authenticate(new BiometricUtils.BiometricAuthCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    isBiometricVerified = true;
                    btnGetAnonymousToken.setEnabled(true);
                    updateStatus("✅ Biometric verification successful! You can now get your anonymous voting token.");
                    Toast.makeText(VoterRegistrationActivity.this, "Biometric verification successful", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onError(int errorCode, CharSequence errString) {
                runOnUiThread(() -> {
                    updateStatus("Biometric verification failed: " + errString);
                    Toast.makeText(VoterRegistrationActivity.this, "Biometric verification failed: " + errString, Toast.LENGTH_LONG).show();
                    // Fallback: allow token generation without biometric
                    if (errorCode == androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                        showBiometricFallbackDialog();
                    }
                });
            }

            @Override
            public void onFailed() {
                runOnUiThread(() -> {
                    updateStatus("Biometric verification failed - try again");
                    Toast.makeText(VoterRegistrationActivity.this, "Biometric verification failed", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void showBiometricFallbackDialog() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Biometric Verification Cancelled")
                .setMessage("You can proceed without biometric verification, but your token will have standard security. Continue?")
                .setPositiveButton("Continue Without Biometric", (dialog, which) -> {
                    isBiometricVerified = true; // Mark as verified for fallback
                    btnGetAnonymousToken.setEnabled(true);
                    updateStatus("✅ KYC verified (standard security). You can now get your anonymous voting token.");
                })
                .setNegativeButton("Try Again", (dialog, which) -> {
                    startBiometricAuthentication();
                })
                .setCancelable(false)
                .show();
    }

    private void getAnonymousToken() {
        if (!isIdentityVerified) {
            Toast.makeText(this, "Please complete KYC verification first", Toast.LENGTH_SHORT).show();
            return;
        }

        // For enhanced security, require biometric if available
        if (BiometricUtils.isBiometricAvailable(this) && !isBiometricVerified) {
            Toast.makeText(this, "Biometric verification required for enhanced security", Toast.LENGTH_LONG).show();
            startBiometricAuthentication();
            return;
        }

        // Start blind signature process
        startBlindSignatureProcess();
    }

    private void startBlindSignatureProcess() {
        try {
            updateStatus("Starting blind signature process...");

            // Generate secure token message
            BigInteger tokenMessage = blindSignatureClient.createSecureTokenMessage(
                    currentElectionId,
                    currentSessionId);

            Log.d("BLIND_SIGNING_DEBUG", "Token message generated: " + tokenMessage.toString().substring(0, Math.min(30, tokenMessage.toString().length())) + "...");

            // Blind the message
            BigInteger blindedMessage = blindSignatureClient.blindMessage(
                    tokenMessage,
                    currentBlindingFactor);

            Log.d("BLIND_SIGNING_DEBUG", "Blinded message: " + blindedMessage.toString().substring(0, Math.min(30, blindedMessage.toString().length())) + "...");

            // 🔥 FIX: Check if blinded message is valid
            if (blindedMessage.equals(BigInteger.ZERO)) {
                throw new RuntimeException("Blinded message resulted in zero - cryptographic error");
            }

            // Send for blind signing
            performBlindSigning(blindedMessage);

        } catch (Exception e) {
            updateStatus("Blind signature setup failed: " + e.getMessage());
            Toast.makeText(this, "Blind signature failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            Log.e("REGISTRATION_DEBUG", "Blind signature setup error", e);

            // 🔥 FIX: Offer retry option
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Blind Signature Error")
                    .setMessage("Failed to setup blind signature. Would you like to retry?")
                    .setPositiveButton("Retry", (dialog, which) -> {
                        // Clear current blinding factor and get new one
                        currentBlindingFactor = null;
                        updateStatus("Retrying blind signature process...");
                        getAnonymousToken();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }
    }

    private void performBlindSigning(BigInteger blindedMessage) {
        updateStatus("Performing blind signing...");

        // 🔥 FIX: ADD DEBUG LOGGING
        Log.d("BLIND_SIGNING_DEBUG", "Blinded message to sign: " + blindedMessage.toString());
        Log.d("BLIND_SIGNING_DEBUG", "Blinded message length: " + blindedMessage.toString().length());
        Log.d("BLIND_SIGNING_DEBUG", "Is blinded message zero? " + blindedMessage.equals(BigInteger.ZERO));
        Log.d("BLIND_SIGNING_DEBUG", "Session ID: " + currentSessionId);

        Map<String, Object> request = new HashMap<>();
        request.put("sessionId", currentSessionId);
        request.put("blindedMessage", blindedMessage.toString());

        progressBar.setVisibility(View.VISIBLE);
        btnGetAnonymousToken.setEnabled(false);

        RetrofitClient.getInstance(this)
                .getApiService()
                .performBlindSigning(request)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call, Response<ApiResponse<Map<String, Object>>> response) {
                        progressBar.setVisibility(View.GONE);
                        btnGetAnonymousToken.setEnabled(true);

                        if (response.code() == 429) {
                            updateStatus("Server busy. Please wait and try again.");
                            Toast.makeText(
                                    VoterRegistrationActivity.this,
                                    "Too many requests. Please wait a few seconds.",
                                    Toast.LENGTH_LONG
                            ).show();
                            return;
                        }

                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            String blindedSignatureStr = (String) response.body().getData().get("blindedSignature");

                            // 🔥 FIX: CHECK FOR ZERO SIGNATURE FROM SERVER
                            if (blindedSignatureStr == null || blindedSignatureStr.equals("0")) {
                                Log.e("BLIND_SIGNING_DEBUG", "Server returned zero signature: " + blindedSignatureStr);
                                updateStatus("Server error: Invalid signature received");
                                Toast.makeText(
                                        VoterRegistrationActivity.this,
                                        "Server returned invalid signature. Please try KYC verification again.",
                                        Toast.LENGTH_LONG
                                ).show();

                                // Reset and ask user to retry KYC
                                isIdentityVerified = false;
                                btnGetAnonymousToken.setEnabled(false);
                                updateStatus("Please restart KYC verification");
                                return;
                            }

                            try {
                                BigInteger blindedSignature = new BigInteger(blindedSignatureStr);
                                Log.d("BLIND_SIGNING_DEBUG", "Received blinded signature: " + blindedSignatureStr.substring(0, Math.min(50, blindedSignatureStr.length())) + "...");

                                BigInteger unblindedSignature = blindSignatureClient.unblindSignature(
                                        blindedSignature,
                                        currentBlindingFactor);

                                Log.d("BLIND_SIGNING_DEBUG", "Successfully unblinded signature");
                                issueFinalToken(unblindedSignature);

                            } catch (Exception e) {
                                Log.e("BLIND_SIGNING_DEBUG", "Error processing signature: " + e.getMessage());
                                updateStatus("Signature processing failed: " + e.getMessage());
                                Toast.makeText(
                                        VoterRegistrationActivity.this,
                                        "Signature error: " + e.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        } else {
                            String errorMsg = "Blind signing failed";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            updateStatus("Blind signing failed: " + errorMsg);
                            Toast.makeText(
                                    VoterRegistrationActivity.this,
                                    "Blind signing failed: " + errorMsg,
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        progressBar.setVisibility(View.GONE);
                        btnGetAnonymousToken.setEnabled(true);
                        updateStatus("Network error during blind signing");
                        Toast.makeText(
                                VoterRegistrationActivity.this,
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void issueFinalToken(BigInteger unblindedSignature) {
        updateStatus("Issuing anonymous voting token...");
        progressBar.setVisibility(View.VISIBLE);

        Map<String, Object> request = new HashMap<>();
        request.put("sessionId", currentSessionId);
        request.put("electionId", currentElectionId);
        request.put("unblindedSignature", unblindedSignature.toString());
        request.put("blindingFactor", currentBlindingFactor.toString());

        RetrofitClient.getInstance(this)
                .getApiService()
                .issueAnonymousToken(request)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call, Response<ApiResponse<Map<String, Object>>> response) {
                        progressBar.setVisibility(View.GONE);

                        // ✅ FIX: HANDLE RATE LIMIT
                        if (response.code() == 429) {
                            updateStatus("Server busy. Please retry.");
                            Toast.makeText(
                                    VoterRegistrationActivity.this,
                                    "Too many requests. Please wait.",
                                    Toast.LENGTH_LONG
                            ).show();
                            return;
                        }

                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            String token = response.body().getData().get("anonymousToken").toString();
                            saveAnonymousToken(token);
                            hasAnonymousToken = true;
                            updateStatus("✅ Anonymous token issued successfully!");
                            enableProceedToVote();
                            Toast.makeText(
                                    VoterRegistrationActivity.this,
                                    "Anonymous voting token issued!",
                                    Toast.LENGTH_LONG
                            ).show();
                        } else {
                            updateStatus("Token issuance failed");
                            Toast.makeText(
                                    VoterRegistrationActivity.this,
                                    "Token issuance failed",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        progressBar.setVisibility(View.GONE);
                        updateStatus("Network error during token issuance");
                        Toast.makeText(
                                VoterRegistrationActivity.this,
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void saveAnonymousToken(String token) {
        SharedPreferences prefs = getSharedPreferences("EVotingTokens", MODE_PRIVATE);
        prefs.edit().putString("anonymous_token_" + currentElectionId, token).apply();
        Log.d("REGISTRATION_DEBUG", "Anonymous token saved for election: " + currentElectionId);
    }

    private void enableProceedToVote() {
        btnProceedToVote.setEnabled(true);
        btnProceedToVote.setBackgroundColor(ContextCompat.getColor(this, R.color.green));
        btnProceedToVote.setText("Proceed to Secure Voting");
    }

    private void proceedToVoting() {
        if (!hasAnonymousToken) {
            Toast.makeText(this, "Please get your anonymous voting token first", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, ElectionsActivity.class);
        intent.putExtra("has_anonymous_token", true);
        intent.putExtra("electionId", currentElectionId);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
        Toast.makeText(this, "You can now vote securely with your anonymous token!", Toast.LENGTH_LONG).show();
    }

    private void updateStatus(String message) {
        if (tvStatus != null) {
            tvStatus.setText("Status: " + message);
        }
    }

    // Helper method to check if user has anonymous token for this election
    public static boolean hasAnonymousTokenForElection(Context context, Long electionId) {
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        return prefs.getString("anonymous_token_" + electionId, null) != null;
    }

    // Helper method to save anonymous token after KYC registration
    public static void saveAnonymousToken(Context context, Long electionId, String token) {
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        prefs.edit().putString("anonymous_token_" + electionId, token).apply();
        Log.d("REGISTRATION_DEBUG", "Anonymous token saved for election: " + electionId);
    }

    // Helper method to get anonymous token for election
    public static String getAnonymousTokenForElection(Context context, Long electionId) {
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        return prefs.getString("anonymous_token_" + electionId, null);
    }

    // Helper method to remove anonymous token (after voting)
    public static void removeAnonymousToken(Context context, Long electionId) {
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        prefs.edit().remove("anonymous_token_" + electionId).apply();
        Log.d("REGISTRATION_DEBUG", "Anonymous token removed for election: " + electionId);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Clean up resources if needed
    }
}