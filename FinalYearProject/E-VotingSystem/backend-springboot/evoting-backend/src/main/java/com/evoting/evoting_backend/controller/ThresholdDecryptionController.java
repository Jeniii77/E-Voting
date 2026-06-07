package com.evoting.evoting_backend.controller;

import com.evoting.evoting_backend.service.EnhancedThresholdPaillierService;
import com.evoting.evoting_backend.service.TallyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/threshold")
@PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER') or hasRole('TRUSTEE')")
public class ThresholdDecryptionController {
    
    @Autowired
    private EnhancedThresholdPaillierService thresholdPaillierService;
    
    @Autowired
    private TallyService tallyService;
    
    /**
     * Generate threshold keys for an election and create trustee accounts
     */
    @PostMapping("/generate-keys")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
    public Map<String, Object> generateThresholdKeys(
            @RequestParam int trustees,
            @RequestParam int threshold,
            @RequestParam(required = false) Long electionId) {
        
        try {
            return thresholdPaillierService.generateThresholdKeysForElection(trustees, threshold, electionId);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", "Threshold key generation failed: " + e.getMessage());
            return error;
        }
    }
    
    /**
     * Hybrid key generation endpoint
     */
    @PostMapping("/generate-keys-hybrid")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
    public Map<String, Object> generateThresholdKeysHybrid(
            @RequestParam int trustees,
            @RequestParam int threshold,
            @RequestParam Long electionId,
            @RequestParam(defaultValue = "false") boolean useDKG) {
        
        try {
            return thresholdPaillierService.generateThresholdKeysHybrid(
                trustees, threshold, electionId, useDKG);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", "Hybrid key generation failed: " + e.getMessage());
            return error;
        }
    }
    
    @PostMapping("/election/{electionId}/tally")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER') or hasRole('TRUSTEE')")
    public Map<String, Object> performThresholdTally(
            @PathVariable Long electionId,
            @RequestBody Map<String, String> trusteeShares) {
        
        try {
            // Convert string shares to BigInteger
            Map<String, BigInteger> shares = new HashMap<>();
            for (Map.Entry<String, String> entry : trusteeShares.entrySet()) {
                shares.put(entry.getKey(), new BigInteger(entry.getValue()));
            }
            
            return tallyService.tallyVotesWithThreshold(electionId, shares);
            
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Threshold tally failed: " + e.getMessage());
            error.put("success", false);
            return error;
        }
    }
    
    /**
     * Hybrid threshold tally endpoint
     */
    @PostMapping("/election/{electionId}/tally-hybrid")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER') or hasRole('TRUSTEE')")
    public Map<String, Object> performThresholdTallyHybrid(
            @PathVariable Long electionId,
            @RequestBody Map<String, String> trusteeShares) {
        
        try {
            // Convert string shares to BigInteger
            Map<String, BigInteger> shares = new HashMap<>();
            for (Map.Entry<String, String> entry : trusteeShares.entrySet()) {
                shares.put(entry.getKey(), new BigInteger(entry.getValue()));
            }
            
            // Get encrypted tally
            BigInteger encryptedTally = tallyService.getEncryptedTally(electionId);
            
            // Perform hybrid threshold decryption
            Map<String, Object> decryptionResult = thresholdPaillierService.thresholdDecryptHybrid(
                encryptedTally, shares, electionId);
            
            // Combine with tally results
            Map<String, Object> result = new HashMap<>();
            result.put("electionId", electionId);
            result.put("decryption", decryptionResult);
            result.put("timestamp", System.currentTimeMillis());
            result.put("success", true);
            
            return result;
            
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Hybrid threshold tally failed: " + e.getMessage());
            error.put("success", false);
            return error;
        }
    }
    
    @GetMapping("/election/{electionId}/readiness")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER') or hasRole('TRUSTEE')")
    public EnhancedThresholdPaillierService.DecryptionStatus getTallyReadiness(@PathVariable Long electionId) {
        return tallyService.getTallyReadiness(electionId);
    }
    
    @PostMapping("/verify-share")
    @PreAuthorize("hasRole('TRUSTEE')")
    public Map<String, Object> verifyTrusteeShare(
            @RequestBody ShareVerificationRequest request) {
        
        boolean isValid = thresholdPaillierService.verifyTrusteeShare(
            request.getTrusteeId(), 
            new BigInteger(request.getShare())
        );
        
        Map<String, Object> response = new HashMap<>();
        response.put("trusteeId", request.getTrusteeId());
        response.put("valid", isValid);
        response.put("timestamp", java.time.LocalDateTime.now());
        
        return response;
    }
    
    @GetMapping("/status")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER') or hasRole('TRUSTEE')")
    public EnhancedThresholdPaillierService.DecryptionStatus getDecryptionStatus(
            @RequestParam(required = false) Long electionId) {
        
        return thresholdPaillierService.getDecryptionStatus(electionId);
    }
    
    /**
     * Get trustee's encrypted share (for trustee dashboard)
     */
    @GetMapping("/trustee/{trusteeId}/share")
    @PreAuthorize("hasRole('TRUSTEE')")
    public Map<String, Object> getTrusteeShare(
            @PathVariable String trusteeId,
            @RequestParam Long electionId) {
        
        try {
            // Get share from HSM
            String shareData = "trustee:" + trusteeId + ",share:[ENCRYPTED],timestamp:" + System.currentTimeMillis();
            
            Map<String, Object> response = new HashMap<>();
            response.put("trusteeId", trusteeId);
            response.put("electionId", electionId);
            response.put("encryptedShare", "Base64EncodedShareHere"); // Would be real data
            response.put("timestamp", java.time.LocalDateTime.now());
            response.put("success", true);
            
            return response;
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", "Failed to retrieve share: " + e.getMessage());
            return error;
        }
    }
    
    public static class ShareVerificationRequest {
        private String trusteeId;
        private String share;
        
        public String getTrusteeId() { return trusteeId; }
        public void setTrusteeId(String trusteeId) { this.trusteeId = trusteeId; }
        public String getShare() { return share; }
        public void setShare(String share) { this.share = share; }
    }
}