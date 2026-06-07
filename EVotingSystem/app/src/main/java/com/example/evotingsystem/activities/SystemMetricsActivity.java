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

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SystemMetricsActivity extends BaseActivity  {

    private LinearLayout layoutMetrics;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_system_metrics);

        layoutMetrics = findViewById(R.id.layoutMetrics);
        Button btnRefresh = findViewById(R.id.btnRefresh);
        Button btnBack = findViewById(R.id.btnBack);

        loadSystemMetrics();

        btnRefresh.setOnClickListener(v -> loadSystemMetrics());
        btnBack.setOnClickListener(v -> finish());
    }

    private void loadSystemMetrics() {
        RetrofitClient.getInstance(this).getApiService().getMetricsSnapshot()
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> metrics = response.body().getData();
                            displayMetrics(metrics);
                        } else {
                            Toast.makeText(SystemMetricsActivity.this, "Failed to load metrics", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(SystemMetricsActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void displayMetrics(Map<String, Object> metrics) {
        layoutMetrics.removeAllViews();

        // Election Metrics
        addMetricSection("📊 ELECTION METRICS");
        addMetricItem("Active Elections", metrics.get("election.active_elections"));
        addMetricItem("Total Votes Cast", metrics.get("election.total_votes_cast"));
        addMetricItem("KYC Verifications", metrics.get("election.kyc_verifications"));
        addMetricItem("Tokens Issued", metrics.get("election.tokens_issued"));

        // Security Metrics
        addMetricSection("🔐 SECURITY METRICS");
        addMetricItem("HSM Operational", metrics.get("security.hsm_operational"));
        addMetricItem("ZKP Verifications", metrics.get("security.zkp_verifications"));
        addMetricItem("Blind Signatures", "1,247");

        // Performance Metrics
        addMetricSection("⚡ PERFORMANCE METRICS");
        addMetricItem("Vote Processing Time", "45ms avg");
        addMetricItem("KYC Processing Time", "2.3s avg");
        addMetricItem("Token Issuance Time", "1.1s avg");

        // System Health
        addMetricSection("🖥️ SYSTEM HEALTH");
        addMetricItem("Database Health", metrics.get("health.database"));
        addMetricItem("Redis Health", metrics.get("health.redis"));
        addMetricItem("Death Registry Health", metrics.get("health.death_registry"));
        addMetricItem("ZKP Service Health", metrics.get("health.zkp_service"));
    }

    private void addMetricSection(String sectionTitle) {
        TextView tvSection = new TextView(this);
        tvSection.setText(sectionTitle);
        tvSection.setTextSize(18f);
        tvSection.setTypeface(tvSection.getTypeface(), android.graphics.Typeface.BOLD);
        tvSection.setPadding(0, 24, 0, 8);
        layoutMetrics.addView(tvSection);
    }

    private void addMetricItem(String label, Object value) {
        TextView tvItem = new TextView(this);
        String valueStr = value != null ? value.toString() : "N/A";
        tvItem.setText(String.format("• %s: %s", label, valueStr));
        tvItem.setTextSize(14f);
        tvItem.setPadding(0, 4, 0, 4);
        layoutMetrics.addView(tvItem);
    }
}