package com.example.evotingsystem.utils;

import android.util.Log;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

public class MerkleProofVerifier {
    private static final String TAG = "MerkleProofVerifier";

    public static class MerkleProof {
        public String leafHash;
        public List<String> proofHashes;
        public String rootHash;
        public List<Boolean> proofDirections; // true = left, false = right

        public MerkleProof(String leafHash, List<String> proofHashes, String rootHash, List<Boolean> proofDirections) {
            this.leafHash = leafHash;
            this.proofHashes = proofHashes;
            this.rootHash = rootHash;
            this.proofDirections = proofDirections;
        }
    }

    public static boolean verifyMerkleProof(MerkleProof proof) {
        try {
            String computedHash = proof.leafHash;

            for (int i = 0; i < proof.proofHashes.size(); i++) {
                String proofHash = proof.proofHashes.get(i);
                boolean isLeft = proof.proofDirections.get(i);

                if (isLeft) {
                    computedHash = computeHash(proofHash + computedHash);
                } else {
                    computedHash = computeHash(computedHash + proofHash);
                }
            }

            boolean isValid = computedHash.equals(proof.rootHash);
            Log.d(TAG, "Merkle proof verification: " + isValid);
            return isValid;

        } catch (Exception e) {
            Log.e(TAG, "Error verifying Merkle proof: " + e.getMessage());
            return false;
        }
    }

    public static MerkleProof generateSampleProof(String voteTrackingCode) {
        try {
            // Generate a sample Merkle proof for demonstration
            String leafHash = computeHash(voteTrackingCode);

            List<String> proofHashes = new ArrayList<>();
            proofHashes.add(computeHash("sibling1"));
            proofHashes.add(computeHash("sibling2"));
            proofHashes.add(computeHash("sibling3"));

            List<Boolean> proofDirections = new ArrayList<>();
            proofDirections.add(true);  // left
            proofDirections.add(false); // right
            proofDirections.add(true);  // left

            // Compute root hash
            String rootHash = computeMerkleRoot(leafHash, proofHashes, proofDirections);

            return new MerkleProof(leafHash, proofHashes, rootHash, proofDirections);

        } catch (Exception e) {
            Log.e(TAG, "Error generating sample Merkle proof: " + e.getMessage());
            throw new RuntimeException("Merkle proof generation failed", e);
        }
    }

    private static String computeMerkleRoot(String leafHash, List<String> proofHashes, List<Boolean> proofDirections) {
        try {
            String currentHash = leafHash;

            for (int i = 0; i < proofHashes.size(); i++) {
                String proofHash = proofHashes.get(i);
                boolean isLeft = proofDirections.get(i);

                if (isLeft) {
                    currentHash = computeHash(proofHash + currentHash);
                } else {
                    currentHash = computeHash(currentHash + proofHash);
                }
            }

            return currentHash;

        } catch (Exception e) {
            throw new RuntimeException("Merkle root computation failed", e);
        }
    }

    private static String computeHash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes());

            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }

            return hexString.toString();

        } catch (Exception e) {
            throw new RuntimeException("Hash computation failed", e);
        }
    }
}