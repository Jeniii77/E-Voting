package com.evoting.evoting_backend.service;

import com.evoting.evoting_backend.model.Election;
import com.evoting.evoting_backend.model.ElectionState;
import com.evoting.evoting_backend.repository.ElectionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ThresholdOrchestrationService {
    
    @Autowired
    private ElectionRepository electionRepository;
    
    @Autowired
    private EnhancedThresholdPaillierService thresholdPaillierService;
    
    @Autowired
    private TallyService tallyService;
    
    @Autowired
    private TrusteeService trusteeService;
    
    @Autowired
    private ElectionService electionService;
    
    @Autowired
    private ImmutableAuditService auditService;
    
    /**
     * Scheduled job to check elections awaiting threshold
     * Runs every 30 seconds
     */
    @Scheduled(fixedDelay = 30000)
    @Transactional
    public void checkElectionsAwaitingThreshold() {
        List<Election> pendingElections = electionRepository.findByState(ElectionState.AWAITING_THRESHOLD);
        
        for (Election election : pendingElections) {
            try {
                // Check if enough shares available
                EnhancedThresholdPaillierService.DecryptionStatus status = 
                    thresholdPaillierService.getDecryptionStatus(election.getId());
                
                if (status.isCanDecrypt()) {
                    // Auto-decrypt and publish results
                    Map<String, Object> result = tallyService.performAutoThresholdDecryption(election.getId());
                    
                    if (Boolean.TRUE.equals(result.get("success"))) {
                        auditService.logEvent("THRESHOLD_AUTO_COMPLETED", 
                            "ThresholdOrchestrationService", "checkElectionsAwaitingThreshold",
                            "election:" + election.getId() + ", auto:true");
                    }
                }
            } catch (Exception e) {
                // Don't stop other elections
                auditService.logEvent("THRESHOLD_CHECK_ERROR", 
                    "ThresholdOrchestrationService", "checkElectionsAwaitingThreshold",
                    "election:" + election.getId() + ", error:" + e.getMessage());
            }
        }
    }
    
    /**
     * Get detailed threshold status for an election
     */
    public Map<String, Object> getThresholdStatus(Long electionId) {
        Map<String, Object> status = new HashMap<>();
        
        try {
            Election election = electionService.getElectionById(electionId);
            status.put("electionId", electionId);
            status.put("title", election.getTitle());
            status.put("state", election.getState().toString());
            
            // Get threshold readiness
            EnhancedThresholdPaillierService.DecryptionStatus decryptionStatus = 
                thresholdPaillierService.getDecryptionStatus(electionId);
            
            status.put("totalTrustees", decryptionStatus.getTotalTrustees());
            status.put("requiredThreshold", decryptionStatus.getRequiredThreshold());
            status.put("availableShares", decryptionStatus.getAvailableShares());
            status.put("canDecrypt", decryptionStatus.isCanDecrypt());
            
            // Get trustee details
            Map<String, Object> trusteeStatus = trusteeService.getThresholdReadiness(electionId);
            status.putAll(trusteeStatus);
            
            status.put("success", true);
            
        } catch (Exception e) {
            status.put("success", false);
            status.put("error", e.getMessage());
        }
        
        return status;
    }
    
    /**
     * Manual trigger for threshold decryption
     */
    @Transactional
public Map<String, Object> triggerThresholdDecryption(Long electionId) {
    Map<String, Object> result = new HashMap<>();
    
    try {
        // ✅ ADD NULL CHECK HERE:
        if (electionId == null) {
            result.put("success", false);
            result.put("message", "Invalid election ID (null)");
            return result;
        }
        
        System.out.println("=== DEBUG TRIGGER DECRYPTION ===");
        System.out.println("Election ID: " + electionId);
        
        // Check election state
        Election election = electionService.getElectionById(electionId);
        
        if (election == null) {
            result.put("success", false);
            result.put("message", "Election not found with ID: " + electionId);
            return result;
        }
        
        System.out.println("Election found: " + election.getTitle() + ", State: " + election.getState());
        
        if (election.getState() != ElectionState.AWAITING_THRESHOLD) {
            result.put("success", false);
            result.put("message", "Election not in AWAITING_THRESHOLD state. Current state: " + election.getState());
            return result;
        }
        
        // Attempt auto-decryption
        Map<String, Object> decryptionResult = tallyService.performAutoThresholdDecryption(electionId);
        
        result.putAll(decryptionResult);
        result.put("electionId", electionId);
        result.put("triggeredAt", java.time.LocalDateTime.now());
        
        System.out.println("Decryption result: " + decryptionResult);
        
        auditService.logEvent("THRESHOLD_MANUALLY_TRIGGERED", 
            "ThresholdOrchestrationService", "triggerThresholdDecryption",
            "election:" + electionId + ", result:" + decryptionResult.get("success"));
        
    } catch (Exception e) {
        System.out.println("ERROR in triggerThresholdDecryption: " + e.getMessage());
        e.printStackTrace();
        
        result.put("success", false);
        result.put("error", "Trigger failed: " + e.getMessage());
        
        auditService.logEvent("THRESHOLD_TRIGGER_FAILED", 
            "ThresholdOrchestrationService", "triggerThresholdDecryption",
            "election:" + electionId + ", error:" + e.getMessage());
    }
    
    return result;
}
    
    /**
     * Check if decryption can be triggered
     */
    public boolean canTriggerDecryption(Long electionId) {
        try {
            EnhancedThresholdPaillierService.DecryptionStatus status = 
                thresholdPaillierService.getDecryptionStatus(electionId);
            return status.isCanDecrypt();
        } catch (Exception e) {
            return false;
        }
    }
}