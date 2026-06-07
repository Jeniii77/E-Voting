package com.example.evotingsystem.activities;

import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.utils.ThresholdCryptoClient;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DkgParticipationActivity extends BaseActivity  {

    private LinearLayout layoutSteps;
    private TextView tvStatus;
    private Button btnGeneratePolynomial, btnSubmitShares, btnCheckStatus;
    private Long electionId;
    private String trusteeId;
    private ThresholdCryptoClient cryptoClient;
    private Map<String, Object> polynomialData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dkg_participation);

        layoutSteps = findViewById(R.id.layoutSteps);
        tvStatus = findViewById(R.id.tvStatus);
        btnGeneratePolynomial = findViewById(R.id.btnGeneratePolynomial);
        btnSubmitShares = findViewById(R.id.btnSubmitShares);
        btnCheckStatus = findViewById(R.id.btnCheckStatus);

        Button btnBack = findViewById(R.id.btnBack);

        electionId = getIntent().getLongExtra("electionId", -1);
        trusteeId = getIntent().getStringExtra("trusteeId");

        if (trusteeId == null) {
            trusteeId = "trustee_" + System.currentTimeMillis() % 1000;
        }

        cryptoClient = new ThresholdCryptoClient();

        tvStatus.setText("Election: " + electionId + "\nTrustee: " + trusteeId);

        btnGeneratePolynomial.setOnClickListener(v -> generatePolynomial());
        btnSubmitShares.setOnClickListener(v -> submitShares());
        btnCheckStatus.setOnClickListener(v -> checkDkgStatus());
        btnBack.setOnClickListener(v -> finish());

        checkDkgStatus();
    }

    private void generatePolynomial() {
        try {
            // Generate polynomial using ThresholdCryptoClient
            polynomialData = cryptoClient.generateDKGPolynomial(3); // threshold = 3

            addStep("✅ Generated polynomial coefficients");
            addStep("📝 Computed commitments for verification");
            addStep("🔐 Polynomial ready for share computation");

            btnGeneratePolynomial.setEnabled(false);
            btnSubmitShares.setEnabled(true);

            Toast.makeText(this, "Polynomial generated successfully", Toast.LENGTH_SHORT).show();

        } catch (Exception e) {
            Toast.makeText(this, "Error generating polynomial: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void submitShares() {
        if (polynomialData == null || electionId == -1) {
            Toast.makeText(this, "Generate polynomial first", Toast.LENGTH_SHORT).show();
            return;
        }

        // Create request with polynomial data
        Map<String, Object> request = new HashMap<>();
        request.put("electionId", electionId);

        // Get coefficients and compute shares
        String coefficientsStr = (String) polynomialData.get("coefficients");

        // Compute shares for 5 trustees (adjust based on your election)
        Map<String, String> shares = new HashMap<>();
        try {
            // Parse coefficients string
            String coeffStr = coefficientsStr.substring(1, coefficientsStr.length() - 1);
            String[] coeffArray = coeffStr.split(", ");

            // Convert to BigInteger array
            java.math.BigInteger[] coefficients = new java.math.BigInteger[coeffArray.length];
            for (int i = 0; i < coeffArray.length; i++) {
                coefficients[i] = new java.math.BigInteger(coeffArray[i]);
            }

            // Compute shares for trustees 1-5
            for (int i = 1; i <= 5; i++) {
                java.math.BigInteger x = java.math.BigInteger.valueOf(i);
                java.math.BigInteger share = java.math.BigInteger.ZERO;
                for (int j = 0; j < coefficients.length; j++) {
                    share = share.add(coefficients[j].multiply(x.pow(j)));
                }
                shares.put("trustee_" + i, share.toString());
            }

        } catch (Exception e) {
            Toast.makeText(this, "Error computing shares: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
            return;
        }

        request.put("receivedShares", shares);

        RetrofitClient.getInstance(this).getApiService()
                .submitDkgShares(trusteeId, request)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            Map<String, Object> result = response.body();
                            if ("SHARE_COMPUTED".equals(result.get("status"))) {
                                addStep("✅ Shares submitted successfully");
                                addStep("🔑 Public key computed: " +
                                        (result.get("publicKey") != null ?
                                                result.get("publicKey").toString().substring(0, 20) + "..." :
                                                "Generated"));
                                btnSubmitShares.setEnabled(false);
                                Toast.makeText(DkgParticipationActivity.this,
                                        "Shares submitted successfully", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(DkgParticipationActivity.this,
                                        "Share submission failed: " + result.get("error"),
                                        Toast.LENGTH_LONG).show();
                            }
                        } else {
                            Toast.makeText(DkgParticipationActivity.this,
                                    "Failed to submit shares", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        Toast.makeText(DkgParticipationActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void checkDkgStatus() {
        if (electionId == -1) return;

        RetrofitClient.getInstance(this).getApiService()
                .getDkgStatus(electionId)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call,
                                           Response<Map<String, Object>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            Map<String, Object> status = response.body();
                            displayDkgStatus(status);
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        Toast.makeText(DkgParticipationActivity.this,
                                "Failed to get DKG status", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void displayDkgStatus(Map<String, Object> status) {
        StringBuilder sb = new StringBuilder();
        sb.append("📊 DKG Status\n\n");
        sb.append("Total Trustees: ").append(status.get("totalTrustees")).append("\n");
        sb.append("Phase 1 (Initialized): ").append(status.get("phase1Initialized")).append("\n");
        sb.append("Phase 2 (Shares Computed): ").append(status.get("phase2SharesComputed")).append("\n");
        sb.append("Has Public Key: ").append(status.get("hasPublicKey")).append("\n");
        sb.append("DKG Complete: ").append(status.get("dkgComplete")).append("\n");

        tvStatus.setText(sb.toString());
    }

    private void addStep(String step) {
        TextView stepView = new TextView(this);
        stepView.setText("• " + step);
        stepView.setTextSize(14);
        stepView.setPadding(0, 8, 0, 8);
        layoutSteps.addView(stepView);
    }
}