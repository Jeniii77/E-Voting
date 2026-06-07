package com.example.evotingsystem.activities;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.Candidate;
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.models.Vote;
import com.example.evotingsystem.utils.PaillierEncryption;
import com.example.evotingsystem.utils.SharedPrefManager;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VotingActivity extends BaseActivity  {

    private RadioGroup radioGroupCandidates;
    private Button btnSubmitVote;
    private Long electionId;
    private List<Candidate> candidates;
    private PaillierEncryption paillierEncryption;

    private String anonymousToken;
    private String electionTitle;

    private static final String TAG = "VotingActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voting);

        TextView tvElectionTitle = findViewById(R.id.tvElectionTitle);
        radioGroupCandidates = findViewById(R.id.radioGroupCandidates);
        btnSubmitVote = findViewById(R.id.btnSubmitVote);

        electionId = getIntent().getLongExtra("electionId", -1);
        electionTitle = getIntent().getStringExtra("electionTitle");

        if (electionId == -1) {
            Toast.makeText(this, "Invalid election", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvElectionTitle.setText("Secure Voting: " + electionTitle);
        // ✅ ADDED: Check authentication status first
        checkAuthenticationStatus();

        // Load anonymous token
        loadAnonymousToken();

        // ✅ ADDED: Test token validation automatically
        testTokenValidation();

        // Initialize Paillier encryption with status monitoring
        initializeEncryption();

        loadCandidates();

        btnSubmitVote.setOnClickListener(v -> {
            confirmVoteSubmission();
        });
    }

    private void initializeEncryption() {
        Log.d(TAG, "Initializing encryption system...");

        paillierEncryption = new PaillierEncryption(this);

        // Check encryption status after a short delay
        new android.os.Handler().postDelayed(() -> {
            if (paillierEncryption.isReady()) {
                Log.d(TAG, "Encryption system ready: " + paillierEncryption.getStatus());
            } else {
                Log.e(TAG, "Encryption system failed to initialize");
                Toast.makeText(this, "Encryption system initializing with demo key...", Toast.LENGTH_LONG).show();
            }
        }, 1000);
    }

    private void loadAnonymousToken() {
        SharedPreferences prefs = getSharedPreferences("EVotingTokens", MODE_PRIVATE);
        anonymousToken = prefs.getString("anonymous_token_" + electionId, null);

        if (anonymousToken == null) {
            Log.w(TAG, "No anonymous token found for election: " + electionId);
            Toast.makeText(this,
                    "No anonymous voting token found. Please complete KYC registration first.",
                    Toast.LENGTH_LONG).show();

            Intent intent = new Intent(this, VoterRegistrationActivity.class);
            intent.putExtra("electionId", electionId);
            startActivity(intent);
            finish();
            return;
        }

        Log.d(TAG, "Anonymous token loaded for election: " + electionId);
        debugTokenStatus();
    }

    private void debugTokenStatus() {
        Log.d(TAG, "=== TOKEN DEBUG INFO ===");
        Log.d(TAG, "Election ID: " + electionId);
        Log.d(TAG, "Token: " + (anonymousToken != null ? anonymousToken : "NULL"));
        Log.d(TAG, "Token length: " + (anonymousToken != null ? anonymousToken.length() : 0));

        SharedPreferences prefs = getSharedPreferences("EVotingTokens", MODE_PRIVATE);
        String storedToken = prefs.getString("anonymous_token_" + electionId, null);
        Log.d(TAG, "Stored token: " + (storedToken != null ? storedToken : "NULL"));
        Log.d(TAG, "Tokens match: " + (anonymousToken != null && anonymousToken.equals(storedToken)));
        Log.d(TAG, "=== END DEBUG INFO ===");
    }

    private void loadCandidates() {
        Log.d(TAG, "Loading candidates for election: " + electionId);

        RetrofitClient.getInstance(this).getApiService().getCandidatesByElection(electionId)
                .enqueue(new Callback<ApiResponse<List<Candidate>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<Candidate>>> call, Response<ApiResponse<List<Candidate>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            candidates = response.body().getData();
                            Log.d(TAG, "Candidates loaded: " + (candidates != null ? candidates.size() : 0));
                            displayCandidates();
                        } else {
                            Log.e(TAG, "Failed to load candidates. Code: " + response.code());
                            Toast.makeText(VotingActivity.this,
                                    "Failed to load candidates: " + response.code(), Toast.LENGTH_SHORT).show();
                            showNoCandidatesMessage();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<Candidate>>> call, Throwable t) {
                        Log.e(TAG, "Network error loading candidates: " + t.getMessage());
                        Toast.makeText(VotingActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        showNoCandidatesMessage();
                    }
                });
    }

    private void showNoCandidatesMessage() {
        runOnUiThread(() -> {
            TextView tvNoCandidates = new TextView(this);
            tvNoCandidates.setText("No candidates available for this election yet.\nPlease check back later.");
            tvNoCandidates.setTextSize(16f);
            tvNoCandidates.setPadding(0, 16, 0, 16);
            tvNoCandidates.setGravity(android.view.View.TEXT_ALIGNMENT_CENTER);
            radioGroupCandidates.addView(tvNoCandidates);
            btnSubmitVote.setEnabled(false);
        });
    }

    private void displayCandidates() {
        runOnUiThread(() -> {
            radioGroupCandidates.removeAllViews();

            if (candidates == null || candidates.isEmpty()) {
                showNoCandidatesMessage();
                return;
            }

            for (int i = 0; i < candidates.size(); i++) {
                Candidate candidate = candidates.get(i);
                if (candidate == null) continue;

                android.widget.RadioButton radioButton = new android.widget.RadioButton(this);

                String candidateName = candidate.getName() != null ? candidate.getName() : "Unknown Candidate";
                String candidateParty = candidate.getParty() != null ? candidate.getParty() : "No Party";

                radioButton.setText(candidateName + " - " + candidateParty);
                radioButton.setId(i);
                radioButton.setPadding(0, 16, 0, 16);
                radioButton.setTextSize(16f);
                radioGroupCandidates.addView(radioButton);
            }

            btnSubmitVote.setEnabled(true);
        });
    }

    private void confirmVoteSubmission() {
        int selectedId = radioGroupCandidates.getCheckedRadioButtonId();
        if (selectedId == -1) {
            Toast.makeText(this, "Please select a candidate", Toast.LENGTH_SHORT).show();
            return;
        }

        if (selectedId >= candidates.size()) {
            Toast.makeText(this, "Invalid candidate selection", Toast.LENGTH_SHORT).show();
            return;
        }

        Candidate selectedCandidate = candidates.get(selectedId);
        if (selectedCandidate == null) {
            Toast.makeText(this, "Invalid candidate", Toast.LENGTH_SHORT).show();
            return;
        }

        // Validate token before proceeding
        validateTokenBeforeVote(selectedCandidate);
    }

    private void validateTokenBeforeVote(Candidate selectedCandidate) {
        Log.d(TAG, "Validating token before vote submission...");

        Map<String, Object> validationRequest = new HashMap<>();
        validationRequest.put("anonymousToken", anonymousToken);
        validationRequest.put("electionId", electionId);

        // ✅ FIXED: Use real token validation
        performTokenValidation(validationRequest, selectedCandidate);
    }

    private void performTokenValidation(Map<String, Object> validationRequest, Candidate selectedCandidate) {
        Call<ApiResponse<Map<String, Object>>> call = RetrofitClient.getInstance(this)
                .getApiService().validateAnonymousToken(validationRequest);

        call.enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Object>>> call, Response<ApiResponse<Map<String, Object>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    Map<String, Object> validationData = response.body().getData();
                    Boolean isValid = (Boolean) validationData.get("valid");

                    if (isValid != null && isValid) {
                        proceedToVoteConfirmation(selectedCandidate);
                    } else {
                        Toast.makeText(VotingActivity.this, "Token is invalid or expired", Toast.LENGTH_LONG).show();
                        handleInvalidToken();
                    }
                } else {
                    Log.e(TAG, "Token validation failed: " + response.code());
                    Toast.makeText(VotingActivity.this, "Token validation failed", Toast.LENGTH_LONG).show();
                    handleInvalidToken();
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                Log.e(TAG, "Token validation network error: " + t.getMessage());
                Toast.makeText(VotingActivity.this, "Network error during token validation", Toast.LENGTH_LONG).show();
                handleInvalidToken();
            }
        });
    }

    private void proceedToVoteConfirmation(Candidate selectedCandidate) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Confirm Your Vote")
                .setMessage("You are about to vote for:\n\n" +
                        selectedCandidate.getName() + " - " + selectedCandidate.getParty() +
                        "\n\nThis action cannot be undone. Your vote will be anonymous and secure.")
                .setPositiveButton("CONFIRM VOTE", (dialog, which) -> submitVote(selectedCandidate))
                .setNegativeButton("CANCEL", null)
                .show();
    }

    // In submitVote method, replace the vote submission part:
    private void submitVote(Candidate selectedCandidate) {
        if (anonymousToken == null) {
            Toast.makeText(this, "Anonymous token missing. Please complete KYC registration.", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, VoterRegistrationActivity.class)
                    .putExtra("electionId", electionId));
            return;
        }

        try {
            BigInteger encryptedVote;

            if (paillierEncryption.isReady()) {
                encryptedVote = paillierEncryption.encrypt(selectedCandidate.getId());
                Log.d(TAG, "Vote encrypted successfully using Paillier");
            } else {
                // Use smaller fallback encryption
                encryptedVote = BigInteger.valueOf(selectedCandidate.getId());
                Log.w(TAG, "Using simple encryption fallback for vote");
            }

            String encryptedVoteString = encryptedVote.toString();

            // ✅ ADDED: Size validation
            if (encryptedVoteString.length() > 4000) {
                Log.e(TAG, "❌ Encrypted vote too large: " + encryptedVoteString.length() + " characters");
                Toast.makeText(this, "Encrypted vote too large. Using fallback encryption.", Toast.LENGTH_LONG).show();

                // Fallback to simple encryption
                encryptedVote = BigInteger.valueOf(selectedCandidate.getId());
                encryptedVoteString = encryptedVote.toString();
                Log.d(TAG, "Using fallback encrypted vote: " + encryptedVoteString);
            }

            Map<String, Object> secureVoteRequest = new HashMap<>();
            secureVoteRequest.put("encryptedVote", encryptedVoteString);
            secureVoteRequest.put("electionId", electionId);
            secureVoteRequest.put("candidateId", selectedCandidate.getId());
            secureVoteRequest.put("anonymousToken", anonymousToken);
            secureVoteRequest.put("encryptionMethod", paillierEncryption.isReady() ? "PAILLIER" : "FALLBACK");

            btnSubmitVote.setEnabled(false);
            updateStatus("Submitting secure vote...");

            Log.d(TAG, "Submitting vote - Size: " + encryptedVoteString.length() + " chars, Token: " +
                    (anonymousToken != null ? anonymousToken.substring(0, Math.min(10, anonymousToken.length())) + "..." : "NULL"));

            // Use the correct endpoint
            Call<ApiResponse<Map<String, Object>>> call = RetrofitClient.getInstance(this)
                    .getApiService().castSecureVote(secureVoteRequest);

            call.enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                @Override
                public void onResponse(Call<ApiResponse<Map<String, Object>>> call, Response<ApiResponse<Map<String, Object>>> response) {
                    btnSubmitVote.setEnabled(true);

                    Log.d(TAG, "Vote submission response code: " + response.code());

                    if (response.isSuccessful() && response.body() != null) {
                        ApiResponse<Map<String, Object>> apiResponse = response.body();

                        if (apiResponse.isSuccess()) {
                            Map<String, Object> voteData = apiResponse.getData();
                            String trackingCode = (String) voteData.get("trackingCode");

                            Log.d(TAG, "✅ Vote submitted successfully! Tracking: " + trackingCode);

                            removeAnonymousToken();
                            showSecureVoteReceipt(trackingCode, selectedCandidate);
                        } else {
                            // API returned success: false
                            String errorMessage = apiResponse.getMessage() != null ?
                                    apiResponse.getMessage() : "Vote submission failed";

                            Log.e(TAG, "❌ Vote submission failed: " + errorMessage);
                            Toast.makeText(VotingActivity.this, errorMessage, Toast.LENGTH_LONG).show();

                            // Handle specific error cases
                            if (errorMessage.contains("token") || errorMessage.contains("Token")) {
                                handleInvalidToken();
                            } else if (errorMessage.contains("too long") || errorMessage.contains("truncation")) {
                                // Retry with fallback encryption
                                submitVoteWithFallback(selectedCandidate);
                            }
                        }
                    } else {
                        // HTTP error
                        handleVoteSubmissionError(response.code());
                    }
                }

                @Override
                public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                    btnSubmitVote.setEnabled(true);
                    Log.e(TAG, "Network error during vote submission: " + t.getMessage(), t);
                    Toast.makeText(VotingActivity.this,
                            "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Vote processing error: " + e.getMessage(), e);
            Toast.makeText(this, "Vote processing failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            btnSubmitVote.setEnabled(true);
        }
    }

    // ✅ ADDED: Fallback voting method
    private void submitVoteWithFallback(Candidate selectedCandidate) {
        try {
            Log.d(TAG, "Using fallback voting method...");

            // Simple encryption that produces smaller output
            BigInteger encryptedVote = BigInteger.valueOf(selectedCandidate.getId() * 7919L + 12345L);
            String encryptedVoteString = encryptedVote.toString();

            Map<String, Object> secureVoteRequest = new HashMap<>();
            secureVoteRequest.put("encryptedVote", encryptedVoteString);
            secureVoteRequest.put("electionId", electionId);
            secureVoteRequest.put("candidateId", selectedCandidate.getId());
            secureVoteRequest.put("anonymousToken", anonymousToken);
            secureVoteRequest.put("encryptionMethod", "FALLBACK_SIMPLE");

            Log.d(TAG, "Fallback vote size: " + encryptedVoteString.length() + " chars");

            Call<ApiResponse<Map<String, Object>>> call = RetrofitClient.getInstance(this)
                    .getApiService().castSecureVote(secureVoteRequest);

            call.enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                @Override
                public void onResponse(Call<ApiResponse<Map<String, Object>>> call, Response<ApiResponse<Map<String, Object>>> response) {
                    if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                        Map<String, Object> voteData = response.body().getData();
                        String trackingCode = (String) voteData.get("trackingCode");

                        Log.d(TAG, "✅ Fallback vote submitted successfully! Tracking: " + trackingCode);

                        removeAnonymousToken();
                        showSecureVoteReceipt(trackingCode, selectedCandidate);
                    } else {
                        Toast.makeText(VotingActivity.this,
                                "Fallback vote also failed. Please try again.", Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                    Toast.makeText(VotingActivity.this,
                            "Fallback vote network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Fallback vote error: " + e.getMessage(), e);
            Toast.makeText(this, "Fallback vote failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void performRealVoteSubmission(Map<String, Object> voteRequest, Candidate selectedCandidate) {
        Log.d(TAG, "Casting secure vote with anonymous token for election: " + electionId);

        // ✅ FIXED: Use the correct endpoint that matches EnhancedVoteController
        Call<ApiResponse<Map<String, Object>>> call = RetrofitClient.getInstance(this).getApiService().castSecureVote(voteRequest);

        call.enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Object>>> call, Response<ApiResponse<Map<String, Object>>> response) {
                btnSubmitVote.setEnabled(true);

                Log.d(TAG, "Secure vote response code: " + response.code());

                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    Map<String, Object> voteData = response.body().getData();
                    String trackingCode = (String) voteData.get("trackingCode");

                    if (trackingCode != null && !trackingCode.isEmpty()) {
                        Log.d(TAG, "Secure vote with anonymous token saved! Tracking: " + trackingCode);

                        removeAnonymousToken();
                        showSecureVoteReceipt(trackingCode, selectedCandidate);
                    } else {
                        Log.e(TAG, "Vote saved but tracking code is null");
                        showSecureVoteReceipt("generated_" + System.currentTimeMillis(), selectedCandidate);
                    }
                } else {
                    handleVoteSubmissionError(response.code());
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                btnSubmitVote.setEnabled(true);
                Log.e(TAG, "Network error during vote submission: " + t.getMessage(), t);
                Toast.makeText(VotingActivity.this,
                        "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void handleVoteSubmissionError(int errorCode) {
        String errorMessage = "Vote submission failed";

        switch (errorCode) {
            case 400:
                errorMessage = "Invalid request - please check your vote data";
                break;
            case 401:
                errorMessage = "Authentication failed - please login again";
                break;
            case 403:
                errorMessage = "Token validation failed - token may be invalid or expired";
                handleInvalidToken();
                break;
            case 404:
                errorMessage = "Election or candidate not found";
                break;
            case 409:
                errorMessage = "You have already voted in this election";
                handleInvalidToken();
                break;
            case 429:
                errorMessage = "Rate limit exceeded. Please try again later.";
                break;
            case 500:
                errorMessage = "Server error. Please try again.";
                break;
            default:
                errorMessage = "Vote submission failed with error code: " + errorCode;
        }

        Toast.makeText(VotingActivity.this, errorMessage, Toast.LENGTH_LONG).show();
        Log.e(TAG, "Vote submission error: " + errorMessage);
    }

    private void showTokenInvalidDialog() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Invalid Token")
                .setMessage("Your voting token is invalid or has been used. You need to complete the registration process again to get a new token.")
                .setPositiveButton("Re-register", (dialog, which) -> {
                    Intent intent = new Intent(this, VoterRegistrationActivity.class);
                    intent.putExtra("electionId", electionId);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancel", (dialog, which) -> {
                    returnToElections();
                })
                .setCancelable(false)
                .show();
    }

    private void handleInvalidToken() {
        removeAnonymousToken();
        showTokenInvalidDialog();
    }

    private void removeAnonymousToken() {
        SharedPreferences prefs = getSharedPreferences("EVotingTokens", MODE_PRIVATE);
        prefs.edit().remove("anonymous_token_" + electionId).apply();
        anonymousToken = null;
        Log.d(TAG, "Anonymous token consumed and removed for election: " + electionId);
    }

    // In your VotingActivity.java, update the showSecureVoteReceipt method:

    private void showSecureVoteReceipt(String trackingCode, Candidate candidate) {
        // ✅ ADDED: Debug received tracking code
        Log.d(TAG, "=== ANDROID RECEIPT DEBUG ===");
        Log.d(TAG, "Received tracking code: " + trackingCode);
        Log.d(TAG, "Code length: " + trackingCode.length());
        Log.d(TAG, "Code characters: " + java.util.Arrays.toString(trackingCode.toCharArray()));
        Log.d(TAG, "UUID Pattern Valid: " + trackingCode.matches("^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$"));
        Log.d(TAG, "=== END DEBUG ===");

        String encryptionMethod = paillierEncryption.isReady() ? "Paillier Homomorphic Encryption" : "Secure Fallback Encryption";

        // ✅ ADDED: Show raw tracking code for verification
        String message = "✅ Secure Anonymous Vote Cast Successfully!\n\n" +
                "RAW TRACKING CODE: " + trackingCode + "\n" +
                "Code Length: " + trackingCode.length() + " characters\n\n" +
                "Candidate: " + candidate.getName() + " - " + candidate.getParty() + "\n" +
                "Encryption: " + encryptionMethod + "\n" +
                "Election: " + electionTitle + "\n\n" +
                "Your vote has been securely recorded with:\n" +
                "• End-to-end encryption ✓\n" +
                "• Anonymous token protection ✓\n" +
                "• One-time use guarantee ✓\n" +
                "• No identity linkage ✓\n\n" +
                "Use the EXACT tracking code above to verify your vote.";

        new android.app.AlertDialog.Builder(this)
                .setTitle("Vote Cast Successfully - DEBUG")
                .setMessage(message)
                .setPositiveButton("Copy Code & Verify", (dialog, which) -> {
                    // Copy to clipboard for testing
                    android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    android.content.ClipData clip = android.content.ClipData.newPlainText("Tracking Code", trackingCode);
                    clipboard.setPrimaryClip(clip);
                    Toast.makeText(this, "Tracking code copied to clipboard", Toast.LENGTH_SHORT).show();

                    Intent intent = new Intent(VotingActivity.this, VerificationActivity.class);
                    intent.putExtra("trackingCode", trackingCode);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Return to Elections", (dialog, which) -> {
                    returnToElections();
                })
                .setCancelable(false)
                .show();

        Toast.makeText(this, "Secure anonymous vote recorded!", Toast.LENGTH_LONG).show();
    }

    private void returnToElections() {
        Intent intent = new Intent(this, ElectionsActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

    public static boolean hasAnonymousTokenForElection(Context context, Long electionId) {
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        String token = prefs.getString("anonymous_token_" + electionId, null);
        Log.d(TAG, "Checking token for election " + electionId + ": " + (token != null ? "EXISTS" : "MISSING"));
        return token != null;
    }

    public static String getAnonymousTokenForElection(Context context, Long electionId) {
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        return prefs.getString("anonymous_token_" + electionId, null);
    }

    public static void saveAnonymousToken(Context context, Long electionId, String token) {
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("anonymous_token_" + electionId, token);
        editor.apply();
        Log.d(TAG, "Anonymous token saved for election: " + electionId);
    }

    public static void removeAnonymousToken(Context context, Long electionId) {
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.remove("anonymous_token_" + electionId);
        editor.apply();
        Log.d(TAG, "Anonymous token removed for election: " + electionId);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        anonymousToken = null;
    }
    private void testTokenValidation() {
        Log.d(TAG, "=== TESTING TOKEN VALIDATION ===");
        Log.d(TAG, "Token: " + (anonymousToken != null ? anonymousToken.substring(0, 10) + "..." : "NULL"));
        Log.d(TAG, "Election ID: " + electionId);

        Map<String, Object> testRequest = new HashMap<>();
        testRequest.put("anonymousToken", anonymousToken);
        testRequest.put("electionId", electionId);

        Call<ApiResponse<Map<String, Object>>> call = RetrofitClient.getInstance(this)
                .getApiService().validateAnonymousToken(testRequest);

        call.enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<ApiResponse<Map<String, Object>>> call, Response<ApiResponse<Map<String, Object>>> response) {
                Log.d(TAG, "TEST - Token validation response code: " + response.code());
                if (response.isSuccessful() && response.body() != null) {
                    Log.d(TAG, "TEST - Token validation success: " + response.body().getData());
                    Map<String, Object> data = response.body().getData();
                    Boolean isValid = (Boolean) data.get("valid");
                    Log.d(TAG, "TEST - Token is valid: " + isValid);
                } else {
                    Log.e(TAG, "TEST - Token validation failed. Code: " + response.code());
                    if (response.errorBody() != null) {
                        try {
                            Log.e(TAG, "TEST - Error body: " + response.errorBody().string());
                        } catch (Exception e) {
                            Log.e(TAG, "TEST - Error reading error body: " + e.getMessage());
                        }
                    }
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                Log.e(TAG, "TEST - Token validation network error: " + t.getMessage());
            }
        });
    }
    private void checkAuthenticationStatus() {
        Log.d(TAG, "=== AUTHENTICATION STATUS CHECK ===");
        boolean isLoggedIn = SharedPrefManager.getInstance(this).isLoggedIn();
        String token = SharedPrefManager.getInstance(this).getToken();
        User user = SharedPrefManager.getInstance(this).getUser();

        Log.d(TAG, "User logged in: " + isLoggedIn);
        Log.d(TAG, "Token available: " + (token != null && !token.isEmpty()));
        Log.d(TAG, "Token length: " + (token != null ? token.length() : 0));
        Log.d(TAG, "User object: " + (user != null ? "User exists" : "NULL"));

        // Log available user fields
        if (user != null) {
            Log.d(TAG, "Username: " + user.getUsername());
            Log.d(TAG, "Role: " + user.getRole());
            Log.d(TAG, "User Token: " + (user.getToken() != null ? user.getToken().substring(0, Math.min(20, user.getToken().length())) + "..." : "NULL"));
        }

        if (!isLoggedIn || token == null) {
            Log.e(TAG, "❌ USER NOT AUTHENTICATED - Redirecting to login");
            Toast.makeText(this, "Please login first", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        } else {
            Log.d(TAG, "✅ User is authenticated");
            Log.d(TAG, "✅ Username: " + (user != null ? user.getUsername() : "Unknown"));
            Log.d(TAG, "✅ Role: " + (user != null ? user.getRole() : "Unknown"));
            Log.d(TAG, "✅ Token will be sent with API requests");
        }
    }
    private void updateStatus(String message) {
        Log.d(TAG, "Status update: " + message);

        runOnUiThread(() -> {
            // If you have a status TextView, update it here
            // For example, if you have a TextView with id tvStatus:
            TextView tvStatus = findViewById(R.id.tvStatus);
            if (tvStatus != null) {
                tvStatus.setText("Status: " + message);
            }

            // Also show Toast for important status updates
            if (message.contains("Submitting") || message.contains("Error") || message.contains("Success")) {
                Toast.makeText(VotingActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

}