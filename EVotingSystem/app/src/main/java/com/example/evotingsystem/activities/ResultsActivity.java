package com.example.evotingsystem.activities;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.example.evotingsystem.R;
import com.example.evotingsystem.api.RetrofitClient;
import com.example.evotingsystem.models.ApiResponse;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ResultsActivity extends BaseActivity  {

    private LinearLayout layoutResults;
    private TextView tvElectionTitle;
    private Long electionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_results);

        layoutResults = findViewById(R.id.layoutResults);
        tvElectionTitle = findViewById(R.id.tvElectionTitle);

        electionId = getIntent().getLongExtra("electionId", -1);
        String electionTitle = getIntent().getStringExtra("electionTitle");

        if (electionId == -1) {
            Toast.makeText(this, "Invalid election", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvElectionTitle.setText("Election Results: " + (electionTitle != null ? electionTitle : ""));

        loadResults();
    }

    private void loadResults() {
        RetrofitClient.getInstance(this).getApiService().getTallyResults(electionId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Map<String, Object>>> call,
                                           Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Map<String, Object> results = response.body().getData();
                            displayResults(results);
                        } else {
                            String errorMsg = "Results not available yet.";
                            if (response.body() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            Toast.makeText(ResultsActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                            displayNoResultsMessage();
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<Map<String, Object>>> call, Throwable t) {
                        Toast.makeText(ResultsActivity.this,
                                "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        Log.e("ResultsActivity", "Network failure", t);
                        displayNoResultsMessage();
                    }
                });
    }

    @SuppressWarnings("unchecked")
    private void displayResults(Map<String, Object> results) {
        layoutResults.removeAllViews();

        if (results == null || results.isEmpty()) {
            displayNoResultsMessage();
            return;
        }

        try {
            // Check if results contain tally data or threshold status
            if (results.containsKey("electionTitle") && results.containsKey("candidateResults")) {
                // Detailed results with winner information
                displayDetailedResults(results);
            } else if (results.containsKey("message")) {
                // Threshold pending message
                String message = (String) results.get("message");
                displayThresholdMessage(message);
            } else {
                // Simple tally results (candidate name -> vote count)
                displaySimpleTallyResults(results);
            }

        } catch (Exception e) {
            Log.e("ResultsActivity", "Error displaying results: " + e.getMessage());
            Toast.makeText(this, "Error displaying results", Toast.LENGTH_SHORT).show();
            displayNoResultsMessage();
        }
    }

    private void displayDetailedResults(Map<String, Object> results) {
        try {
            String electionTitle = (String) results.get("electionTitle");
            int totalVotes = (int) results.get("totalVotes");
            Map<String, Object> candidateResultsMap = (Map<String, Object>) results.get("candidateResults");
            List<String> winners = (List<String>) results.get("winners");
            Boolean isTie = (Boolean) results.get("isTie");
            String winner = (String) results.get("winner");

            // Header Card
            CardView headerCard = createCardView();
            LinearLayout headerLayout = createLinearLayout();

            TextView tvTitle = createTextView(electionTitle != null ? electionTitle : "Election Results",
                    20f, Color.parseColor("#2C3E50"), Typeface.BOLD);
            tvTitle.setGravity(Gravity.CENTER);
            headerLayout.addView(tvTitle);

            headerCard.addView(headerLayout);
            layoutResults.addView(headerCard);

            // Total Votes Card
            CardView totalCard = createCardView();
            LinearLayout totalLayout = createLinearLayout();

            TextView tvTotal = createTextView("Total Votes Cast: " + totalVotes,
                    16f, Color.parseColor("#34495E"), Typeface.BOLD);
            tvTotal.setGravity(Gravity.CENTER);
            totalLayout.addView(tvTotal);

            totalCard.addView(totalLayout);
            layoutResults.addView(totalCard);

            // Candidate Results
            if (candidateResultsMap != null && !candidateResultsMap.isEmpty()) {
                TextView tvResultsHeader = createTextView("Candidate Results",
                        18f, Color.parseColor("#2C3E50"), Typeface.BOLD);
                tvResultsHeader.setGravity(Gravity.CENTER);
                tvResultsHeader.setPadding(0, 20, 0, 20);
                layoutResults.addView(tvResultsHeader);

                for (Map.Entry<String, Object> entry : candidateResultsMap.entrySet()) {
                    int voteCount = (int) entry.getValue();
                    String candidateName = entry.getKey();
                    boolean isWinner = winners != null && winners.contains(candidateName);

                    // Create candidate card
                    CardView candidateCard = createCardView();
                    LinearLayout candidateLayout = createLinearLayout();

                    TextView tvCandidate = createTextView(candidateName,
                            16f, Color.parseColor("#2C3E50"), Typeface.BOLD);

                    TextView tvVotes = createTextView(voteCount + " votes",
                            14f, Color.parseColor("#7F8C8D"), Typeface.NORMAL);

                    // Style for winner
                    if (isWinner) {
                        candidateCard.setCardBackgroundColor(Color.parseColor("#E8F5E8"));
                        tvCandidate.setTextColor(Color.parseColor("#27AE60"));
                        tvVotes.setTextColor(Color.parseColor("#27AE60"));

                        // Add winner badge
                        TextView tvWinnerBadge = createTextView("🏆 WINNER",
                                12f, Color.parseColor("#27AE60"), Typeface.BOLD);
                        candidateLayout.addView(tvWinnerBadge);
                    }

                    candidateLayout.addView(tvCandidate);
                    candidateLayout.addView(tvVotes);
                    candidateCard.addView(candidateLayout);
                    layoutResults.addView(candidateCard);
                }
            }

            // Winner Announcement Section
            if (winner != null) {
                TextView spacer = new TextView(this);
                spacer.setHeight(30);
                layoutResults.addView(spacer);

                CardView winnerCard = createCardView();
                winnerCard.setCardBackgroundColor(Color.parseColor("#E3F2FD"));
                winnerCard.setCardElevation(8);

                LinearLayout winnerLayout = createLinearLayout();

                TextView tvWinnerHeader = createTextView(
                        isTie != null && isTie ? "🏆 ELECTION TIE 🏆" : "🏆 ELECTION WINNER 🏆",
                        20f, Color.parseColor("#1976D2"), Typeface.BOLD);
                tvWinnerHeader.setGravity(Gravity.CENTER);

                TextView tvWinnerName = createTextView(winner,
                        18f, Color.parseColor("#1976D2"), Typeface.BOLD);
                tvWinnerName.setGravity(Gravity.CENTER);

                winnerLayout.addView(tvWinnerHeader);
                winnerLayout.addView(tvWinnerName);
                winnerCard.addView(winnerLayout);
                layoutResults.addView(winnerCard);
            }

        } catch (Exception e) {
            Log.e("ResultsActivity", "Error in displayDetailedResults: " + e.getMessage());
            throw e;
        }
    }

    private void displaySimpleTallyResults(Map<String, Object> results) {
        try {
            int totalVotes = 0;
            String winner = "";
            int maxVotes = -1;

            // Calculate total votes and find winner
            for (Map.Entry<String, Object> entry : results.entrySet()) {
                if (entry.getValue() instanceof Number) {
                    int votes = ((Number) entry.getValue()).intValue();
                    totalVotes += votes;
                    if (votes > maxVotes) {
                        maxVotes = votes;
                        winner = entry.getKey();
                    }
                }
            }

            // Header Card
            CardView headerCard = createCardView();
            LinearLayout headerLayout = createLinearLayout();

            TextView tvTitle = createTextView("Election Results",
                    20f, Color.parseColor("#2C3E50"), Typeface.BOLD);
            tvTitle.setGravity(Gravity.CENTER);
            headerLayout.addView(tvTitle);

            headerCard.addView(headerLayout);
            layoutResults.addView(headerCard);

            // Total Votes Card
            CardView totalCard = createCardView();
            LinearLayout totalLayout = createLinearLayout();

            TextView tvTotal = createTextView("Total Votes Cast: " + totalVotes,
                    16f, Color.parseColor("#34495E"), Typeface.BOLD);
            tvTotal.setGravity(Gravity.CENTER);
            totalLayout.addView(tvTotal);

            totalCard.addView(totalLayout);
            layoutResults.addView(totalCard);

            // Candidate Results
            for (Map.Entry<String, Object> entry : results.entrySet()) {
                if (entry.getValue() instanceof Number) {
                    int votes = ((Number) entry.getValue()).intValue();
                    boolean isWinner = entry.getKey().equals(winner);

                    // Create candidate card
                    CardView candidateCard = createCardView();
                    LinearLayout candidateLayout = createLinearLayout();

                    TextView tvCandidate = createTextView(entry.getKey(),
                            16f, Color.parseColor("#2C3E50"), Typeface.BOLD);

                    TextView tvVotes = createTextView(votes + " votes",
                            14f, Color.parseColor("#7F8C8D"), Typeface.NORMAL);

                    // Style for winner
                    if (isWinner) {
                        candidateCard.setCardBackgroundColor(Color.parseColor("#E8F5E8"));
                        tvCandidate.setTextColor(Color.parseColor("#27AE60"));
                        tvVotes.setTextColor(Color.parseColor("#27AE60"));

                        TextView tvWinnerBadge = createTextView("🏆 WINNER",
                                12f, Color.parseColor("#27AE60"), Typeface.BOLD);
                        candidateLayout.addView(tvWinnerBadge);
                    }

                    candidateLayout.addView(tvCandidate);
                    candidateLayout.addView(tvVotes);
                    candidateCard.addView(candidateLayout);
                    layoutResults.addView(candidateCard);
                }
            }

            // Winner Announcement
            CardView winnerCard = createCardView();
            winnerCard.setCardBackgroundColor(Color.parseColor("#E3F2FD"));
            winnerCard.setCardElevation(8);

            LinearLayout winnerLayout = createLinearLayout();

            TextView tvWinnerHeader = createTextView("🏆 ELECTION WINNER 🏆",
                    20f, Color.parseColor("#1976D2"), Typeface.BOLD);
            tvWinnerHeader.setGravity(Gravity.CENTER);

            TextView tvWinnerName = createTextView(winner,
                    18f, Color.parseColor("#1976D2"), Typeface.BOLD);
            tvWinnerName.setGravity(Gravity.CENTER);

            winnerLayout.addView(tvWinnerHeader);
            winnerLayout.addView(tvWinnerName);
            winnerCard.addView(winnerLayout);
            layoutResults.addView(winnerCard);

        } catch (Exception e) {
            Log.e("ResultsActivity", "Error in displaySimpleTallyResults: " + e.getMessage());
            throw e;
        }
    }

    private void displayThresholdMessage(String message) {
        CardView messageCard = createCardView();
        messageCard.setCardBackgroundColor(Color.parseColor("#FFF3CD")); // Warning yellow

        LinearLayout messageLayout = createLinearLayout();

        TextView tvMessage = createTextView(
                "⏳ " + message + "\n\n" +
                        "Results will be available after threshold decryption is complete.",
                16f, Color.parseColor("#856404"), Typeface.NORMAL); // Dark yellow text
        tvMessage.setGravity(Gravity.CENTER);
        tvMessage.setPadding(0, 30, 0, 30);
        tvMessage.setLineSpacing(1.2f, 1.2f);

        messageLayout.addView(tvMessage);
        messageCard.addView(messageLayout);
        layoutResults.addView(messageCard);
    }

    private void displayNoResultsMessage() {
        CardView messageCard = createCardView();
        LinearLayout messageLayout = createLinearLayout();

        TextView tvMessage = createTextView(
                "No results available yet. The tally may still be computing or no votes were cast.",
                16f, Color.parseColor("#7F8C8D"), Typeface.NORMAL);
        tvMessage.setGravity(Gravity.CENTER);
        tvMessage.setPadding(0, 30, 0, 30);

        messageLayout.addView(tvMessage);
        messageCard.addView(messageLayout);
        layoutResults.addView(messageCard);
    }

    // Helper methods for creating UI components
    private CardView createCardView() {
        CardView cardView = new CardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(0, 0, 0, 16);
        cardView.setLayoutParams(cardParams);
        cardView.setCardElevation(4);
        cardView.setRadius(8);
        cardView.setCardBackgroundColor(Color.WHITE);
        cardView.setContentPadding(20, 20, 20, 20);
        return cardView;
    }

    private LinearLayout createLinearLayout() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        return linearLayout;
    }

    private TextView createTextView(String text, float textSize, int textColor, int style) {
        TextView textView = new TextView(this);
        textView.setText(text);
        textView.setTextSize(textSize);
        textView.setTextColor(textColor);
        textView.setTypeface(null, style);
        textView.setPadding(0, 8, 0, 8);
        return textView;
    }
}