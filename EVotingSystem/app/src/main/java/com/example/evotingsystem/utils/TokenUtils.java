package com.example.evotingsystem.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class TokenUtils {

    public static boolean hasAnonymousTokenForElection(Context context, Long electionId) {
        if (electionId == null || electionId == -1) return false;
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        String token = prefs.getString("anonymous_token_" + electionId, null);
        return token != null;
    }

    public static String getAnonymousToken(Context context, Long electionId) {
        if (electionId == null || electionId == -1) return null;
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        return prefs.getString("anonymous_token_" + electionId, null);
    }

    public static void saveAnonymousToken(Context context, Long electionId, String token) {
        if (electionId == null || electionId == -1 || token == null) return;
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        prefs.edit().putString("anonymous_token_" + electionId, token).apply();
    }

    public static void removeAnonymousToken(Context context, Long electionId) {
        if (electionId == null || electionId == -1) return;
        SharedPreferences prefs = context.getSharedPreferences("EVotingTokens", Context.MODE_PRIVATE);
        prefs.edit().remove("anonymous_token_" + electionId).apply();
    }
}
