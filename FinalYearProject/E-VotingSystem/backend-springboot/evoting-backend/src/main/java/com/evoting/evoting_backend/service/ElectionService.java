package com.evoting.evoting_backend.service;

import com.evoting.evoting_backend.exception.ElectionException;
import com.evoting.evoting_backend.exception.ResourceNotFoundException;
import com.evoting.evoting_backend.model.Election;
import com.evoting.evoting_backend.model.ElectionState;
import com.evoting.evoting_backend.model.Trustee; // ✅ ADD THIS IMPORT
import com.evoting.evoting_backend.repository.ElectionRepository;
import com.evoting.evoting_backend.repository.TrusteeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

@Service
public class ElectionService {

    @Autowired
    private ElectionRepository electionRepository;
    
    @Autowired
    private EnhancedThresholdPaillierService thresholdPaillierService;
    
    @Autowired
    private TrusteeRepository trusteeRepository; // ✅ ADD THIS
    
    @Autowired
    private ImmutableAuditService auditService;

    public List<Election> getAllElections() {
        return electionRepository.findAll();
    }
    
    public Election createElection(Election election) {
        // Set initial state
        election.setState(ElectionState.CREATED);
        election.setCreatedAt(LocalDateTime.now());
        
        Election savedElection = electionRepository.save(election);
        
        // Audit the creation
        auditService.logEvent("ELECTION_CREATED", "ElectionService", 
            "createElection", "election:" + savedElection.getId() + 
            ", title:" + savedElection.getTitle());
            
        return savedElection;
    }

    public Election getElectionById(Long id) {
        return electionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found with id: " + id));
    }

    public Election openElection(Long id) {
        Election election = getElectionById(id);
        
        if (election.getState() != ElectionState.CREATED) {
            throw new ElectionException("Election must be in CREATED state to be opened. Current state: " + election.getState());
        }
        
        // Check if trustees are configured
        List<Trustee> trustees = trusteeRepository.findByElectionId(id); // ✅ FIXED: Now has Trustee import
        if (trustees.isEmpty()) {
            throw new ElectionException("Cannot open election without trustees. Please add trustees first.");
        }
        
        // Check if threshold is configured (at least one trustee has encrypted share)
        boolean thresholdConfigured = false;
        for (Trustee trustee : trustees) {
            if (trustee.getEncryptedShare() != null && !trustee.getEncryptedShare().isEmpty()) {
                thresholdConfigured = true;
                break;
            }
        }
        
        if (!thresholdConfigured) {
            throw new ElectionException("Threshold cryptography not configured. Please setup threshold for trustees.");
        }
        
        election.setState(ElectionState.OPEN);
        election.setOpenedAt(LocalDateTime.now());
        Election updatedElection = electionRepository.save(election);
        
        // Audit the opening
        auditService.logEvent("ELECTION_OPENED", "ElectionService",
            "openElection", "election:" + updatedElection.getId() +
            ", title:" + updatedElection.getTitle() +
            ", trustees:" + trustees.size());
            
        return updatedElection;
    }

    @Transactional
    public Election closeElection(Long id) {
        Election election = getElectionById(id);
        
        if (election.getState() != ElectionState.OPEN) {
            throw new ElectionException("Election must be in OPEN state to be closed. Current state: " + election.getState());
        }
        
        // ✅ UPDATED: Set to AWAITING_THRESHOLD instead of CLOSED
        election.setState(ElectionState.AWAITING_THRESHOLD);
        election.setClosedAt(LocalDateTime.now());
        Election updatedElection = electionRepository.save(election);
        
        // ✅ UPDATED: Check if trustees exist (do NOT auto-generate)
        List<Trustee> trustees = trusteeRepository.findByElectionId(id); // ✅ FIXED: Now has Trustee import
        if (trustees.isEmpty()) {
            auditService.logEvent("ELECTION_CLOSED_NO_TRUSTEES", "ElectionService",
                "closeElection", "election:" + id + 
                ", warning: No trustees configured - threshold decryption will fail");
        } else {
            int trusteesWithShares = 0;
            for (Trustee trustee : trustees) {
                if (trustee.getEncryptedShare() != null && !trustee.getEncryptedShare().isEmpty()) {
                    trusteesWithShares++;
                }
            }
            
            auditService.logEvent("ELECTION_CLOSED_AWAITING_THRESHOLD", "ElectionService",
                "closeElection", "election:" + id + 
                ", trustees:" + trustees.size() +
                ", trustees_with_shares:" + trusteesWithShares);
        }
        
        return updatedElection;
    }
    
    /**
     * ✅ UPDATED: Check threshold setup (but don't auto-generate)
     */
    private void checkThresholdSetupForElection(Long electionId) {
        try {
            // Check if trustees already exist for this election
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            
            if (trustees.isEmpty()) {
                auditService.logEvent("NO_TRUSTEES_CONFIGURED", "ElectionService",
                    "checkThresholdSetupForElection", "election:" + electionId + 
                    ", warning: No trustees found. Threshold decryption will fail.");
            } else {
                // Check if threshold is properly configured
                int trusteesWithShares = 0;
                for (Trustee trustee : trustees) {
                    if (trustee.getEncryptedShare() != null && !trustee.getEncryptedShare().isEmpty()) {
                        trusteesWithShares++;
                    }
                }
                
                auditService.logEvent("THRESHOLD_SETUP_CHECK", "ElectionService",
                    "checkThresholdSetupForElection", "election:" + electionId + 
                    ", total_trustees:" + trustees.size() +
                    ", trustees_with_shares:" + trusteesWithShares);
            }
        } catch (Exception e) {
            auditService.logEvent("THRESHOLD_CHECK_FAILED", "ElectionService",
                "checkThresholdSetupForElection", "election:" + electionId + 
                ", error:" + e.getMessage());
        }
    }
    
    /**
     * ✅ NEW: Publish results after threshold decryption
     */
    @Transactional
    public Election publishResults(Long electionId, String finalTally) {
        Election election = getElectionById(electionId);
        
        if (election.getState() != ElectionState.AWAITING_THRESHOLD) {
            throw new ElectionException("Election must be in AWAITING_THRESHOLD state to publish results");
        }
        
        election.setState(ElectionState.RESULTS_PUBLISHED);
        
        // Store final tally (could be JSON string of results)
        if (finalTally != null) {
            // You might want to add a field for results, using description for now
            election.setDescription("RESULTS: " + finalTally);
        }
        
        Election publishedElection = electionRepository.save(election);
        
        auditService.logEvent("RESULTS_PUBLISHED", "ElectionService",
            "publishResults", "election:" + electionId);
            
        return publishedElection;
    }

    public void deleteElection(Long id) {
        Election election = getElectionById(id);
        
        // Only allow deletion of elections in CREATED state
        if (election.getState() != ElectionState.CREATED) {
            throw new ElectionException("Only elections in CREATED state can be deleted. Current state: " + election.getState());
        }
        
        // Delete associated trustees first
        List<Trustee> trustees = trusteeRepository.findByElectionId(id);
        if (!trustees.isEmpty()) {
            trusteeRepository.deleteAll(trustees);
            auditService.logEvent("TRUSTEES_DELETED_WITH_ELECTION", "ElectionService",
                "deleteElection", "election:" + id + 
                ", trustees_deleted:" + trustees.size());
        }
        
        electionRepository.delete(election);
        
        // Audit the deletion
        auditService.logEvent("ELECTION_DELETED", "ElectionService",
            "deleteElection", "election:" + election.getId() +
            ", title:" + election.getTitle());
    }

    public List<Election> getActiveElections() {
        return electionRepository.findByState(ElectionState.OPEN);
    }

    public List<Election> getClosedElections() {
        // ✅ UPDATED: Include both CLOSED and AWAITING_THRESHOLD states
        return electionRepository.findByStateIn(
            List.of(ElectionState.CLOSED, ElectionState.AWAITING_THRESHOLD)
        );
    }
    
    /**
     * ✅ NEW: Get elections awaiting threshold decryption
     */
    public List<Election> getElectionsAwaitingThreshold() {
        return electionRepository.findByState(ElectionState.AWAITING_THRESHOLD);
    }
    
    /**
     * ✅ NEW: Get published results
     */
    public List<Election> getPublishedElections() {
        return electionRepository.findByState(ElectionState.RESULTS_PUBLISHED);
    }
    
    /**
     * ✅ NEW: Validate election can be opened
     */
    public Map<String, Object> validateElectionForOpening(Long electionId) {
        Map<String, Object> validation = new HashMap<>();
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        
        try {
            Election election = getElectionById(electionId);
            
            // Check election state
            if (election.getState() != ElectionState.CREATED) {
                errors.add("Election must be in CREATED state. Current state: " + election.getState());
            }
            
            // Check trustees
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            if (trustees.isEmpty()) {
                errors.add("No trustees configured");
            } else if (trustees.size() < 2) {
                warnings.add("Only " + trustees.size() + " trustee(s) configured. Recommended minimum is 3.");
            }
            
            // Check threshold setup
            boolean thresholdConfigured = false;
            for (Trustee trustee : trustees) {
                if (trustee.getEncryptedShare() != null && !trustee.getEncryptedShare().isEmpty()) {
                    thresholdConfigured = true;
                    break;
                }
            }
            
            if (!thresholdConfigured) {
                errors.add("Threshold cryptography not configured for trustees");
            }
            
            validation.put("electionId", electionId);
            validation.put("electionTitle", election.getTitle());
            validation.put("trusteesCount", trustees.size());
            validation.put("thresholdConfigured", thresholdConfigured);
            validation.put("errors", errors);
            validation.put("warnings", warnings);
            validation.put("canOpen", errors.isEmpty());
            
        } catch (Exception e) {
            validation.put("error", "Validation failed: " + e.getMessage());
            validation.put("canOpen", false);
        }
        
        return validation;
    }
}