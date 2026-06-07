package com.example.evotingsystem.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class LanguageUtils {

    private static final String PREF_NAME = "LanguagePrefs";
    private static final String KEY_LANGUAGE = "selected_language";

    public static void saveLanguage(Context context, String languageCode) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(KEY_LANGUAGE, languageCode);
        editor.apply();
    }

    public static String getSavedLanguage(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sharedPreferences.getString(KEY_LANGUAGE, "en");
    }

    public static boolean isTamilSelected(Context context) {
        return "ta".equals(getSavedLanguage(context));
    }

    public static String getLanguageName(Context context) {
        String code = getSavedLanguage(context);
        return "en".equals(code) ? "English" : "தமிழ்";
    }
}