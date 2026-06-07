package com.example.evotingsystem.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.evotingsystem.models.User;
import com.google.gson.Gson;

public class SharedPrefManager {
    private static final String SHARED_PREF_NAME = Constants.SHARED_PREF_NAME;
    private static final String KEY_USER_OBJECT = "user_object";
    private static SharedPrefManager instance;
    private final Context context;

    private SharedPrefManager(Context context) { this.context = context; }

    public static synchronized SharedPrefManager getInstance(Context context) {
        if (instance == null) instance = new SharedPrefManager(context);
        return instance;
    }

    public void saveUser(User user) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();

        Gson gson = new Gson();
        String userJson = gson.toJson(user);
        editor.putString(KEY_USER_OBJECT, userJson);
        editor.apply();
    }

    public boolean isLoggedIn() {
        SharedPreferences sharedPreferences = context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE);
        return sharedPreferences.getString(KEY_USER_OBJECT, null) != null;
    }

    public User getUser() {
        SharedPreferences sharedPreferences = context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE);
        String userJson = sharedPreferences.getString(KEY_USER_OBJECT, null);
        if (userJson != null) {
            Gson gson = new Gson();
            return gson.fromJson(userJson, User.class);
        }
        return null;
    }

    public String getToken() {
        User user = getUser();
        return user != null ? user.getToken() : null;
    }

    public void logout() {
        SharedPreferences sharedPreferences = context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE);
        sharedPreferences.edit().clear().apply();
    }
}