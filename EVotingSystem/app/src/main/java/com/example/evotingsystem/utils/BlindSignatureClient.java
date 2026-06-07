package com.example.evotingsystem.utils;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.UUID;

public class BlindSignatureClient {
    private BigInteger n; // RSA modulus from server
    private BigInteger e = new BigInteger("65537"); // public exponent
    private SecureRandom random;

    public BlindSignatureClient(BigInteger modulus) {
        this.n = modulus;
        this.random = new SecureRandom();
    }

    public BigInteger generateSecureBlindingFactor() {
        BigInteger r;
        int maxAttempts = 100;
        int attempts = 0;

        do {
            // Generate random number in range [2, n-1]
            r = new BigInteger(n.bitLength() - 1, random);
            r = r.add(BigInteger.ONE); // Ensure r >= 1
            attempts++;

            if (attempts > maxAttempts) {
                throw new RuntimeException("Failed to generate suitable blinding factor after " + maxAttempts + " attempts");
            }

        } while (r.compareTo(BigInteger.ONE) <= 0 ||
                r.compareTo(n) >= 0 ||
                !r.gcd(n).equals(BigInteger.ONE));

        return r;
    }

    public BigInteger createSecureTokenMessage(Long electionId, String sessionId) {
        try {
            // Create a secure random token with multiple entropy sources
            String tokenData = UUID.randomUUID().toString() + ":" +
                    electionId + ":" +
                    System.nanoTime() + ":" +
                    sessionId + ":" +
                    new BigInteger(256, random).toString(16);

            // Hash the token data using SHA-256
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(tokenData.getBytes());

            // Convert to BigInteger and ensure it's within modulus range
            BigInteger message = new BigInteger(1, hash);

            // 🔥 FIX: Ensure message is not zero
            if (message.equals(BigInteger.ZERO)) {
                message = BigInteger.ONE;
            }

            if (message.compareTo(n) >= 0) {
                message = message.mod(n);
                // If mod results in 0, use 1 instead
                if (message.equals(BigInteger.ZERO)) {
                    message = BigInteger.ONE;
                }
            }

            return message;

        } catch (Exception e) {
            throw new RuntimeException("Failed to create secure token message", e);
        }
    }

    public BigInteger blindMessage(BigInteger message, BigInteger r) {
        try {
            // Validate inputs
            if (message == null || r == null) {
                throw new IllegalArgumentException("Message and blinding factor cannot be null");
            }

            if (message.compareTo(n) >= 0) {
                throw new IllegalArgumentException("Message must be less than modulus n");
            }

            // 🔥 FIX: Ensure message is not zero
            if (message.equals(BigInteger.ZERO)) {
                throw new IllegalArgumentException("Message cannot be zero");
            }

            // blinding: message * r^e mod n
            BigInteger r_e = r.modPow(e, n);
            BigInteger blinded = message.multiply(r_e).mod(n);

            // 🔥 FIX: Ensure blinded message is not zero
            if (blinded.equals(BigInteger.ZERO)) {
                // Generate new blinding factor and retry
                throw new RuntimeException("Blinded message is zero - need to regenerate blinding factor");
            }

            return blinded;

        } catch (Exception ex) {
            throw new RuntimeException("Blinding failed: " + ex.getMessage(), ex);
        }
    }

    public BigInteger unblindSignature(BigInteger blindedSignature, BigInteger r) {
        try {
            // 🔥 FIX: EXTENSIVE VALIDATION
            if (blindedSignature == null || r == null) {
                throw new IllegalArgumentException("Signature and blinding factor cannot be null");
            }

            // Check for zero signature
            if (blindedSignature.equals(BigInteger.ZERO)) {
                throw new ArithmeticException("Invalid blinded signature: Zero received from server");
            }

            // Check for zero blinding factor
            if (r.equals(BigInteger.ZERO)) {
                throw new ArithmeticException("Invalid blinding factor: Zero is not allowed");
            }

            // Check if r is coprime with n
            if (!r.gcd(n).equals(BigInteger.ONE)) {
                throw new ArithmeticException("Blinding factor is not coprime with modulus");
            }

            // unblind: blinded_signature / r mod n
            BigInteger r_inv = r.modInverse(n);
            BigInteger unblindedSignature = blindedSignature.multiply(r_inv).mod(n);

            // 🔥 FIX: Validate unblinded signature is not zero
            if (unblindedSignature.equals(BigInteger.ZERO)) {
                throw new ArithmeticException("Unblinded signature resulted in zero - cryptographic error");
            }

            return unblindedSignature;

        } catch (ArithmeticException ex) {
            // More specific error message for arithmetic issues
            throw new RuntimeException("Unblinding failed (cryptographic error): " + ex.getMessage(), ex);
        } catch (Exception ex) {
            throw new RuntimeException("Unblinding failed: " + ex.getMessage(), ex);
        }
    }

    public boolean verifySignature(BigInteger message, BigInteger signature) {
        try {
            BigInteger verified = signature.modPow(e, n);
            return verified.equals(message);
        } catch (Exception e) {
            return false;
        }
    }

    public BigInteger getModulus() {
        return n;
    }
}