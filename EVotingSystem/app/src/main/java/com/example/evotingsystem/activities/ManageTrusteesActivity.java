package com.example.evotingsystem.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.utils.SharedPrefManager;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ManageTrusteesActivity extends BaseActivity  {

    private LinearLayout layoutTrustees;
    private Long electionId;
    private String electionTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_trustees);

        // Get election data
        electionId = getIntent().getLongExtra("electionId", -1);
        electionTitle = getIntent().getStringExtra("electionTitle");

        if (electionId == -1) {
            Toast.makeText(this, "Invalid election", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        TextView tvTitle = findViewById(R.id.tvTitle);
        tvTitle.setText("Manage Trustees: " + (electionTitle != null ? electionTitle : "Election " + electionId));

        layoutTrustees = findViewById(R.id.layoutTrustees);
        Button btnAddTrustee = findViewById(R.id.btnAddTrustee);
        Button btnSetupThreshold = findViewById(R.id.btnSetupThreshold);
        Button btnBack = findViewById(R.id.btnBack);

        btnAddTrustee.setOnClickListener(v -> showAddTrusteeDialog());
        btnSetupThreshold.setOnClickListener(v -> setupThresholdDialog());
        btnBack.setOnClickListener(v -> finish());

        loadTrustees();
    }

    private void loadTrustees() {
        layoutTrustees.removeAllViews();

        RetrofitClient.getInstance(this).getApiService()
                .getTrusteesByElection(electionId) // This will now use /map endpoint
                .enqueue(new Callback<ApiResponse<List<Map<String, Object>>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<Map<String, Object>>>> call,
                                           Response<ApiResponse<List<Map<String, Object>>>> response) {

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            List<Map<String, Object>> trustees = response.body().getData();
                            Log.d("TRUSTEE_LOAD", "Loaded " + (trustees != null ? trustees.size() : 0) + " trustees");
                            displayTrustees(trustees);

                        } else {
                            Toast.makeText(ManageTrusteesActivity.this,
                                    "Failed to load trustees", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<Map<String, Object>>>> call, Throwable t) {
                        Toast.makeText(ManageTrusteesActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void displayTrustees(List<Map<String, Object>> trustees) {
        layoutTrustees.removeAllViews();

        if (trustees == null || trustees.isEmpty()) {
            TextView tvNoTrustees = new TextView(this);
            tvNoTrustees.setText("No trustees added yet. Click 'Add Trustee' to create one.");
            tvNoTrustees.setTextSize(16f);
            tvNoTrustees.setPadding(0, 16, 0, 16);
            layoutTrustees.addView(tvNoTrustees);
            return;
        }

        for (Map<String, Object> trustee : trustees) {
            View trusteeView = LayoutInflater.from(this)
                    .inflate(R.layout.item_trustee, layoutTrustees, false);

            TextView tvTrusteeName = trusteeView.findViewById(R.id.tvTrusteeName);
            TextView tvUsername = trusteeView.findViewById(R.id.tvUsername);
            TextView tvEmail = trusteeView.findViewById(R.id.tvEmail);
            TextView tvStatus = trusteeView.findViewById(R.id.tvStatus);
            Button btnEdit = trusteeView.findViewById(R.id.btnEdit);
            Button btnDelete = trusteeView.findViewById(R.id.btnDelete);

            // Set trustee details
            tvTrusteeName.setText(String.valueOf(trustee.get("name")));
            tvUsername.setText("Username: " + trustee.get("username"));
            tvEmail.setText("Email: " + trustee.get("email"));

            boolean shareProvided = false;
            Object shareProvidedObj = trustee.get("shareProvided");
            if (shareProvidedObj instanceof Boolean) {
                shareProvided = (Boolean) shareProvidedObj;
            } else if (shareProvidedObj != null) {
                shareProvided = Boolean.parseBoolean(shareProvidedObj.toString());
            }

            tvStatus.setText(shareProvided ? "✅ Share Provided" : "⏳ Share Pending");
            tvStatus.setTextColor(shareProvided ?
                    getResources().getColor(android.R.color.holo_green_dark) :
                    getResources().getColor(android.R.color.holo_orange_dark));

            // ✅ FIXED: Handle the ID properly (it might be Double from JSON)
            Object trusteeIdObj = trustee.get("id");
            if (trusteeIdObj != null) {
                try {
                    Long trusteeId;
                    if (trusteeIdObj instanceof Double) {
                        // Handle Double value (e.g., 1.0)
                        trusteeId = ((Double) trusteeIdObj).longValue();
                    } else if (trusteeIdObj instanceof Integer) {
                        // Handle Integer value
                        trusteeId = ((Integer) trusteeIdObj).longValue();
                    } else if (trusteeIdObj instanceof Long) {
                        // Handle Long value
                        trusteeId = (Long) trusteeIdObj;
                    } else {
                        // Try to parse as string
                        String idStr = trusteeIdObj.toString();
                        // Remove decimal point if present
                        if (idStr.contains(".")) {
                            idStr = idStr.substring(0, idStr.indexOf('.'));
                        }
                        trusteeId = Long.parseLong(idStr);
                    }

                    final Long finalTrusteeId = trusteeId;

                    btnEdit.setOnClickListener(v -> showEditTrusteeDialog(finalTrusteeId, trustee));
                    btnDelete.setOnClickListener(v -> deleteTrustee(finalTrusteeId));

                } catch (Exception e) {
                    Log.e("TRUSTEE_ID", "Error parsing trustee ID: " + trusteeIdObj, e);
                    // Disable buttons if ID parsing fails
                    btnEdit.setEnabled(false);
                    btnDelete.setEnabled(false);
                }
            } else {
                // Disable buttons if no ID
                btnEdit.setEnabled(false);
                btnDelete.setEnabled(false);
            }

            layoutTrustees.addView(trusteeView);
        }
    }

    private void showAddTrusteeDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Add New Trustee");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_trustee, null);
        builder.setView(dialogView);

        EditText etName = dialogView.findViewById(R.id.etName);
        EditText etUsername = dialogView.findViewById(R.id.etUsername);
        EditText etPassword = dialogView.findViewById(R.id.etPassword);
        EditText etEmail = dialogView.findViewById(R.id.etEmail);

        builder.setPositiveButton("Create", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String username = etUsername.getText().toString().trim();
            String password = etPassword.getText().toString().trim();
            String email = etEmail.getText().toString().trim();

            if (name.isEmpty() || username.isEmpty() || password.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "All fields are required", Toast.LENGTH_SHORT).show();
                return;
            }

            createTrustee(name, username, password, email);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void createTrustee(String name, String username, String password, String email) {
        Map<String, Object> request = new HashMap<>();
        request.put("name", name);
        request.put("username", username);
        request.put("password", password);
        request.put("email", email);
        request.put("electionId", electionId);

        Log.d("TRUSTEE_CREATE", "Sending request: " + request.toString());

        RetrofitClient.getInstance(this).getApiService()
                .createTrustee(request)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {

                        Log.d("TRUSTEE_CREATE", "Response code: " + response.code());

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            Log.d("TRUSTEE_CREATE", "Trustee created successfully");
                            Toast.makeText(ManageTrusteesActivity.this,
                                    "Trustee created successfully", Toast.LENGTH_SHORT).show();
                            loadTrustees(); // Refresh list

                        } else {
                            String errorMsg = "Failed to create trustee";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                                Log.e("TRUSTEE_CREATE", "Error message: " + errorMsg);
                            }

                            // Log error body for debugging
                            if (response.errorBody() != null) {
                                try {
                                    String errorBody = response.errorBody().string();
                                    Log.e("TRUSTEE_CREATE", "Error body: " + errorBody);
                                } catch (IOException e) {
                                    Log.e("TRUSTEE_CREATE", "Error reading error body", e);
                                }
                            }

                            Toast.makeText(ManageTrusteesActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Log.e("TRUSTEE_CREATE", "Network error: " + t.getMessage(), t);
                        Toast.makeText(ManageTrusteesActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showEditTrusteeDialog(Long trusteeId, Map<String, Object> trusteeData) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Edit Trustee");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_trustee, null);
        builder.setView(dialogView);

        EditText etName = dialogView.findViewById(R.id.etName);
        EditText etUsername = dialogView.findViewById(R.id.etUsername);
        EditText etPassword = dialogView.findViewById(R.id.etPassword);
        EditText etEmail = dialogView.findViewById(R.id.etEmail);

        // Pre-fill with current data
        etName.setText(String.valueOf(trusteeData.get("name")));
        etUsername.setText(String.valueOf(trusteeData.get("username")));
        etEmail.setText(String.valueOf(trusteeData.get("email")));
        etPassword.setHint("Leave empty to keep current password");

        builder.setPositiveButton("Update", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String username = etUsername.getText().toString().trim();
            String password = etPassword.getText().toString().trim();
            String email = etEmail.getText().toString().trim();

            if (name.isEmpty() || username.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Name, username and email are required", Toast.LENGTH_SHORT).show();
                return;
            }

            updateTrustee(trusteeId, name, username, password, email);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void updateTrustee(Long trusteeId, String name, String username, String password, String email) {
        Map<String, Object> request = new HashMap<>();
        request.put("name", name);
        request.put("username", username);
        request.put("email", email);

        // Only include password if provided
        if (!password.isEmpty()) {
            request.put("password", password);
        }

        request.put("electionId", electionId);

        RetrofitClient.getInstance(this).getApiService()
                .updateTrustee(trusteeId, request)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            Toast.makeText(ManageTrusteesActivity.this,
                                    "Trustee updated successfully", Toast.LENGTH_SHORT).show();
                            loadTrustees(); // Refresh list

                        } else {
                            String errorMsg = "Failed to update trustee";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            Toast.makeText(ManageTrusteesActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(ManageTrusteesActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void deleteTrustee(Long trusteeId) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Delete Trustee")
                .setMessage("Are you sure you want to delete this trustee? This action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> {
                    RetrofitClient.getInstance(this).getApiService()
                            .deleteTrustee(trusteeId)
                            .enqueue(new Callback<ApiResponse<Void>>() {
                                @Override
                                public void onResponse(Call<ApiResponse<Void>> call,
                                                       Response<ApiResponse<Void>> response) {

                                    if (response.isSuccessful()
                                            && response.body() != null
                                            && response.body().isSuccess()) {

                                        Toast.makeText(ManageTrusteesActivity.this,
                                                "Trustee deleted successfully", Toast.LENGTH_SHORT).show();
                                        loadTrustees(); // Refresh list

                                    } else {
                                        Toast.makeText(ManageTrusteesActivity.this,
                                                "Failed to delete trustee", Toast.LENGTH_SHORT).show();
                                    }
                                }

                                @Override
                                public void onFailure(Call<ApiResponse<Void>> call, Throwable t) {
                                    Toast.makeText(ManageTrusteesActivity.this,
                                            "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupThresholdDialog() {
        // First load trustees to check count
        RetrofitClient.getInstance(this).getApiService()
                .getTrusteesByElection(electionId)
                .enqueue(new Callback<ApiResponse<List<Map<String, Object>>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<Map<String, Object>>>> call,
                                           Response<ApiResponse<List<Map<String, Object>>>> response) {

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            List<Map<String, Object>> trustees = response.body().getData();

                            if (trustees.size() < 2) {
                                Toast.makeText(ManageTrusteesActivity.this,
                                        "Need at least 2 trustees for threshold setup", Toast.LENGTH_LONG).show();
                                return;
                            }

                            showThresholdSetupDialog(trustees.size());

                        } else {
                            Toast.makeText(ManageTrusteesActivity.this,
                                    "Failed to load trustees", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<Map<String, Object>>>> call, Throwable t) {
                        Toast.makeText(ManageTrusteesActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showThresholdSetupDialog(int trusteeCount) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_threshold_setup, null);

        TextView tvTrusteeCount = dialogView.findViewById(R.id.tvTrusteeCount);
        android.widget.SeekBar seekBarThreshold = dialogView.findViewById(R.id.seekBarThreshold);
        TextView tvThresholdValue = dialogView.findViewById(R.id.tvThresholdValue);

        tvTrusteeCount.setText("Total Trustees: " + trusteeCount);
        seekBarThreshold.setMax(trusteeCount);
        seekBarThreshold.setProgress(Math.min(3, trusteeCount)); // Default to 3 or trusteeCount

        // Initial display
        int threshold = seekBarThreshold.getProgress();
        tvThresholdValue.setText("Threshold: " + threshold + " shares required");

        // Update when seekbar changes
        seekBarThreshold.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                // Minimum threshold is 2
                if (progress < 2) {
                    progress = 2;
                    seekBar.setProgress(2);
                }
                tvThresholdValue.setText("Threshold: " + progress + " shares required");
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar seekBar) {}
        });

        new android.app.AlertDialog.Builder(this)
                .setTitle("Setup Threshold Cryptography")
                .setView(dialogView)
                .setPositiveButton("Setup", (dialog, which) -> {
                    int thresholdValue = seekBarThreshold.getProgress();
                    setupThreshold(thresholdValue);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupThreshold(int threshold) {
        RetrofitClient.getInstance(this).getApiService()
                .setupThreshold(electionId, threshold)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            Map<String, Object> result = response.body().getData();

                            // Show success dialog with details
                            showThresholdSuccessDialog(result);

                        } else {
                            String errorMsg = "Failed to setup threshold";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            Toast.makeText(ManageTrusteesActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(ManageTrusteesActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showThresholdSuccessDialog(Map<String, Object> result) {
        StringBuilder message = new StringBuilder();
        message.append("✅ Threshold Cryptography Setup Complete!\n\n");

        message.append("Total Trustees: ").append(result.get("totalTrustees")).append("\n");
        message.append("Threshold: ").append(result.get("threshold")).append(" shares required\n");
        message.append("Public Modulus: ").append(result.get("publicModulus").toString().substring(0, 50)).append("...\n\n");

        message.append("Trustees have been assigned their secret shares.\n");
        message.append("They can now login and participate in threshold decryption.\n\n");

        message.append("Next Steps:\n");
        message.append("1. Add candidates to the election\n");
        message.append("2. Open the election for voting\n");
        message.append("3. After closing, trustees will provide their shares\n");

        new android.app.AlertDialog.Builder(this)
                .setTitle("🎉 Setup Successful")
                .setMessage(message.toString())
                .setPositiveButton("Close", null)
                .show();
    }
}