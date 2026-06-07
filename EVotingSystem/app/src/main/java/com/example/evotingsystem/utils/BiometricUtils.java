package com.example.evotingsystem.utils;

import android.content.Context;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import java.security.KeyStore;
import java.util.concurrent.Executor;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

public class BiometricUtils {
    private static final String TAG = "BiometricUtils";
    private static final String KEY_NAME = "evoting_biometric_key";

    private Context context;
    private BiometricPrompt biometricPrompt;
    private BiometricPrompt.PromptInfo promptInfo;

    public interface BiometricAuthCallback {
        void onSuccess();
        void onError(int errorCode, CharSequence errString);
        void onFailed();
    }

    public BiometricUtils(Context context) {
        this.context = context;
        setupBiometricPrompt();
    }

    /**
     * Check if device supports biometric authentication
     */
    public static boolean isBiometricAvailable(Context context) {
        BiometricManager biometricManager = BiometricManager.from(context);
        switch (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
            case BiometricManager.BIOMETRIC_SUCCESS:
                Log.d(TAG, "Biometric authentication available");
                return true;
            case BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE:
                Log.d(TAG, "No biometric features available on this device");
                return false;
            case BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE:
                Log.d(TAG, "Biometric features are currently unavailable");
                return false;
            case BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED:
                Log.d(TAG, "No biometric credentials enrolled");
                return false;
            default:
                Log.d(TAG, "Unknown biometric status");
                return false;
        }
    }

    /**
     * Setup biometric prompt
     */
    private void setupBiometricPrompt() {
        Executor executor = ContextCompat.getMainExecutor(context);

        biometricPrompt = new BiometricPrompt((FragmentActivity) context, executor,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        super.onAuthenticationSucceeded(result);
                        Log.d(TAG, "Biometric authentication successful");
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        super.onAuthenticationError(errorCode, errString);
                        Log.e(TAG, "Biometric authentication error: " + errString + " (code: " + errorCode + ")");
                    }

                    @Override
                    public void onAuthenticationFailed() {
                        super.onAuthenticationFailed();
                        Log.w(TAG, "Biometric authentication failed");
                    }
                });

        // Build prompt info
        promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("E-Voting Biometric Authentication")
                .setSubtitle("Verify your identity to continue")
                .setDescription("Use your fingerprint or device biometric to authenticate securely")
                .setNegativeButtonText("Cancel")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build();
    }

    /**
     * Start biometric authentication
     */
    public void authenticate(final BiometricAuthCallback callback) {
        if (!isBiometricAvailable(context)) {
            callback.onError(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
                    "Biometric authentication not available");
            return;
        }

        // Recreate callback for each authentication attempt
        Executor executor = ContextCompat.getMainExecutor(context);

        BiometricPrompt newBiometricPrompt = new BiometricPrompt((FragmentActivity) context, executor,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        super.onAuthenticationSucceeded(result);
                        Log.d(TAG, "Biometric authentication successful");
                        callback.onSuccess();
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        super.onAuthenticationError(errorCode, errString);
                        Log.e(TAG, "Biometric authentication error: " + errString);
                        callback.onError(errorCode, errString);
                    }

                    @Override
                    public void onAuthenticationFailed() {
                        super.onAuthenticationFailed();
                        Log.w(TAG, "Biometric authentication failed");
                        callback.onFailed();
                    }
                });

        try {
            newBiometricPrompt.authenticate(promptInfo);
        } catch (Exception e) {
            Log.e(TAG, "Biometric authentication failed: " + e.getMessage());
            callback.onError(-1, "Authentication setup failed: " + e.getMessage());
        }
    }

    /**
     * Simple biometric availability check
     */
    public static String getBiometricStatus(Context context) {
        BiometricManager biometricManager = BiometricManager.from(context);

        switch (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
            case BiometricManager.BIOMETRIC_SUCCESS:
                return "Available";
            case BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE:
                return "Not Supported";
            case BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE:
                return "Temporarily Unavailable";
            case BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED:
                return "Not Enrolled";
            default:
                return "Unknown Status";
        }
    }

    /**
     * Get user-friendly biometric status message
     */
    public static String getBiometricStatusMessage(Context context) {
        String status = getBiometricStatus(context);
        switch (status) {
            case "Available":
                return "Biometric authentication is available and ready";
            case "Not Supported":
                return "This device doesn't support biometric authentication";
            case "Temporarily Unavailable":
                return "Biometric features are temporarily unavailable";
            case "Not Enrolled":
                return "No biometric credentials enrolled on this device";
            default:
                return "Biometric status unknown";
        }
    }
}