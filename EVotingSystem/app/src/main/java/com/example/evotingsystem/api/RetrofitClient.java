package com.example.evotingsystem.api;

import android.content.Context;
import android.util.Log;

import com.example.evotingsystem.utils.SharedPrefManager;
import com.example.evotingsystem.utils.Constants;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Cache;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {
    private static final String TAG = "RetrofitClient";
    private static RetrofitClient instance;
    private final ApiService apiService;
    private final Context context;
    private static final long CACHE_SIZE = 10 * 1024 * 1024; // 10 MB cache

    private RetrofitClient(Context context) {
        this.context = context.getApplicationContext();

        // Enhanced logging with memory management
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor(message -> {
            if (message.length() > 1000) {
                Log.d(TAG, message.substring(0, 1000) + "...");
            } else {
                Log.d(TAG, message);
            }
        });
        logging.setLevel(HttpLoggingInterceptor.Level.BODY);

        // Create cache
        Cache cache = new Cache(context.getCacheDir(), CACHE_SIZE);

        OkHttpClient client = new OkHttpClient.Builder()
                .cache(cache)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(new Interceptor() {
                    @Override
                    public Response intercept(Chain chain) throws IOException {
                        Request original = chain.request();

                        // Get token from SharedPreferences
                        String token = SharedPrefManager.getInstance(context).getToken();
                        Log.d(TAG, "=== RETROFIT INTERCEPTOR ===");
                        Log.d(TAG, "Request URL: " + original.url());
                        Log.d(TAG, "Token available: " + (token != null && !token.isEmpty()));
                        Log.d(TAG, "Token: " + (token != null ? token.substring(0, 20) + "..." : "NULL"));

                        Request.Builder requestBuilder = original.newBuilder()
                                .header("Content-Type", "application/json")
                                .header("Accept", "application/json")
                                .header("User-Agent", "EVoting-Android-App/1.0");

                        // Add Authorization header if token exists
                        if (token != null && !token.isEmpty()) {
                            requestBuilder.header("Authorization", "Bearer " + token);
                            Log.d(TAG, "✅ Adding Authorization header with token");
                        } else {
                            Log.w(TAG, "❌ No token available for Authorization header");
                        }

                        Request request = requestBuilder.build();

                        try {
                            Response response = chain.proceed(request);
                            Log.d(TAG, "Response Code: " + response.code() + " for URL: " + original.url());

                            // Handle token expiration
                            if (response.code() == 401 || response.code() == 403) {
                                Log.w(TAG, "Token expired or invalid (HTTP " + response.code() + "), clearing local token");
                                SharedPrefManager.getInstance(context).logout();

                                // Show toast if it's a voting-related request
                                if (original.url().toString().contains("/secure-votes") ||
                                        original.url().toString().contains("/elections")) {
                                    // You might want to handle this differently in production
                                    Log.e(TAG, "Authentication failed for protected endpoint");
                                }
                            }

                            return response;
                        } catch (IOException e) {
                            Log.e(TAG, "Network error: " + e.getMessage());
                            throw e;
                        }
                    }
                })
                .addInterceptor(logging)
                .addNetworkInterceptor(new Interceptor() {
                    @Override
                    public Response intercept(Chain chain) throws IOException {
                        Response response = chain.proceed(chain.request());
                        return response.newBuilder()
                                .header("Cache-Control", "public, max-age=60")
                                .build();
                    }
                })
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(Constants.BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .client(client)
                .build();

        apiService = retrofit.create(ApiService.class);

        Log.d(TAG, "RetrofitClient initialized successfully with base URL: " + Constants.BASE_URL);
    }

    public static synchronized RetrofitClient getInstance(Context context) {
        if (instance == null) {
            instance = new RetrofitClient(context);
        }
        return instance;
    }

    public ApiService getApiService() {
        return apiService;
    }

    // Clean up method to prevent memory leaks
    public static void clearInstance() {
        instance = null;
    }

    // Method to check if user is logged in
    public static boolean isUserLoggedIn(Context context) {
        return SharedPrefManager.getInstance(context).isLoggedIn();
    }

    // Method to get current user token
    public static String getCurrentToken(Context context) {
        return SharedPrefManager.getInstance(context).getToken();
    }
}