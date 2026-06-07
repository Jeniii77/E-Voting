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
import com.example.evotingsystem.models.User;
import com.example.evotingsystem.utils.SharedPrefManager;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TrusteeDashboardActivity extends BaseActivity  {

    private TextView tvWelcome, tvShareStatus, tvElectionsInfo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trustee_dashboard);

        tvWelcome = findViewById(R.id.tvWelcome);
        tvShareStatus = findViewById(R.id.tvShareStatus);
        tvElectionsInfo = findViewById(R.id.tvElectionsInfo);
        Button btnProvideShare = findViewById(R.id.btnProvideShare);
        Button btnViewStatus = findViewById(R.id.btnViewStatus);
        Button btnParticipateDKG = findViewById(R.id.btnParticipateDKG); // NEW: DKG button
        Button btnLogout = findViewById(R.id.btnLogout);

        User user = SharedPrefManager.getInstance(this).getUser();
        if (user != null) {
            tvWelcome.setText("Welcome Trustee, " + user.getUsername() + "!");
        } else {
            tvWelcome.setText("Welcome Trustee!");
        }

        loadShareStatus();

        btnProvideShare.setOnClickListener(v -> {
            provideShare();
        });

        btnViewStatus.setOnClickListener(v -> {
            startActivity(new Intent(this, ThresholdDecryptionActivity.class));
        });

        // NEW: DKG Participation
        btnParticipateDKG.setOnClickListener(v -> {
            participateInDKG();
        });

        btnLogout.setOnClickListener(v -> {
            SharedPrefManager.getInstance(this).logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();
        });
    }

    private void loadShareStatus() {
        RetrofitClient.getInstance(this).getApiService()
                .getMyElections()
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> data = response.body().getData();
                            updateShareStatus(data);
                        } else {
                            tvShareStatus.setText("No assigned elections");
                            tvElectionsInfo.setText("You are not assigned to any elections yet.");
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        tvShareStatus.setText("Error loading status");
                        tvElectionsInfo.setText("Network error: " + t.getMessage());
                    }
                });
    }

    private void updateShareStatus(Map<String, Object> data) {
        try {
            if (data == null) {
                tvShareStatus.setText("No data received");
                tvElectionsInfo.setText("");
                return;
            }

            Map<String, Object> electionsMap =
                    (Map<String, Object>) data.get("elections");

            if (electionsMap == null || electionsMap.isEmpty()) {
                tvShareStatus.setText("No assigned elections");
                tvElectionsInfo.setText("You are not assigned to any elections yet.");
                return;
            }

            tvShareStatus.setText("Share status: Ready to provide");

            StringBuilder electionsInfo = new StringBuilder();
            electionsInfo.append("Assigned Elections:\n\n");

            for (Map.Entry<String, Object> entry : electionsMap.entrySet()) {
                Map<String, Object> electionInfo =
                        (Map<String, Object>) entry.getValue();

                String title = String.valueOf(electionInfo.get("title"));
                String status = String.valueOf(electionInfo.get("status"));
                String decryptionStatus =
                        String.valueOf(electionInfo.get("decryptionStatus"));

                electionsInfo.append("• ").append(title).append("\n");
                electionsInfo.append("  Status: ").append(status).append("\n");
                electionsInfo.append("  Decryption: ").append(decryptionStatus).append("\n\n");
            }

            tvElectionsInfo.setText(electionsInfo.toString());

        } catch (Exception e) {
            tvShareStatus.setText("Error parsing data");
            tvElectionsInfo.setText(e.getMessage());
            e.printStackTrace();
        }
    }

    private void provideShare() {
        RetrofitClient.getInstance(this).getApiService()
                .getMyElections()
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            Map<String, Object> data = response.body().getData();
                            Map<String, Object> electionsMap =
                                    (Map<String, Object>) data.get("elections");

                            if (electionsMap == null || electionsMap.isEmpty()) {
                                Toast.makeText(TrusteeDashboardActivity.this,
                                        "No elections assigned",
                                        Toast.LENGTH_LONG).show();
                                return;
                            }

                            String electionIdStr =
                                    electionsMap.keySet().iterator().next();

                            Intent intent =
                                    new Intent(TrusteeDashboardActivity.this,
                                            ProvideShareActivity.class);

                            intent.putExtra("electionId",
                                    Long.parseLong(electionIdStr));

                            startActivity(intent);

                        } else {
                            Toast.makeText(TrusteeDashboardActivity.this,
                                    "Failed to load elections",
                                    Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(TrusteeDashboardActivity.this,
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // NEW: DKG Participation Method
    private void participateInDKG() {
        RetrofitClient.getInstance(this).getApiService()
                .getMyElections()
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()) {

                            Map<String, Object> data = response.body().getData();
                            Map<String, Object> electionsMap =
                                    (Map<String, Object>) data.get("elections");

                            if (electionsMap == null || electionsMap.isEmpty()) {
                                Toast.makeText(TrusteeDashboardActivity.this,
                                        "No elections assigned for DKG",
                                        Toast.LENGTH_LONG).show();
                                return;
                            }

                            // Get first election
                            String electionIdStr = electionsMap.keySet().iterator().next();
                            Map<String, Object> electionInfo =
                                    (Map<String, Object>) electionsMap.get(electionIdStr);

                            // Check DKG status first
                            checkDKGStatus(Long.parseLong(electionIdStr));

                        } else {
                            Toast.makeText(TrusteeDashboardActivity.this,
                                    "Failed to load elections for DKG",
                                    Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(TrusteeDashboardActivity.this,
                                "Network error: " + t.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // NEW: Check DKG Status before participating
    private void checkDKGStatus(Long electionId) {
        RetrofitClient.getInstance(this).getApiService()
                .getDkgStatus(electionId)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            Map<String, Object> status = response.body();
                            boolean dkgComplete = Boolean.parseBoolean(
                                    String.valueOf(status.get("dkgComplete")));

                            if (dkgComplete) {
                                Toast.makeText(TrusteeDashboardActivity.this,
                                        "DKG already completed for this election",
                                        Toast.LENGTH_LONG).show();
                            } else {
                                // Navigate to DKG Participation Activity
                                Intent intent = new Intent(TrusteeDashboardActivity.this,
                                        DkgParticipationActivity.class);
                                intent.putExtra("electionId", electionId);
                                // Get trustee ID from user or generate
                                User user = SharedPrefManager.getInstance(
                                        TrusteeDashboardActivity.this).getUser();
                                String trusteeId = user != null ?
                                        "trustee_" + user.getUsername().hashCode() % 1000 :
                                        "trustee_" + System.currentTimeMillis() % 1000;
                                intent.putExtra("trusteeId", trusteeId);
                                startActivity(intent);
                            }
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        Toast.makeText(TrusteeDashboardActivity.this,
                                "Failed to check DKG status: " + t.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showProvideShareDialog(Map<String, Object> trusteeData) {
        Long selectedElectionId = Long.parseLong(
                trusteeData.get("electionId").toString()
        );

        Intent intent = new Intent(this, ProvideShareActivity.class);
        intent.putExtra("electionId", selectedElectionId);
        startActivity(intent);
    }
}