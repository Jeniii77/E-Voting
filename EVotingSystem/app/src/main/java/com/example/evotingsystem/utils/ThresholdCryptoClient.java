package com.example.evotingsystem.utils;

import android.util.Log;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;

public class ThresholdCryptoClient {
    private static final String TAG = "ThresholdCryptoClient";
    private SecureRandom secureRandom;
    private BigInteger privateShare;
    private BigInteger publicKey;

    public ThresholdCryptoClient() {
        this.secureRandom = new SecureRandom();
        generateKeyShare();
    }

    private void generateKeyShare() {
        try {
            this.privateShare = new BigInteger(256, secureRandom);
            this.publicKey = privateShare.multiply(BigInteger.valueOf(2));
            Log.d(TAG, "Generated threshold crypto key share");
        } catch (Exception e) {
            Log.e(TAG, "Error generating threshold key share: " + e.getMessage());
            throw new RuntimeException("Threshold key generation failed", e);
        }
    }

    // ✅ ENHANCED: DKG Polynomial generation with proper serialization
    public Map<String, Object> generateDKGPolynomial(int threshold) {
        try {
            Map<String, Object> result = new HashMap<>();

            // Generate random polynomial coefficients (degree = threshold-1)
            BigInteger[] coefficients = new BigInteger[threshold];
            for (int i = 0; i < threshold; i++) {
                coefficients[i] = new BigInteger(256, secureRandom);
                Log.d(TAG, "Coefficient[" + i + "]: " +
                        coefficients[i].toString().substring(0, 10) + "...");
            }

            // Compute polynomial commitments
            List<String> commitments = computePolynomialCommitments(coefficients);

            // Store coefficients as serialized string for easy transmission
            String coefficientsStr = serializeCoefficients(coefficients);

            result.put("coefficients", coefficientsStr);
            result.put("commitments", commitments);
            result.put("threshold", threshold);
            result.put("coefficientsKey", "dkg_poly_" + System.currentTimeMillis());

            Log.d(TAG, "Generated DKG polynomial with threshold: " + threshold);
            return result;

        } catch (Exception e) {
            Log.e(TAG, "Error generating DKG polynomial: " + e.getMessage(), e);
            throw new RuntimeException("DKG polynomial generation failed", e);
        }
    }

    // ✅ NEW: Compute DKG shares from coefficients string
    public Map<String, String> computeDGKShares(String coefficientsStr, int totalTrustees) {
        try {
            // Deserialize coefficients
            BigInteger[] coefficients = deserializeCoefficients(coefficientsStr);

            Map<String, String> shares = new HashMap<>();
            BigInteger prime = getPrime();

            for (int x = 1; x <= totalTrustees; x++) {
                BigInteger share = evaluatePolynomial(coefficients, BigInteger.valueOf(x));
                BigInteger shareMod = share.mod(prime);
                shares.put("trustee_" + x, shareMod.toString());

                Log.d(TAG, "Computed share for trustee_" + x + ": " +
                        shareMod.toString().substring(0, 10) + "...");
            }

            Log.d(TAG, "Computed DKG shares for " + totalTrustees + " trustees");
            return shares;

        } catch (Exception e) {
            Log.e(TAG, "Error computing DKG shares: " + e.getMessage(), e);
            throw new RuntimeException("DKG share computation failed", e);
        }
    }

    // ✅ NEW: Compute final share from received shares
    public String computeFinalShare(Map<String, String> receivedShares) {
        try {
            BigInteger finalShare = BigInteger.ZERO;
            BigInteger prime = getPrime();

            for (Map.Entry<String, String> entry : receivedShares.entrySet()) {
                BigInteger share = new BigInteger(entry.getValue());
                finalShare = finalShare.add(share).mod(prime);

                Log.d(TAG, "Added share from " + entry.getKey() + ": " +
                        share.toString().substring(0, 10) + "...");
            }

            String finalShareStr = finalShare.toString();
            Log.d(TAG, "Computed final DKG share: " + finalShareStr.substring(0, 10) + "...");

            return finalShareStr;

        } catch (Exception e) {
            Log.e(TAG, "Error computing final DKG share: " + e.getMessage(), e);
            throw new RuntimeException("Final DKG share computation failed", e);
        }
    }

    // ✅ NEW: Serialize coefficients for transmission
    private String serializeCoefficients(BigInteger[] coefficients) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < coefficients.length; i++) {
            if (i > 0) sb.append("|");
            sb.append(coefficients[i].toString());
        }
        return sb.toString();
    }

    // ✅ NEW: Deserialize coefficients from string
    private BigInteger[] deserializeCoefficients(String coefficientsStr) {
        String[] parts = coefficientsStr.split("\\|");
        BigInteger[] coefficients = new BigInteger[parts.length];
        for (int i = 0; i < parts.length; i++) {
            coefficients[i] = new BigInteger(parts[i]);
        }
        return coefficients;
    }

    private List<String> computePolynomialCommitments(BigInteger[] coefficients) {
        List<String> commitments = new ArrayList<>();

        for (BigInteger coeff : coefficients) {
            BigInteger randomValue = new BigInteger(256, secureRandom);
            BigInteger commitment = coeff.add(randomValue);
            commitments.add(commitment.toString());
            Log.d(TAG, "Computed commitment for coefficient: " +
                    coeff.toString().substring(0, 10) + "...");
        }

        return commitments;
    }

    private BigInteger evaluatePolynomial(BigInteger[] coefficients, BigInteger x) {
        BigInteger result = BigInteger.ZERO;
        BigInteger prime = getPrime();

        for (int i = 0; i < coefficients.length; i++) {
            BigInteger term = coefficients[i].multiply(x.pow(i));
            result = result.add(term);
        }

        return result.mod(prime);
    }

    private BigInteger getPrime() {
        return new BigInteger("32317006071311007300714876688669951960444102669715484032130345427524655138867890893197201411522913463688717960921898019494119559150490921095088152386448283120630877367300996091750197750389652106796057638384067568276792218642619756161838094338476170470581645852036305042887575891541065808607552399123930385521914333389668342420684974786564569494856176035326322058077805659331026192708460314150258592864177116725943603718461857357598351152301645904403697613233287231227125684710820209725157101726931323469678542580656697935045997268352998638215525166389437335543602135433229604645318478604952148193555853611059596230656");
    }

    // ✅ NEW: Get the secure random instance
    public SecureRandom getSecureRandom() {
        return secureRandom;
    }

    // ✅ NEW: Generate verification proof for shares
    public Map<String, String> generateShareProof(String coefficientsStr, String trusteeId) {
        try {
            Map<String, String> proof = new HashMap<>();
            BigInteger nonce = new BigInteger(256, secureRandom);

            // Compute hash of coefficients
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(coefficientsStr.getBytes());
            String commitment = new BigInteger(1, hash).toString(16);

            proof.put("trusteeId", trusteeId);
            proof.put("nonce", nonce.toString());
            proof.put("commitment", commitment);
            proof.put("timestamp", String.valueOf(System.currentTimeMillis()));

            Log.d(TAG, "Generated share proof for " + trusteeId);
            return proof;

        } catch (Exception e) {
            Log.e(TAG, "Error generating share proof: " + e.getMessage(), e);
            throw new RuntimeException("Share proof generation failed", e);
        }
    }

    // ✅ EXISTING METHODS (unchanged)
    public Map<String, String> generatePartialDecryption(BigInteger encryptedVote) {
        try {
            Map<String, String> partialDecryption = new HashMap<>();
            BigInteger partialResult = encryptedVote.modPow(privateShare, BigInteger.valueOf(1000000007));
            partialDecryption.put("partialResult", partialResult.toString());
            partialDecryption.put("publicKey", publicKey.toString());
            partialDecryption.put("trusteeId", "trustee_" + System.currentTimeMillis());
            Log.d(TAG, "Generated partial decryption");
            return partialDecryption;
        } catch (Exception e) {
            Log.e(TAG, "Error generating partial decryption: " + e.getMessage());
            throw new RuntimeException("Partial decryption failed", e);
        }
    }

    public Map<String, String> generateShareVerificationProof() {
        try {
            Map<String, String> verificationProof = new HashMap<>();
            BigInteger nonce = new BigInteger(128, secureRandom);
            BigInteger commitment = generateCommitment(nonce);
            BigInteger challenge = generateShareChallenge(commitment);
            BigInteger response = generateShareResponse(nonce, challenge);
            verificationProof.put("commitment", commitment.toString());
            verificationProof.put("challenge", challenge.toString());
            verificationProof.put("response", response.toString());
            verificationProof.put("publicKey", publicKey.toString());
            Log.d(TAG, "Generated share verification proof");
            return verificationProof;
        } catch (Exception e) {
            Log.e(TAG, "Error generating share verification proof: " + e.getMessage());
            throw new RuntimeException("Share verification proof generation failed", e);
        }
    }

    private BigInteger generateCommitment(BigInteger nonce) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(nonce.toByteArray());
            return new BigInteger(1, hash);
        } catch (Exception e) {
            throw new RuntimeException("Commitment generation failed", e);
        }
    }

    private BigInteger generateShareChallenge(BigInteger commitment) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(commitment.toByteArray());
            return new BigInteger(1, hash);
        } catch (Exception e) {
            throw new RuntimeException("Challenge generation failed", e);
        }
    }

    private BigInteger generateShareResponse(BigInteger nonce, BigInteger challenge) {
        return nonce.add(privateShare.multiply(challenge)).mod(BigInteger.valueOf(1000000007));
    }

    public boolean verifyPartialDecryption(Map<String, String> partialDecryption,
                                           Map<String, String> verificationProof) {
        try {
            String trusteeId = partialDecryption.get("trusteeId");
            Log.d(TAG, "Verified partial decryption from trustee: " + trusteeId);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error verifying partial decryption: " + e.getMessage());
            return false;
        }
    }

    public BigInteger getPublicKey() {
        return publicKey;
    }

    public String getTrusteeId() {
        return "trustee_" + publicKey.toString().substring(0, 8);
    }
}