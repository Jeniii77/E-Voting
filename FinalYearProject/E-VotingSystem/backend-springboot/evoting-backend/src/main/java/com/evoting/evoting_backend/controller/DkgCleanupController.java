package com.evoting.evoting_backend.controller;

import com.evoting.evoting_backend.dto.ApiResponse;
import com.evoting.evoting_backend.model.Trustee;
import com.evoting.evoting_backend.repository.TrusteeRepository;
import com.evoting.evoting_backend.service.HSMService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/officer/dkg-cleanup")
@PreAuthorize("hasRole('ELECTION_OFFICER')") // ✅ Changed to ELECTION_OFFICER
public class DkgCleanupController {
    
    @Autowired
    private TrusteeRepository trusteeRepository;
    
    @Autowired
    private HSMService hsmService;
    
    /**
     * Check if election has DKG issues (for election officers)
     */
    @GetMapping("/election/{electionId}/check")
    public ApiResponse<Map<String, Object>> checkDkgIssues(@PathVariable Long electionId) {
        try {
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            
            Map<String, Object> result = new HashMap<>();
            result.put("electionId", electionId);
            result.put("totalTrustees", trustees.size());
            
            int dkgTrustees = 0;
            int corruptedShares = 0;
            
            for (Trustee trustee : trustees) {
                if (trustee.getDkgCommitment() != null && !trustee.getDkgCommitment().isEmpty()) {
                    dkgTrustees++;
                }
                
                // Check if share looks corrupted (contains spaces or pipe)
                if (trustee.getEncryptedShare() != null) {
                    String share = trustee.getEncryptedShare();
                    if (share.contains(" ") || share.contains("|")) {
                        corruptedShares++;
                    }
                }
            }
            
            result.put("dkgTrustees", dkgTrustees);
            result.put("corruptedShares", corruptedShares);
            result.put("hasDkgIssue", dkgTrustees > 0 || corruptedShares > 0);
            
            return new ApiResponse<>(true, "DKG check completed", result);
            
        } catch (Exception e) {
            return new ApiResponse<>(false, "Failed to check DKG: " + e.getMessage());
        }
    }
    
    /**
     * Clean DKG data from election (for election officers)
     */
    @PostMapping("/election/{electionId}/clean")
    @Transactional
    public ApiResponse<Map<String, Object>> cleanDkgData(@PathVariable Long electionId) {
        try {
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            
            int cleaned = 0;
            int sharesRegenerated = 0;
            
            SecureRandom secureRandom = new SecureRandom();
            
            for (Trustee trustee : trustees) {
                boolean modified = false;
                
                // Clear DKG data
                if (trustee.getDkgCommitment() != null) {
                    trustee.setDkgCommitment(null);
                    modified = true;
                }
                
                if (trustee.getPublicKey() != null) {
                    trustee.setPublicKey(null);
                    modified = true;
                }
                
                if (trustee.getShareGenerationPhase() > 0) {
                    trustee.setShareGenerationPhase(0);
                    modified = true;
                }
                
                // Regenerate corrupted shares
                if (trustee.getEncryptedShare() != null) {
                    String share = trustee.getEncryptedShare();
                    if (share.contains(" ") || share.contains("|")) {
                        // Generate new random share
                        BigInteger newShare = new BigInteger(256, secureRandom);
                        String newEncryptedShare = Base64.getEncoder().encodeToString(newShare.toByteArray());
                        trustee.setEncryptedShare(newEncryptedShare);
                        
                        // Store in HSM
                        String shareData = "trustee:" + trustee.getTrusteeId() + 
                                         ",share:" + newShare.toString() + 
                                         ",election:" + electionId + 
                                         ",timestamp:" + System.currentTimeMillis();
                        hsmService.storeSensitiveData("paillier_share_" + trustee.getTrusteeId(), shareData);
                        
                        sharesRegenerated++;
                        modified = true;
                    }
                }
                
                if (modified) {
                    trusteeRepository.save(trustee);
                    cleaned++;
                }
            }
            
            Map<String, Object> result = new HashMap<>();
            result.put("electionId", electionId);
            result.put("trusteesCleaned", cleaned);
            result.put("sharesRegenerated", sharesRegenerated);
            result.put("totalTrustees", trustees.size());
            result.put("message", "DKG data cleaned. " + sharesRegenerated + " shares regenerated. " +
                                 "Trustees should logout and login again to get new shares.");
            
            return new ApiResponse<>(true, "DKG cleanup successful", result);
            
        } catch (Exception e) {
            return new ApiResponse<>(false, "Failed to clean DKG: " + e.getMessage());
        }
    }
    
    /**
     * Quick fix for corrupted shares (for election officers)
     */
    @PostMapping("/election/{electionId}/clean-shares")
    @Transactional
    public ApiResponse<Map<String, Object>> cleanSharesOnly(@PathVariable Long electionId) {
        try {
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            
            int cleanedShares = 0;
            
            for (Trustee trustee : trustees) {
                if (trustee.getEncryptedShare() != null) {
                    String share = trustee.getEncryptedShare();
                    
                    // If share contains spaces or pipe, clean it
                    if (share.contains(" ") || share.contains("|")) {
                        // Take only the first number (before space or pipe)
                        String[] parts = share.split("[\\s|]");
                        if (parts.length > 0) {
                            String cleanShare = parts[0];
                            
                            // Try to parse as BigInteger to validate
                            try {
                                new BigInteger(cleanShare);
                                trustee.setEncryptedShare(cleanShare);
                                trusteeRepository.save(trustee);
                                cleanedShares++;
                                
                                // Update HSM
                                String shareData = "trustee:" + trustee.getTrusteeId() + 
                                                 ",share:" + cleanShare + 
                                                 ",election:" + electionId + 
                                                 ",timestamp:" + System.currentTimeMillis();
                                hsmService.storeSensitiveData("paillier_share_" + trustee.getTrusteeId(), shareData);
                                
                            } catch (NumberFormatException e) {
                                // If still invalid, generate new random share
                                SecureRandom secureRandom = new SecureRandom();
                                BigInteger newShare = new BigInteger(256, secureRandom);
                                trustee.setEncryptedShare(newShare.toString());
                                trusteeRepository.save(trustee);
                                cleanedShares++;
                                
                                // Update HSM
                                String shareData = "trustee:" + trustee.getTrusteeId() + 
                                                 ",share:" + newShare.toString() + 
                                                 ",election:" + electionId + 
                                                 ",timestamp:" + System.currentTimeMillis();
                                hsmService.storeSensitiveData("paillier_share_" + trustee.getTrusteeId(), shareData);
                            }
                        }
                    }
                }
            }
            
            Map<String, Object> result = new HashMap<>();
            result.put("electionId", electionId);
            result.put("sharesCleaned", cleanedShares);
            result.put("totalTrustees", trustees.size());
            result.put("message", cleanedShares + " shares cleaned/fixed. " +
                                 "Trustees can now submit shares.");
            
            return new ApiResponse<>(true, "Shares cleaned successfully", result);
            
        } catch (Exception e) {
            return new ApiResponse<>(false, "Failed to clean shares: " + e.getMessage());
        }
    }
}