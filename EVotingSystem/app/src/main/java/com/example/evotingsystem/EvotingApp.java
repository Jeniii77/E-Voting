package com.example.evotingsystem;

import android.app.Application;
import android.content.Context;
import android.util.Log;

import com.example.evotingsystem.api.RetrofitClient;

public class EvotingApp extends Application {

    private static final String TAG = "EvotingApp";
    private static EvotingApp instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;

        // Initialize app components
        initializeApp();

        Log.d(TAG, "E-Voting Application started successfully");
    }

    private void initializeApp() {
        try {
            // Pre-initialize Retrofit client
            RetrofitClient.getInstance(this);

            // Set up uncaught exception handler
            Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
                Log.e(TAG, "Uncaught exception in thread: " + thread.getName(), throwable);
                // You can restart the app or show error dialog here
            });

        } catch (Exception e) {
            Log.e(TAG, "Error during app initialization", e);
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        Log.w(TAG, "Low memory warning - clearing caches");
        // Clear Retrofit instance to free memory
        RetrofitClient.clearInstance();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_MODERATE) {
            Log.w(TAG, "Trim memory level: " + level + " - clearing caches");
            RetrofitClient.clearInstance();
        }
    }

    public static Context getContext() {
        return instance;
    }

    public static EvotingApp getInstance() {
        return instance;
    }
}