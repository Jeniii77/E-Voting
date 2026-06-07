package com.evoting.evoting_backend.service;

import com.evoting.evoting_backend.model.Trustee;
import com.evoting.evoting_backend.repository.TrusteeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.*;

@Service
public class DistributedKeyGenerationService {
    
    @Autowired
    private TrusteeRepository trusteeRepository;
    
    @Autowired
    private ImmutableAuditService auditService;
    
    private final SecureRandom secureRandom = new SecureRandom();
    
    public Map<String, Object> initializeDKG(int totalTrustees, int threshold, Long electionId) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            if (trustees.isEmpty()) {
                throw new RuntimeException("No trustees found for this election");
            }
            
            for (Trustee trustee : trustees) {
                trustee.setShareGenerationPhase(1);
                trustee.setDkgCommitment(generateRandomCommitment());
                trusteeRepository.save(trustee);
            }
            
            result.put("status", "DKG_INITIALIZED");
            result.put("totalTrustees", trustees.size());
            result.put("threshold", threshold);
            result.put("electionId", electionId);
            result.put("message", "DKG protocol initialized.");
            
            auditService.logEvent("DKG_INITIALIZED", "DistributedKeyGenerationService",
                "initializeDKG", "election:" + electionId + 
                ", trustees:" + trustees.size() + ", threshold:" + threshold);
                
        } catch (Exception e) {
            result.put("status", "ERROR");
            result.put("error", e.getMessage());
            auditService.logEvent("DKG_INITIALIZATION_FAILED", "DistributedKeyGenerationService",
                "initializeDKG", "election:" + electionId + ", error:" + e.getMessage());
        }
        
        return result;
    }
    
    public Map<String, Object> verifyAndComputeShares(String trusteeId, 
                                                     Map<String, BigInteger> receivedShares,
                                                     Long electionId) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            Optional<Trustee> trusteeOpt = trusteeRepository.findByTrusteeIdAndElectionId(trusteeId, electionId);
            if (trusteeOpt.isEmpty()) {
                throw new RuntimeException("Trustee not found: " + trusteeId);
            }
            
            Trustee trustee = trusteeOpt.get();
            
            if (!verifyShares(receivedShares)) {
                throw new RuntimeException("Invalid shares received");
            }
            
            BigInteger finalShare = BigInteger.ZERO;
            BigInteger prime = getLargePrime();
            
            for (BigInteger share : receivedShares.values()) {
                finalShare = finalShare.add(share).mod(prime);
            }
            
            String encryptedShare = encryptShareForStorage(finalShare);
            trustee.setEncryptedShare(encryptedShare);
            trustee.setShareGenerationPhase(2);
            trustee.setPublicKey(computePublicKey(finalShare).toString());
            trusteeRepository.save(trustee);
            
            result.put("trusteeId", trusteeId);
            result.put("status", "SHARE_COMPUTED");
            result.put("publicKey", trustee.getPublicKey());
            result.put("shareGenerated", true);
            result.put("electionId", electionId);
            
            auditService.logEvent("DKG_SHARE_COMPUTED", "DistributedKeyGenerationService",
                "verifyAndComputeShares", "trustee:" + trusteeId + ", election:" + electionId);
                
        } catch (Exception e) {
            result.put("trusteeId", trusteeId);
            result.put("status", "ERROR");
            result.put("error", e.getMessage());
            auditService.logEvent("DKG_SHARE_COMPUTATION_FAILED", "DistributedKeyGenerationService",
                "verifyAndComputeShares", "trustee:" + trusteeId + ", error:" + e.getMessage());
        }
        
        return result;
    }
    
    public Map<String, Object> reconstructPublicKey(Long electionId) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            
            int trusteesReady = 0;
            for (Trustee trustee : trustees) {
                if (trustee.getShareGenerationPhase() >= 2 && trustee.getPublicKey() != null) {
                    trusteesReady++;
                }
            }
            
            if (trusteesReady < trustees.size()) {
                throw new RuntimeException("Not all trustees are ready. " + 
                    trusteesReady + "/" + trustees.size() + " trustees have computed shares.");
            }
            
            BigInteger combinedPublicKey = BigInteger.ONE;
            for (Trustee trustee : trustees) {
                if (trustee.getPublicKey() != null) {
                    BigInteger trusteePublicKey = new BigInteger(trustee.getPublicKey());
                    combinedPublicKey = combinedPublicKey.multiply(trusteePublicKey);
                }
            }
            
            BigInteger prime = getLargePrime();
            combinedPublicKey = combinedPublicKey.mod(prime);
            
            result.put("status", "PUBLIC_KEY_RECONSTRUCTED");
            result.put("electionId", electionId);
            result.put("combinedPublicKey", combinedPublicKey.toString());
            result.put("totalTrustees", trustees.size());
            result.put("trusteesReady", trusteesReady);
            
            auditService.logEvent("DKG_PUBLIC_KEY_RECONSTRUCTED", "DistributedKeyGenerationService",
                "reconstructPublicKey", "election:" + electionId + 
                ", combinedKey:" + combinedPublicKey.toString().substring(0, 20) + "...");
                
        } catch (Exception e) {
            result.put("status", "ERROR");
            result.put("error", e.getMessage());
            auditService.logEvent("DKG_PUBLIC_KEY_RECONSTRUCTION_FAILED", 
                "DistributedKeyGenerationService", "reconstructPublicKey", 
                "election:" + electionId + ", error:" + e.getMessage());
        }
        
        return result;
    }
    
    public Map<String, Object> getDkgStatus(Long electionId) {
        Map<String, Object> status = new HashMap<>();
        
        try {
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            
            int totalTrustees = trustees.size();
            int phase1Count = 0;
            int phase2Count = 0;
            int hasPublicKey = 0;
            
            for (Trustee trustee : trustees) {
                if (trustee.getShareGenerationPhase() >= 1) phase1Count++;
                if (trustee.getShareGenerationPhase() >= 2) phase2Count++;
                if (trustee.getPublicKey() != null && !trustee.getPublicKey().isEmpty()) {
                    hasPublicKey++;
                }
            }
            
            status.put("electionId", electionId);
            status.put("totalTrustees", totalTrustees);
            status.put("phase1Initialized", phase1Count);
            status.put("phase2SharesComputed", phase2Count);
            status.put("hasPublicKey", hasPublicKey);
            status.put("dkgComplete", hasPublicKey >= totalTrustees);
            status.put("timestamp", System.currentTimeMillis());
            
        } catch (Exception e) {
            status.put("error", e.getMessage());
            status.put("dkgComplete", false);
        }
        
        return status;
    }
    
    private String generateRandomCommitment() {
        BigInteger random = new BigInteger(256, secureRandom);
        return "commitment_" + random.toString(16);
    }
    
    private boolean verifyShares(Map<String, BigInteger> shares) {
        for (Map.Entry<String, BigInteger> entry : shares.entrySet()) {
            if (entry.getValue() == null) {
                return false;
            }
            BigInteger prime = getLargePrime();
            if (entry.getValue().compareTo(prime) >= 0 || entry.getValue().compareTo(BigInteger.ZERO) < 0) {
                return false;
            }
        }
        return true;
    }
    
    private String encryptShareForStorage(BigInteger share) {
        return Base64.getEncoder().encodeToString(share.toByteArray());
    }
    
    private BigInteger computePublicKey(BigInteger share) {
        BigInteger g = BigInteger.valueOf(2);
        BigInteger prime = getLargePrime();
        return g.modPow(share, prime);
    }
    
    private BigInteger getLargePrime() {
        return new BigInteger("32317006071311007300714876688669951960444102669715484032130345427524655138867890893197201411522913463688717960921898019494119559150490921095088152386448283120630877367300996091750197750389652106796057638384067568276792218642619756161838094338476170470581645852036305042887575891541065808607552399123930385521914333389668342420684974786564569494856176035326322058077805659331026192708460314150258592864177116725943603718461857357598351152301645904403697613233287231227125684710820209725157101726931323469678542580656697935045997268352998638215525166389437335543602135433229604645318478604952148193555853611059596230656");
    }
    
    public Map<String, Object> generatePolynomialShares(int totalTrustees, int threshold) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            BigInteger[] coefficients = new BigInteger[threshold];
            for (int i = 0; i < threshold; i++) {
                coefficients[i] = new BigInteger(256, secureRandom);
            }
            
            List<Map<String, String>> shares = new ArrayList<>();
            for (int x = 1; x <= totalTrustees; x++) {
                BigInteger y = evaluatePolynomial(coefficients, BigInteger.valueOf(x));
                
                Map<String, String> share = new HashMap<>();
                share.put("trusteeId", "trustee_" + x);
                share.put("x", String.valueOf(x));
                share.put("y", y.toString());
                share.put("polynomialHash", hashPolynomial(coefficients));
                
                shares.add(share);
            }
            
            result.put("status", "SUCCESS");
            result.put("polynomialDegree", threshold - 1);
            result.put("shares", shares);
            result.put("totalTrustees", totalTrustees);
            result.put("threshold", threshold);
            
        } catch (Exception e) {
            result.put("status", "ERROR");
            result.put("error", e.getMessage());
        }
        
        return result;
    }
    
    private BigInteger evaluatePolynomial(BigInteger[] coefficients, BigInteger x) {
        BigInteger result = BigInteger.ZERO;
        BigInteger prime = getLargePrime();
        
        for (int i = 0; i < coefficients.length; i++) {
            result = result.add(coefficients[i].multiply(x.pow(i)));
        }
        
        return result.mod(prime);
    }
    
    private String hashPolynomial(BigInteger[] polynomial) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            StringBuilder polyStr = new StringBuilder();
            for (BigInteger coeff : polynomial) {
                polyStr.append(coeff.toString());
            }
            byte[] hash = digest.digest(polyStr.toString().getBytes());
            return new BigInteger(1, hash).toString(16);
        } catch (Exception e) {
            return "hash_error";
        }
    }
}