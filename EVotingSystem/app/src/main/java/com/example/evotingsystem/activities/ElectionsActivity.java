package com.example.evotingsystem.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.Election;
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.utils.SharedPrefManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ElectionsActivity extends BaseActivity  {

    private LinearLayout layoutElections;
    private User currentUser;
    private boolean showResultsOnly = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_elections);

        layoutElections = findViewById(R.id.layoutElections);
        TextView tvWelcome = findViewById(R.id.tvWelcome);
        Button btnLogout = findViewById(R.id.btnLogout);
        Button btnVerifyVote = findViewById(R.id.btnVerifyVote);
        Button btnCreateElection = findViewById(R.id.btnCreateElection);

        // Check if we should show only elections with results
        showResultsOnly = getIntent().getBooleanExtra("showResultsOnly", false);

        currentUser = SharedPrefManager.getInstance(this).getUser();
        if (currentUser != null) {
            String role = currentUser.getRole();
            String welcomeText = "Welcome, " + currentUser.getUsername() + "!\nRole: " + role;

            if (showResultsOnly) {
                welcomeText += "\n📊 Election Results";
            }

            tvWelcome.setText(welcomeText);

            // Show create election button only for officers and admins, and only when not in results-only mode
            if ((isAdmin() || isElectionOfficer()) && !showResultsOnly) {
                btnCreateElection.setVisibility(View.VISIBLE);
                btnCreateElection.setOnClickListener(v -> showCreateElectionDialog());
            } else {
                btnCreateElection.setVisibility(View.GONE);
            }

            Log.d("ELECTION_DEBUG", "User role: " + role);
            if (showResultsOnly) {
                Log.d("ELECTION_DEBUG", "Showing results only mode");
            }
        }

        loadElections();

        btnVerifyVote.setOnClickListener(v -> {
            startActivity(new Intent(this, VerificationActivity.class));
        });

        btnLogout.setOnClickListener(v -> {
            SharedPrefManager.getInstance(this).logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();
        });
    }

    private boolean isAdmin() {
        return currentUser != null &&
                (currentUser.getRole().equals("ADMIN") ||
                        currentUser.getRole().equals("ROLE_ADMIN"));
    }

    private boolean isElectionOfficer() {
        return currentUser != null &&
                (currentUser.getRole().equals("ELECTION_OFFICER") ||
                        currentUser.getRole().equals("ROLE_ELECTION_OFFICER"));
    }

    private boolean isVoter() {
        return currentUser != null &&
                (currentUser.getRole().equals("VOTER") ||
                        currentUser.getRole().equals("ROLE_VOTER"));
    }

    // ✅ UPDATED: Enhanced election creation dialog with threshold options
    private void showCreateElectionDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Create New Election");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_create_election_with_threshold, null);
        builder.setView(dialogView);

        android.widget.EditText etTitle = dialogView.findViewById(R.id.etElectionTitle);
        android.widget.EditText etDescription = dialogView.findViewById(R.id.etElectionDescription);

        // ✅ REMOVED: CheckBox cbGenerateKeys = dialogView.findViewById(R.id.cbGenerateKeys);

        // ✅ Setup trustees spinner (3, 5, 7 trustees)
        Spinner spTrustees = dialogView.findViewById(R.id.spTrustees);
        Spinner spThreshold = dialogView.findViewById(R.id.spThreshold);

        // Setup trustees spinner (3, 5, 7 trustees)
        List<String> trusteesOptions = new ArrayList<>();
        trusteesOptions.add("3 trustees");
        trusteesOptions.add("5 trustees");
        trusteesOptions.add("7 trustees");

        ArrayAdapter<String> trusteesAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, trusteesOptions);
        trusteesAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spTrustees.setAdapter(trusteesAdapter);
        spTrustees.setSelection(1); // Default to 5 trustees

        // Setup threshold spinner (2, 3, 4 threshold)
        List<String> thresholdOptions = new ArrayList<>();
        thresholdOptions.add("2 shares required");
        thresholdOptions.add("3 shares required");
        thresholdOptions.add("4 shares required");

        ArrayAdapter<String> thresholdAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, thresholdOptions);
        thresholdAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spThreshold.setAdapter(thresholdAdapter);
        spThreshold.setSelection(1); // Default to 3 threshold

        builder.setPositiveButton("Create", (dialog, which) -> {
            String title = etTitle.getText().toString().trim();
            String description = etDescription.getText().toString().trim();

            if (title.isEmpty()) {
                Toast.makeText(this, "Please enter election title", Toast.LENGTH_SHORT).show();
                return;
            }

            // Get threshold settings from spinners
            String trusteesStr = spTrustees.getSelectedItem().toString();
            String thresholdStr = spThreshold.getSelectedItem().toString();

            int trustees = Integer.parseInt(trusteesStr.split(" ")[0]);
            int threshold = Integer.parseInt(thresholdStr.split(" ")[0]);

            // ✅ REMOVED: boolean generateKeys = cbGenerateKeys.isChecked();

            // Validate threshold <= trustees
            if (threshold > trustees) {
                Toast.makeText(this,
                        "Threshold cannot be greater than total trustees",
                        Toast.LENGTH_LONG).show();
                return;
            }

            // ✅ UPDATED: Remove generateKeys parameter
            createNewElectionWithThreshold(title, description, trustees, threshold);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void createNewElectionWithThreshold(String title, String description,
                                                int trustees, int threshold) {
        Election election = new Election();
        election.setTitle(title);
        election.setDescription(description);

        RetrofitClient.getInstance(this).getApiService().createElection(election)
                .enqueue(new Callback<ApiResponse<Election>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Election>> call,
                                           Response<ApiResponse<Election>> response) {
                        if (response.isSuccessful() && response.body() != null
                                && response.body().isSuccess()) {

                            Election createdElection = response.body().getData();
                            Toast.makeText(ElectionsActivity.this,
                                    "Election created successfully!", Toast.LENGTH_SHORT).show();

                            // ✅ CHANGED: Do NOT auto-generate threshold keys
                            // Instead, redirect to manage trustees
                            showElectionCreatedDialog(createdElection.getId(),
                                    createdElection.getTitle(), trustees, threshold);

                            loadElections(); // Refresh list

                        } else {
                            String errorMsg = "Failed to create election";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Election>> call, Throwable t) {
                        Toast.makeText(ElectionsActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // ✅ NEW: Show dialog after election creation
    private void showElectionCreatedDialog(Long electionId, String electionTitle,
                                           int trustees, int threshold) {
        String message = "✅ Election Created Successfully!\n\n" +
                "Election: " + electionTitle + "\n" +
                "ID: " + electionId + "\n\n" +
                "Next Steps:\n" +
                "1. Add Trustees manually\n" +
                "2. Setup Threshold Cryptography\n" +
                "3. Add Candidates\n" +
                "4. Open Election\n\n" +
                "Recommended: " + threshold + " out of " + trustees + " threshold";

        new android.app.AlertDialog.Builder(this)
                .setTitle("🎉 Election Created")
                .setMessage(message)
                .setPositiveButton("Manage Trustees", (dialog, which) -> {
                    // Go to trustee management
                    Intent intent = new Intent(ElectionsActivity.this,
                            ManageTrusteesActivity.class);
                    intent.putExtra("electionId", electionId);
                    intent.putExtra("electionTitle", electionTitle);
                    startActivity(intent);
                })
                .setNegativeButton("Add Candidates", (dialog, which) -> {
                    // Go to candidate management
                    Election election = new Election();
                    election.setId(electionId);
                    election.setTitle(electionTitle);
                    openManageCandidates(election);
                })
                .setNeutralButton("Close", null)
                .show();
    }

    // ✅ NEW: Generate threshold keys for election
    private void generateThresholdKeysForElection(Long electionId, int trustees, int threshold) {
        Toast.makeText(this,
                "🔐 Generating threshold keys...\n" + trustees + " trustees, " + threshold + " shares required",
                Toast.LENGTH_LONG).show();

        RetrofitClient.getInstance(this).getApiService()
                .generateThresholdKeys(trustees, threshold, electionId)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            Map<String, Object> result = response.body();
                            boolean success = result.get("success") != null &&
                                    Boolean.parseBoolean(String.valueOf(result.get("success")));

                            if (success) {
                                // Show success message with trustee credentials
                                showThresholdKeysSuccessDialog(electionId, result, trustees, threshold);
                            } else {
                                String errorMsg = "Failed to generate threshold keys";
                                if (result.get("error") != null) {
                                    errorMsg += ": " + result.get("error");
                                }
                                Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                            }
                        } else {
                            Toast.makeText(ElectionsActivity.this,
                                    "Failed to generate threshold keys (HTTP " + response.code() + ")",
                                    Toast.LENGTH_SHORT).show();
                        }
                        loadElections(); // Refresh election list
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        Toast.makeText(ElectionsActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        loadElections();
                    }
                });
    }

    // ✅ NEW: Show success dialog with trustee credentials
    private void showThresholdKeysSuccessDialog(Long electionId, Map<String, Object> result,
                                                int trustees, int threshold) {
        StringBuilder message = new StringBuilder();
        message.append("✅ Threshold Keys Generated Successfully!\n\n");
        message.append("Election ID: ").append(electionId).append("\n");
        message.append("Total Trustees: ").append(trustees).append("\n");
        message.append("Required Threshold: ").append(threshold).append("\n\n");

        message.append("🔑 Trustee Accounts Created:\n");

        // Extract trustee account information if available
        if (result.containsKey("trusteeAccounts")) {
            try {
                List<Map<String, String>> trusteeAccounts =
                        (List<Map<String, String>>) result.get("trusteeAccounts");

                for (int i = 0; i < trusteeAccounts.size(); i++) {
                    Map<String, String> account = trusteeAccounts.get(i);
                    message.append("\nTrustee ").append(i + 1).append(":\n");
                    message.append("  Username: ").append(account.get("username")).append("\n");
                    message.append("  Password: trustee123\n");
                }
            } catch (Exception e) {
                message.append("Trustee accounts created. Use default passwords.\n");
            }
        } else {
            message.append("Trustee accounts created with default credentials.\n");
            message.append("Username format: trustee_{number}_{electionId}\n");
            message.append("Default password: trustee123\n");
        }

        message.append("\n📋 Instructions:\n");
        message.append("1. Trustees login with credentials above\n");
        message.append("2. After election closes, trustees provide shares\n");
        message.append("3. Results need ").append(threshold).append("/").append(trustees).append(" shares\n");

        new android.app.AlertDialog.Builder(this)
                .setTitle("🎉 Threshold Setup Complete")
                .setMessage(message.toString())
                .setPositiveButton("Close", null)
                .setNeutralButton("Copy Instructions", (dialog, which) -> {
                    // Copy to clipboard
                    android.content.ClipboardManager clipboard =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    android.content.ClipData clip =
                            android.content.ClipData.newPlainText("Trustee Credentials", message.toString());
                    clipboard.setPrimaryClip(clip);
                    Toast.makeText(this, "Instructions copied to clipboard", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void loadElections() {
        Log.d("ELECTION_DEBUG", "Loading elections...");

        RetrofitClient.getInstance(this).getApiService().getElections()
                .enqueue(new Callback<ApiResponse<List<Election>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<Election>>> call, Response<ApiResponse<List<Election>>> response) {
                        Log.d("ELECTION_DEBUG", "Elections response code: " + response.code());

                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            List<Election> elections = response.body().getData();
                            Log.d("ELECTION_DEBUG", "Loaded " + elections.size() + " elections");

                            // Filter elections if we're in results-only mode
                            if (showResultsOnly) {
                                elections = filterElectionsForResults(elections);
                                Log.d("ELECTION_DEBUG", "After filtering: " + elections.size() + " elections for results");
                            }

                            displayElections(elections);
                        } else {
                            String errorMsg = "Failed to load elections - HTTP " + response.code();
                            if (response.errorBody() != null) {
                                try {
                                    errorMsg += ": " + response.errorBody().string();
                                } catch (IOException e) {
                                    errorMsg += " (Error reading response)";
                                }
                            }
                            Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                            Log.e("ELECTION_DEBUG", errorMsg);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<Election>>> call, Throwable t) {
                        String errorMsg = "Network error loading elections: " + t.getMessage();
                        Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                        Log.e("ELECTION_DEBUG", errorMsg, t);
                    }
                });
    }

    private List<Election> filterElectionsForResults(List<Election> elections) {
        List<Election> filteredElections = new ArrayList<>();
        for (Election election : elections) {
            // Show only published results in results mode
            if ("RESULTS_PUBLISHED".equals(election.getState())) {
                filteredElections.add(election);
            }
        }
        return filteredElections;
    }

    private void displayElections(List<Election> elections) {
        layoutElections.removeAllViews();

        if (elections == null || elections.isEmpty()) {
            TextView tvNoElections = new TextView(this);
            if (showResultsOnly) {
                tvNoElections.setText("No election results available yet.\nElections need to complete threshold decryption to view results.");
            } else {
                tvNoElections.setText("No elections available");
            }
            tvNoElections.setTextSize(16f);
            tvNoElections.setPadding(0, 16, 0, 16);
            layoutElections.addView(tvNoElections);
            return;
        }

        for (Election election : elections) {
            View electionView = getLayoutInflater().inflate(R.layout.item_election, layoutElections, false);

            TextView tvTitle = electionView.findViewById(R.id.tvElectionTitle);
            TextView tvState = electionView.findViewById(R.id.tvElectionState);
            Button btnAction = electionView.findViewById(R.id.btnElectionAction);

            tvTitle.setText(election.getTitle());

            // Enhanced state display
            String state = election.getState();
            if ("AWAITING_THRESHOLD".equals(state)) {
                tvState.setText("⏳ Awaiting Threshold Decryption");
                tvState.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
            } else if ("RESULTS_PUBLISHED".equals(state)) {
                tvState.setText("✅ Results Published");
                tvState.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            } else if ("CLOSED".equals(state)) {
                tvState.setText("📊 Closed - Results Processing");
                tvState.setTextColor(getResources().getColor(android.R.color.holo_blue_dark));
            } else {
                tvState.setText("Status: " + state);
            }

            Log.d("ELECTION_DEBUG", "Displaying election: " + election.getTitle() + " | State: " + election.getState());

            // Set appropriate button actions based on role and mode
            if (isAdmin() || isElectionOfficer()) {
                setupElectionManagementButtons(election, btnAction, electionView);
            } else if (isVoter()) {
                setupVoterButtons(election, btnAction);
            } else {
                btnAction.setText("View Details");
                btnAction.setEnabled(false);
                btnAction.setBackgroundColor(getResources().getColor(android.R.color.darker_gray));
            }

            layoutElections.addView(electionView);
        }
    }

    private void setupElectionManagementButtons(Election election, Button btnAction, View electionView) {
        String state = election.getState();
        Log.d("ELECTION_DEBUG", "Setting up management buttons for: " + election.getTitle() + " | State: " + state);

        LinearLayout layoutThresholdBadge = electionView.findViewById(R.id.layoutThresholdBadge);
        TextView tvThresholdStatus = electionView.findViewById(R.id.tvThresholdStatus);

        if (layoutThresholdBadge != null && tvThresholdStatus != null) {
            if ("AWAITING_THRESHOLD".equals(state)) {
                layoutThresholdBadge.setVisibility(View.VISIBLE);
                tvThresholdStatus.setText("Threshold: 0/3 shares");
                fetchThresholdStatus(election, tvThresholdStatus);
            } else {
                layoutThresholdBadge.setVisibility(View.GONE);
            }
        }

        // Inside setupElectionManagementButtons method, add this code:
        if ((isAdmin() || isElectionOfficer()) && "AWAITING_THRESHOLD".equals(state)) {
            Button btnFixIssues = new Button(this);
            LinearLayout.LayoutParams fixParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            fixParams.setMargins(0, 8, 0, 0);
            btnFixIssues.setLayoutParams(fixParams);
            btnFixIssues.setText("⚡ Fix Share Issues");
            btnFixIssues.setOnClickListener(v -> {
                // Open DKG Cleanup/Fix activity
                Intent intent = new Intent(ElectionsActivity.this, DkgCleanupActivity.class);
                intent.putExtra("electionId", election.getId());
                intent.putExtra("electionTitle", election.getTitle());
                startActivity(intent);
            });
            btnFixIssues.setBackgroundColor(getResources().getColor(android.R.color.holo_orange_dark));
            btnFixIssues.setTextColor(getResources().getColor(android.R.color.white));

            // Add to the card layout
            if (btnAction.getParent() instanceof LinearLayout) {
                ((LinearLayout) btnAction.getParent()).addView(btnFixIssues);
            }
        }

        if ("CREATED".equals(state) && !showResultsOnly) {
            // Get the parent of the button
            ViewGroup buttonParent = (ViewGroup) btnAction.getParent();

            // Create a new horizontal layout
            LinearLayout buttonLayout = new LinearLayout(this);
            buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            layoutParams.setMargins(0, 16, 0, 0);
            buttonLayout.setLayoutParams(layoutParams);

            // Button 1: Manage Trustees
            Button btnManageTrustees = new Button(this);
            LinearLayout.LayoutParams params1 = new LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1  // Equal weight
            );
            params1.setMargins(0, 0, 4, 0);
            btnManageTrustees.setLayoutParams(params1);
            btnManageTrustees.setText("Manage Trustees");
            btnManageTrustees.setOnClickListener(v -> openManageTrustees(election));
            btnManageTrustees.setEnabled(true);
            btnManageTrustees.setBackgroundColor(getResources().getColor(android.R.color.holo_purple));
            btnManageTrustees.setTextColor(getResources().getColor(android.R.color.white));

            // Button 2: Manage Candidates
            Button btnManageCandidates = new Button(this);
            LinearLayout.LayoutParams params2 = new LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1  // Equal weight
            );
            params2.setMargins(0, 0, 4, 0);
            btnManageCandidates.setLayoutParams(params2);
            btnManageCandidates.setText("Manage Candidates");
            btnManageCandidates.setOnClickListener(v -> openManageCandidates(election));
            btnManageCandidates.setEnabled(true);
            btnManageCandidates.setBackgroundColor(getResources().getColor(android.R.color.holo_blue_dark)); // Fixed color
            btnManageCandidates.setTextColor(getResources().getColor(android.R.color.white));

            // Button 3: Open Election
            Button btnOpenElection = new Button(this);
            LinearLayout.LayoutParams params3 = new LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1  // Equal weight
            );
            btnOpenElection.setLayoutParams(params3);
            btnOpenElection.setText("Open Election");
            btnOpenElection.setOnClickListener(v -> openElection(election));
            btnOpenElection.setBackgroundColor(getResources().getColor(android.R.color.holo_green_dark));
            btnOpenElection.setTextColor(getResources().getColor(android.R.color.white));

            // Add ALL THREE buttons to the layout
            buttonLayout.addView(btnManageTrustees);
            buttonLayout.addView(btnManageCandidates);
            buttonLayout.addView(btnOpenElection);

            // Replace the old button with the new button layout
            int buttonIndex = buttonParent.indexOfChild(btnAction);
            buttonParent.removeView(btnAction);
            buttonParent.addView(buttonLayout, buttonIndex);

        } else if ("OPEN".equals(state) && !showResultsOnly) {
            btnAction.setText("Close Election");
            btnAction.setOnClickListener(v -> {
                Log.d("ELECTION_DEBUG", "Closing election: " + election.getId());
                closeElection(election);
            });
            btnAction.setEnabled(true);
            btnAction.setBackgroundColor(getResources().getColor(android.R.color.holo_orange_dark));
            btnAction.setTextColor(getResources().getColor(android.R.color.white));
        } else if ("CLOSED".equals(state) || "AWAITING_THRESHOLD".equals(state) || showResultsOnly) {
            checkElectionStatusForButton(election, btnAction);
        } else {
            btnAction.setText("Manage");
            btnAction.setEnabled(false);
            btnAction.setBackgroundColor(getResources().getColor(android.R.color.darker_gray));
        }
    }

    private void fetchThresholdStatus(Election election, TextView tvThresholdStatus) {
        RetrofitClient.getInstance(this).getApiService()
                .getThresholdStatus(election.getId())
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> status = response.body().getData();
                            Object availableSharesObj = status.get("availableShares");
                            Object requiredThresholdObj = status.get("requiredThreshold");

                            int availableShares = 0;
                            int requiredThreshold = 3; // Default

                            if (availableSharesObj instanceof Integer) {
                                availableShares = (Integer) availableSharesObj;
                            } else if (availableSharesObj instanceof Double) {
                                availableShares = ((Double) availableSharesObj).intValue();
                            }

                            if (requiredThresholdObj instanceof Integer) {
                                requiredThreshold = (Integer) requiredThresholdObj;
                            } else if (requiredThresholdObj instanceof Double) {
                                requiredThreshold = ((Double) requiredThresholdObj).intValue();
                            }

                            tvThresholdStatus.setText("Threshold: " + availableShares + "/" + requiredThreshold + " shares");
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        // Keep default text or show error
                        Log.e("ELECTION_DEBUG", "Failed to fetch threshold status: " + t.getMessage());
                    }
                });
    }

    private void checkElectionStatusForButton(Election election, Button btnAction) {
        // Check threshold status to determine button text and action
        RetrofitClient.getInstance(this).getApiService()
                .getThresholdStatus(election.getId())
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> status = response.body().getData();
                            String electionState = (String) status.get("state");

                            if ("RESULTS_PUBLISHED".equals(electionState)) {
                                btnAction.setText("📊 View Results");
                                btnAction.setOnClickListener(v -> openResultsActivity(election));
                                btnAction.setEnabled(true);
                                btnAction.setBackgroundColor(getResources().getColor(android.R.color.holo_purple));
                                btnAction.setTextColor(getResources().getColor(android.R.color.white));
                            } else if ("AWAITING_THRESHOLD".equals(electionState)) {
                                btnAction.setText("⏳ Threshold Status");
                                btnAction.setOnClickListener(v -> showThresholdStatusDialog(election, status));
                                btnAction.setEnabled(true);
                                btnAction.setBackgroundColor(getResources().getColor(android.R.color.holo_orange_dark));
                                btnAction.setTextColor(getResources().getColor(android.R.color.white));
                            } else if ("CLOSED".equals(electionState)) {
                                btnAction.setText("📊 View Results");
                                btnAction.setOnClickListener(v -> {
                                    Toast.makeText(ElectionsActivity.this,
                                            "Election closed. Threshold decryption in progress.",
                                            Toast.LENGTH_LONG).show();
                                });
                                btnAction.setEnabled(true);
                                btnAction.setBackgroundColor(getResources().getColor(android.R.color.holo_blue_dark));
                                btnAction.setTextColor(getResources().getColor(android.R.color.white));
                            } else {
                                btnAction.setText("View Details");
                                btnAction.setEnabled(false);
                                btnAction.setBackgroundColor(getResources().getColor(android.R.color.darker_gray));
                            }
                        } else {
                            // Fallback if threshold check fails
                            btnAction.setText("📊 View Results");
                            btnAction.setOnClickListener(v -> openResultsActivity(election));
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        // Fallback if network error
                        btnAction.setText("📊 View Results");
                        btnAction.setOnClickListener(v -> openResultsActivity(election));
                    }
                });
    }

    private void setupVoterButtons(Election election, Button btnAction) {
        String state = election.getState();

        if ("OPEN".equals(state) && !showResultsOnly) {
            if (VotingActivity.hasAnonymousTokenForElection(this, election.getId())) {
                btnAction.setText("Vote Now");
                btnAction.setOnClickListener(v -> openVotingActivity(election));
                btnAction.setEnabled(true);
                btnAction.setBackgroundColor(getResources().getColor(android.R.color.holo_green_dark));
                btnAction.setTextColor(getResources().getColor(android.R.color.white));
            } else {
                btnAction.setText("Complete Registration First");
                btnAction.setOnClickListener(v -> {
                    startActivity(new Intent(this, VoterRegistrationActivity.class)
                            .putExtra("electionId", election.getId()));
                });
                btnAction.setEnabled(true);
                btnAction.setBackgroundColor(getResources().getColor(android.R.color.holo_orange_dark));
                btnAction.setTextColor(getResources().getColor(android.R.color.white));
            }
        } else if ("RESULTS_PUBLISHED".equals(state) || showResultsOnly) {
            // Show "View Results" only for published results
            btnAction.setText("📊 View Results");
            btnAction.setOnClickListener(v -> openResultsActivity(election));
            btnAction.setEnabled(true);
            btnAction.setBackgroundColor(getResources().getColor(android.R.color.holo_purple));
            btnAction.setTextColor(getResources().getColor(android.R.color.white));
        } else if ("CLOSED".equals(state) || "AWAITING_THRESHOLD".equals(state)) {
            btnAction.setText("⏳ Results Processing");
            btnAction.setOnClickListener(v -> {
                Toast.makeText(ElectionsActivity.this,
                        "Results are being processed through threshold decryption. Please check back later.",
                        Toast.LENGTH_LONG).show();
            });
            btnAction.setEnabled(true);
            btnAction.setBackgroundColor(getResources().getColor(android.R.color.holo_blue_light));
            btnAction.setTextColor(getResources().getColor(android.R.color.white));
        } else {
            btnAction.setText("Election Not Started");
            btnAction.setEnabled(false);
            btnAction.setBackgroundColor(getResources().getColor(android.R.color.darker_gray));
        }
    }

    private void openElection(Election election) {
        Log.d("ELECTION_DEBUG", "Calling open election API for: " + election.getId());

        RetrofitClient.getInstance(this).getApiService().openElection(election.getId())
                .enqueue(new Callback<ApiResponse<Election>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Election>> call, Response<ApiResponse<Election>> response) {
                        Log.d("ELECTION_DEBUG", "Open election response code: " + response.code());

                        if (response.isSuccessful() && response.body() != null) {
                            ApiResponse<Election> apiResponse = response.body();
                            if (apiResponse.isSuccess()) {
                                Toast.makeText(ElectionsActivity.this,
                                        "Election '" + election.getTitle() + "' opened successfully!",
                                        Toast.LENGTH_SHORT).show();
                                loadElections();
                            } else {
                                String errorMsg = "Failed: " + apiResponse.getMessage();
                                Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                                Log.e("ELECTION_DEBUG", errorMsg);
                            }
                        } else {
                            String errorMsg = "Failed to open election - HTTP " + response.code();
                            if (response.errorBody() != null) {
                                try {
                                    errorMsg += ": " + response.errorBody().string();
                                } catch (IOException e) {
                                    errorMsg += " (Error reading response)";
                                }
                            }
                            Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                            Log.e("ELECTION_DEBUG", errorMsg);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Election>> call, Throwable t) {
                        String errorMsg = "Network error opening election: " + t.getMessage();
                        Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                        Log.e("ELECTION_DEBUG", errorMsg, t);
                    }
                });
    }

    private void closeElection(Election election) {
        Log.d("ELECTION_DEBUG", "Calling close election API for: " + election.getId());

        RetrofitClient.getInstance(this).getApiService().closeElection(election.getId())
                .enqueue(new Callback<ApiResponse<Election>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Election>> call, Response<ApiResponse<Election>> response) {
                        Log.d("ELECTION_DEBUG", "Close election response code: " + response.code());

                        if (response.isSuccessful() && response.body() != null) {
                            ApiResponse<Election> apiResponse = response.body();
                            if (apiResponse.isSuccess()) {
                                // ✅ FIXED: Show threshold dialog instead of just toast
                                showThresholdInitiatedDialog(election);
                            } else {
                                String errorMsg = "Failed: " + apiResponse.getMessage();
                                Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                                Log.e("ELECTION_DEBUG", errorMsg);
                            }
                        } else {
                            String errorMsg = "Failed to close election - HTTP " + response.code();
                            if (response.errorBody() != null) {
                                try {
                                    errorMsg += ": " + response.errorBody().string();
                                } catch (IOException e) {
                                    errorMsg += " (Error reading response)";
                                }
                            }
                            Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                            Log.e("ELECTION_DEBUG", errorMsg);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Election>> call, Throwable t) {
                        String errorMsg = "Network error closing election: " + t.getMessage();
                        Toast.makeText(ElectionsActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                        Log.e("ELECTION_DEBUG", errorMsg, t);
                    }
                });
    }

    // ✅ NEW: Show threshold initiated dialog
    private void showThresholdInitiatedDialog(Election election) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("🎉 Election Closed Successfully")
                .setMessage("Election '" + election.getTitle() + "' has been closed.\n\n" +
                        "🔐 **Threshold Decryption Initiated**\n\n" +
                        "The election is now waiting for threshold decryption:\n" +
                        "• 3 out of 5 trustees need to approve\n" +
                        "• Admin can monitor progress in Threshold Decryption screen\n" +
                        "• Results will be published after threshold is met\n\n" +
                        "Please inform trustees to submit their shares.")
                .setPositiveButton("Go to Threshold Monitor", (dialog, which) -> {
                    // Navigate to threshold management
                    Intent intent = new Intent(ElectionsActivity.this, ThresholdDecryptionActivity.class);
                    intent.putExtra("electionId", election.getId());
                    startActivity(intent);
                })
                .setNegativeButton("Refresh List", (dialog, which) -> {
                    loadElections(); // Refresh the elections list
                })
                .setCancelable(false)
                .show();
    }

    // ✅ NEW: Show threshold status dialog
    private void showThresholdStatusDialog(Election election, Map<String, Object> status) {
        int availableShares = status.get("availableShares") != null ?
                (int) status.get("availableShares") : 0;
        int requiredThreshold = status.get("requiredThreshold") != null ?
                (int) status.get("requiredThreshold") : 3;
        int totalTrustees = status.get("totalTrustees") != null ?
                (int) status.get("totalTrustees") : 5;

        new android.app.AlertDialog.Builder(this)
                .setTitle("⏳ Threshold Decryption Status")
                .setMessage("Election: " + election.getTitle() + "\n\n" +
                        "Current Status: Waiting for trustees\n\n" +
                        "Progress: " + availableShares + "/" + requiredThreshold + " shares\n" +
                        "Total Trustees: " + totalTrustees + "\n\n" +
                        "The election needs " + Math.max(0, requiredThreshold - availableShares) +
                        " more trustee(s) to submit their shares before results can be decrypted.")
                .setPositiveButton("Monitor Threshold", (dialog, which) -> {
                    Intent intent = new Intent(this, ThresholdDecryptionActivity.class);
                    intent.putExtra("electionId", election.getId());
                    startActivity(intent);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void openVotingActivity(Election election) {
        Intent intent = new Intent(this, VotingActivity.class);
        intent.putExtra("electionId", election.getId());
        intent.putExtra("electionTitle", election.getTitle());
        startActivity(intent);
    }

    private void openResultsActivity(Election election) {
        Intent intent = new Intent(this, ResultsActivity.class);
        intent.putExtra("electionId", election.getId());
        intent.putExtra("electionTitle", election.getTitle());
        startActivity(intent);
    }

    // FIXED: Correct method to open candidate management
    private void openManageCandidates(Election election) {
        Intent intent = new Intent(this, ManageCandidatesActivity.class);
        intent.putExtra("election", election); // Pass the Election object directly
        startActivity(intent);
    }
    // ✅ NEW: Open trustee management
    private void openManageTrustees(Election election) {
        Intent intent = new Intent(this, ManageTrusteesActivity.class);
        intent.putExtra("electionId", election.getId());
        intent.putExtra("electionTitle", election.getTitle());
        startActivity(intent);
    }

    // ✅ NEW: Open DKG cleanup for admins
    private void openDkgCleanup(Election election) {
        // Only for admins
        if (!isAdmin()) {
            Toast.makeText(this, "Admin access required", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, DkgCleanupActivity.class);
        intent.putExtra("electionId", election.getId());
        intent.putExtra("electionTitle", election.getTitle());
        startActivity(intent);
    }
}