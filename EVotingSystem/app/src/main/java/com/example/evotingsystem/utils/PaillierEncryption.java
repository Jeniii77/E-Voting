package com.example.evotingsystem.utils;

import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import com.example.evotingsystem.api.RetrofitClient;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PaillierEncryption {
    private BigInteger n, nsquare, g, lambda;
    private SecureRandom random;
    private Context context;
    private boolean isReady = false;

    private static final String TAG = "PaillierEncryption";

    public PaillierEncryption(Context context) {
        this.context = context;
        this.random = new SecureRandom();
        initializeWithDemoKey(); // Use demo key as fallback
        loadPublicKey(); // Still try to load from server
    }

    private void initializeWithDemoKey() {
        try {
            // Use a pre-generated demo public key for testing
            String demoPublicKey = "248249275275808706333551044317202075996020129928195715227049860267514628966199448804096690845322636179778508723462979454600909002602061274492978234656040143245582256755331670259318443887435247710552245419863994211938938494942803330314824264698787712811846145946227455983221262917470761945686145309906850825307946045680675238896690348859903639783083053425192486645765834591733197770389505543095324473004220573754781983477347443553535836722778699548742056911812743759897320579282854948254962298777386659896617992233294747366180226957224467733629105556247386903737377267920247118995284629932054969771683157340987372628293";

            n = new BigInteger(demoPublicKey);
            nsquare = n.multiply(n);
            g = n.add(BigInteger.ONE); // Standard g = n + 1
            lambda = n; // Simplified for demo

            isReady = true;
            Log.d(TAG, "Demo encryption initialized successfully. n bit length: " + n.bitLength());

        } catch (Exception e) {
            Log.e(TAG, "Error initializing demo encryption: " + e.getMessage());
        }
    }

    // In the loadPublicKey() method, update the call to use the correct endpoint:
    private void loadPublicKey() {
        Log.d(TAG, "Loading public key from server...");

        // Use the encryption endpoint instead of elections endpoint
        RetrofitClient.getInstance(context).getApiService().getPublicKey()
                .enqueue(new Callback<Map<String, String>>() {
                    @Override
                    public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            try {
                                Map<String, String> responseBody = response.body();
                                String publicKeyBase64 = responseBody.get("publicKey");

                                if (publicKeyBase64 != null && !publicKeyBase64.isEmpty()) {
                                    Log.d(TAG, "Server public key received, length: " + publicKeyBase64.length());
                                    initializeWithServerKey(publicKeyBase64);
                                } else {
                                    Log.w(TAG, "Empty public key in server response, using demo key");
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing server public key: " + e.getMessage());
                            }
                        } else {
                            Log.w(TAG, "Failed to load server encryption key. Code: " + response.code() + ", Using demo key");
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, String>> call, Throwable t) {
                        Log.w(TAG, "Network error loading server key: " + t.getMessage() + ", Using demo key");
                    }
                });
    }

    private void initializeWithServerKey(String publicKeyBase64) {
        try {
            // Handle both Base64 and direct string formats
            BigInteger serverN;
            try {
                // Try to decode as Base64 first
                byte[] publicKeyBytes = android.util.Base64.decode(publicKeyBase64, android.util.Base64.DEFAULT);
                serverN = new BigInteger(publicKeyBytes);
            } catch (Exception e) {
                // If Base64 fails, try direct BigInteger parsing
                Log.d(TAG, "Base64 decoding failed, trying direct BigInteger parsing");
                serverN = new BigInteger(publicKeyBase64);
            }

            n = serverN;
            nsquare = n.multiply(n);
            g = n.add(BigInteger.ONE);
            lambda = n;

            isReady = true;
            Log.d(TAG, "Server encryption initialized successfully. n bit length: " + n.bitLength());

        } catch (Exception e) {
            Log.e(TAG, "Error initializing server encryption: " + e.getMessage());
            // Keep using demo key if server key fails
        }
    }

    public BigInteger encrypt(BigInteger plaintext) {
        if (!isReady) {
            throw new IllegalStateException("Encryption system not ready");
        }

        try {
            // Ensure plaintext is within valid range
            if (plaintext.compareTo(BigInteger.ZERO) < 0) {
                throw new IllegalArgumentException("Plaintext must be non-negative");
            }
            if (plaintext.compareTo(n) >= 0) {
                throw new IllegalArgumentException("Plaintext must be less than n");
            }

            // Generate random r where 1 < r < n and gcd(r, n) = 1
            BigInteger r;
            do {
                r = new BigInteger(n.bitLength(), random);
            } while (r.compareTo(BigInteger.ONE) <= 0 ||
                    r.compareTo(n) >= 0 ||
                    !r.gcd(n).equals(BigInteger.ONE));

            // Encryption: c = (g^m * r^n) mod n^2
            BigInteger gm = g.modPow(plaintext, nsquare);
            BigInteger rn = r.modPow(n, nsquare);
            BigInteger ciphertext = gm.multiply(rn).mod(nsquare);

            // ✅ FIXED: Log size information
            int ciphertextLength = ciphertext.toString().length();
            Log.d(TAG, "Encryption successful - Plaintext: " + plaintext +
                    ", Ciphertext length: " + ciphertextLength + " characters");

            if (ciphertextLength > 4000) {
                Log.w(TAG, "⚠️ WARNING: Ciphertext is very large (" + ciphertextLength + " chars)");
            }

            return ciphertext;

        } catch (Exception e) {
            Log.e(TAG, "Encryption error: " + e.getMessage(), e);
            throw new RuntimeException("Encryption failed: " + e.getMessage(), e);
        }
    }

    public BigInteger encrypt(long plaintext) {
        return encrypt(BigInteger.valueOf(plaintext));
    }

    public boolean isReady() {
        return isReady;
    }

    public String getStatus() {
        if (!isReady) {
            return "Not ready";
        }
        return "Ready (n bits: " + n.bitLength() + ")";
    }
}