package com.example.evotingsystem.activities;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.Candidate;
import com.example.evotingsystem.models.Election;

import java.io.IOException;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ManageCandidatesActivity extends BaseActivity  {

    private LinearLayout layoutCandidates;
    private Election currentElection;
    private static final String TAG = "ManageCandidates";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_candidates);

        // Get election data from intent
        currentElection = (Election) getIntent().getSerializableExtra("election");

        TextView tvElectionTitle = findViewById(R.id.tvElectionTitle);
        layoutCandidates = findViewById(R.id.layoutCandidates);
        Button btnAddCandidate = findViewById(R.id.btnAddCandidate);
        Button btnBack = findViewById(R.id.btnBack);

        if (currentElection != null) {
            tvElectionTitle.setText("Manage Candidates: " + currentElection.getTitle());
        } else {
            Toast.makeText(this, "No election selected", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        btnAddCandidate.setOnClickListener(v -> showAddCandidateDialog());
        btnBack.setOnClickListener(v -> finish());

        loadCandidates();
    }

    private void loadCandidates() {
        Log.d(TAG, "Loading candidates for election: " + currentElection.getId());

        // Show loading state
        showLoadingState();

        RetrofitClient.getInstance(this).getApiService().getCandidatesByElection(currentElection.getId())
                .enqueue(new Callback<ApiResponse<List<Candidate>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<Candidate>>> call, Response<ApiResponse<List<Candidate>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            List<Candidate> candidates = response.body().getData();
                            Log.d(TAG, "Loaded " + (candidates != null ? candidates.size() : 0) + " candidates");
                            displayCandidates(candidates);
                        } else {
                            String errorMsg = "Failed to load candidates";
                            if (response.body() != null && response.body().getMessage() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                            Log.e(TAG, errorMsg);
                            showEmptyState();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<Candidate>>> call, Throwable t) {
                        String errorMsg = "Network error: " + (t != null ? t.getMessage() : "Unknown error");
                        Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                        Log.e(TAG, errorMsg, t);
                        showEmptyState();
                    }
                });
    }

    private void showLoadingState() {
        layoutCandidates.removeAllViews();
        TextView tvLoading = new TextView(this);
        tvLoading.setText("Loading candidates...");
        tvLoading.setTextSize(16f);
        tvLoading.setPadding(0, 32, 0, 32);
        tvLoading.setGravity(View.TEXT_ALIGNMENT_CENTER);
        layoutCandidates.addView(tvLoading);
    }

    private void showEmptyState() {
        layoutCandidates.removeAllViews();
        TextView tvNoCandidates = new TextView(this);
        tvNoCandidates.setText("No candidates available or failed to load.\nClick 'Add Candidate' to get started.");
        tvNoCandidates.setTextSize(16f);
        tvNoCandidates.setPadding(0, 32, 0, 32);
        tvNoCandidates.setGravity(View.TEXT_ALIGNMENT_CENTER);
        layoutCandidates.addView(tvNoCandidates);
    }

    private void displayCandidates(List<Candidate> candidates) {
        layoutCandidates.removeAllViews();

        if (candidates == null || candidates.isEmpty()) {
            showEmptyState();
            return;
        }

        for (Candidate candidate : candidates) {
            if (candidate == null) continue;

            View candidateView = getLayoutInflater().inflate(R.layout.item_candidate_manage, layoutCandidates, false);

            TextView tvCandidateName = candidateView.findViewById(R.id.tvCandidateName);
            TextView tvCandidateParty = candidateView.findViewById(R.id.tvCandidateParty);
            TextView tvCandidateDescription = candidateView.findViewById(R.id.tvCandidateDescription);
            Button btnEditCandidate = candidateView.findViewById(R.id.btnEditCandidate);
            Button btnDeleteCandidate = candidateView.findViewById(R.id.btnDeleteCandidate);

            // Safe null checks
            String name = candidate.getName() != null ? candidate.getName() : "Unknown";
            String party = candidate.getParty() != null ? candidate.getParty() : "No Party";
            String description = candidate.getDescription() != null ? candidate.getDescription() : "No description";

            tvCandidateName.setText(name);
            tvCandidateParty.setText("Party: " + party);
            tvCandidateDescription.setText(description);

            btnEditCandidate.setOnClickListener(v -> showEditCandidateDialog(candidate));
            btnDeleteCandidate.setOnClickListener(v -> showDeleteConfirmation(candidate));

            layoutCandidates.addView(candidateView);
        }
    }

    private void showAddCandidateDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Add New Candidate");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_candidate, null);
        builder.setView(dialogView);

        android.widget.EditText etCandidateName = dialogView.findViewById(R.id.etCandidateName);
        android.widget.EditText etCandidateParty = dialogView.findViewById(R.id.etCandidateParty);
        android.widget.EditText etCandidateDescription = dialogView.findViewById(R.id.etCandidateDescription);

        builder.setPositiveButton("Add Candidate", (dialog, which) -> {
            String name = etCandidateName.getText().toString().trim();
            String party = etCandidateParty.getText().toString().trim();
            String description = etCandidateDescription.getText().toString().trim();

            if (name.isEmpty()) {
                Toast.makeText(this, "Candidate name is required", Toast.LENGTH_SHORT).show();
                return;
            }
            if (party.isEmpty()) {
                Toast.makeText(this, "Party is required", Toast.LENGTH_SHORT).show();
                return;
            }

            addCandidate(name, party, description);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showEditCandidateDialog(Candidate candidate) {
        if (candidate == null) return;

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Edit Candidate");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_candidate, null);
        builder.setView(dialogView);

        android.widget.EditText etCandidateName = dialogView.findViewById(R.id.etCandidateName);
        android.widget.EditText etCandidateParty = dialogView.findViewById(R.id.etCandidateParty);
        android.widget.EditText etCandidateDescription = dialogView.findViewById(R.id.etCandidateDescription);

        // Pre-fill existing data with null checks
        etCandidateName.setText(candidate.getName() != null ? candidate.getName() : "");
        etCandidateParty.setText(candidate.getParty() != null ? candidate.getParty() : "");
        etCandidateDescription.setText(candidate.getDescription() != null ? candidate.getDescription() : "");

        builder.setPositiveButton("Update Candidate", (dialog, which) -> {
            String name = etCandidateName.getText().toString().trim();
            String party = etCandidateParty.getText().toString().trim();
            String description = etCandidateDescription.getText().toString().trim();

            if (name.isEmpty()) {
                Toast.makeText(this, "Candidate name is required", Toast.LENGTH_SHORT).show();
                return;
            }
            if (party.isEmpty()) {
                Toast.makeText(this, "Party is required", Toast.LENGTH_SHORT).show();
                return;
            }

            updateCandidate(candidate.getId(), name, party, description);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void addCandidate(String name, String party, String description) {
        Candidate candidate = new Candidate();
        candidate.setName(name);
        candidate.setParty(party);
        candidate.setDescription(description);
        candidate.setElectionId(currentElection.getId());

        Log.d(TAG, "Adding candidate: " + name + " for election: " + currentElection.getId());

        RetrofitClient.getInstance(this).getApiService().addCandidate(candidate)
                .enqueue(new Callback<ApiResponse<Candidate>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Candidate>> call, Response<ApiResponse<Candidate>> response) {
                        Log.d(TAG, "Add candidate response code: " + response.code());

                        if (response.isSuccessful() && response.body() != null) {
                            ApiResponse<Candidate> apiResponse = response.body();
                            if (apiResponse.isSuccess()) {
                                Toast.makeText(ManageCandidatesActivity.this, "Candidate added successfully!", Toast.LENGTH_SHORT).show();
                                loadCandidates(); // Refresh the list
                            } else {
                                String errorMsg = apiResponse.getMessage() != null ? apiResponse.getMessage() : "Failed to add candidate";
                                Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                                Log.e(TAG, "API Error: " + errorMsg);
                            }
                        } else {
                            String errorMsg = "Server error: " + response.code();
                            if (response.errorBody() != null) {
                                try {
                                    errorMsg += " - " + response.errorBody().string();
                                } catch (IOException e) {
                                    errorMsg += " - Error reading response";
                                }
                            }
                            Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                            Log.e(TAG, errorMsg);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Candidate>> call, Throwable t) {
                        String errorMsg = "Network error: " + (t != null ? t.getMessage() : "Unknown error");
                        Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                        Log.e(TAG, errorMsg, t);
                    }
                });
    }

    private void updateCandidate(Long candidateId, String name, String party, String description) {
        if (candidateId == null) {
            Toast.makeText(this, "Invalid candidate ID", Toast.LENGTH_SHORT).show();
            return;
        }

        Candidate candidate = new Candidate();
        candidate.setId(candidateId);
        candidate.setName(name);
        candidate.setParty(party);
        candidate.setDescription(description);
        candidate.setElectionId(currentElection.getId());

        Log.d(TAG, "Updating candidate: " + candidateId + " - " + name);

        // For now, using add endpoint - you should add update endpoint in ApiService
        RetrofitClient.getInstance(this).getApiService().addCandidate(candidate)
                .enqueue(new Callback<ApiResponse<Candidate>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Candidate>> call, Response<ApiResponse<Candidate>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(ManageCandidatesActivity.this, "Candidate updated successfully!", Toast.LENGTH_SHORT).show();
                            loadCandidates(); // Refresh the list
                        } else {
                            String errorMsg = "Failed to update candidate";
                            if (response.body() != null && response.body().getMessage() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                            Log.e(TAG, errorMsg);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Candidate>> call, Throwable t) {
                        String errorMsg = "Network error: " + (t != null ? t.getMessage() : "Unknown error");
                        Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                        Log.e(TAG, errorMsg, t);
                    }
                });
    }

    private void showDeleteConfirmation(Candidate candidate) {
        if (candidate == null) return;

        new android.app.AlertDialog.Builder(this)
                .setTitle("Delete Candidate")
                .setMessage("Are you sure you want to delete " + candidate.getName() + "? This action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> deleteCandidate(candidate))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteCandidate(Candidate candidate) {
        if (candidate == null || candidate.getId() == null) {
            Toast.makeText(this, "Invalid candidate", Toast.LENGTH_SHORT).show();
            return;
        }

        Log.d(TAG, "Deleting candidate: " + candidate.getId());

        RetrofitClient.getInstance(this).getApiService().deleteCandidate(candidate.getId())
                .enqueue(new Callback<ApiResponse<String>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<String>> call, Response<ApiResponse<String>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(ManageCandidatesActivity.this, "Candidate deleted successfully!", Toast.LENGTH_SHORT).show();
                            loadCandidates(); // Refresh the list
                        } else {
                            String errorMsg = "Failed to delete candidate";
                            if (response.body() != null && response.body().getMessage() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                            Log.e(TAG, errorMsg);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<String>> call, Throwable t) {
                        String errorMsg = "Network error: " + (t != null ? t.getMessage() : "Unknown error");
                        Toast.makeText(ManageCandidatesActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                        Log.e(TAG, errorMsg, t);
                    }
                });
    }
}