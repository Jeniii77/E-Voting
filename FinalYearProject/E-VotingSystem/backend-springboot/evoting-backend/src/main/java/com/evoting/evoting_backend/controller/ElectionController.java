package com.evoting.evoting_backend.controller;

import com.evoting.evoting_backend.dto.ApiResponse;
import com.evoting.evoting_backend.model.Election;
import com.evoting.evoting_backend.model.ElectionState;
import com.evoting.evoting_backend.service.ElectionService;
import com.evoting.evoting_backend.service.TallyService;
import com.evoting.evoting_backend.service.ThresholdOrchestrationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
// Add these imports at the TOP of ElectionController.java:
import java.util.HashMap;
import com.evoting.evoting_backend.repository.ElectionRepository; // Add this

@RestController
@RequestMapping("/api/elections")
public class ElectionController {

    @Autowired
    private ElectionService electionService;

    @Autowired
    private TallyService tallyService;
    
    @Autowired
    private ThresholdOrchestrationService thresholdOrchestrationService;

      // ✅ ADD THIS LINE:
    @Autowired
    private ElectionRepository electionRepository; // Add this injection

    /**
     * ✅ EXISTING ENDPOINT - Get all elections
     */
    @GetMapping
    public ApiResponse getAllElections() {
        try {
            List<Election> elections = electionService.getAllElections();
            return new ApiResponse(true, "Elections retrieved successfully", elections);
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to retrieve elections: " + e.getMessage());
        }
    }

    /**
     * ✅ EXISTING ENDPOINT - Create election
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
    public ApiResponse createElection(@RequestBody Election election) {
        try {
            Election createdElection = electionService.createElection(election);
            return new ApiResponse(true, "Election created successfully", createdElection);
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to create election: " + e.getMessage());
        }
    }

    /**
     * ✅ EXISTING ENDPOINT - Open election
     */
    @PostMapping("/{id}/open")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
    public ApiResponse openElection(@PathVariable Long id) {
        try {
            Election election = electionService.openElection(id);
            return new ApiResponse(true, "Election opened successfully", election);
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to open election: " + e.getMessage());
        }
    }

/**
 * ✅ UPDATED ENDPOINT - Close election (now triggers threshold)
 */
@PostMapping("/{id}/close")
@PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
public ApiResponse closeElection(@PathVariable Long id) {
    try {
        // ✅ UPDATED: Close election (now goes to AWAITING_THRESHOLD state)
        Election election = electionService.closeElection(id);
        
        return new ApiResponse(true, 
            "Election closed successfully. Waiting for threshold decryption (3 out of 5 trustees needed).", 
            election);
        
    } catch (Exception e) {
        return new ApiResponse(false, "Failed to close election: " + e.getMessage());
    }
}
    
    /**
     * ✅ NEW: Get threshold status for election
     */
    @GetMapping("/{id}/threshold-status")
    @PreAuthorize("hasAnyRole('ADMIN', 'ELECTION_OFFICER', 'TRUSTEE')")
    public ApiResponse getThresholdStatus(@PathVariable Long id) {
        try {
            Map<String, Object> status = thresholdOrchestrationService.getThresholdStatus(id);
            return new ApiResponse(true, "Threshold status retrieved", status);
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to get threshold status: " + e.getMessage());
        }
    }
    
    /**
     * ✅ NEW: Manually trigger threshold decryption (for admin)
     */
    @PostMapping("/{id}/trigger-threshold")
    @PreAuthorize("hasRole('ELECTU')")
    public ApiResponse triggerThresholdDecryption(@PathVariable Long id) {
        try {
            Map<String, Object> result = thresholdOrchestrationService.triggerThresholdDecryption(id);
            return new ApiResponse(true, "Threshold decryption triggered", result);
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to trigger threshold: " + e.getMessage());
        }
    }
    
    /**
     * ✅ NEW: Get elections awaiting threshold
     */
    @GetMapping("/awaiting-threshold")
    @PreAuthorize("hasAnyRole('ADMIN', 'ELECTION_OFFICER')")
    public ApiResponse getElectionsAwaitingThreshold() {
        try {
            List<Election> elections = electionService.getElectionsAwaitingThreshold();
            return new ApiResponse(true, "Elections awaiting threshold retrieved", elections);
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to retrieve elections: " + e.getMessage());
        }
    }
    
    /**
     * ✅ NEW: Get published results
     */
    @GetMapping("/published-results")
    public ApiResponse getPublishedResults() {
        try {
            List<Election> elections = electionService.getPublishedElections();
            return new ApiResponse(true, "Published results retrieved", elections);
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to retrieve results: " + e.getMessage());
        }
    }

    /**
     * ✅ EXISTING ENDPOINT - Get election by ID
     */
    @GetMapping("/{id}")
    public ApiResponse getElectionById(@PathVariable Long id) {
        try {
            Election election = electionService.getElectionById(id);
            return new ApiResponse(true, "Election retrieved successfully", election);
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to retrieve election: " + e.getMessage());
        }
    }

    /**
     * ✅ EXISTING ENDPOINT - Delete election
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasanyRole('ADMIN')")
    public ApiResponse deleteElection(@PathVariable Long id) {
        try {
            electionService.deleteElection(id);
            return new ApiResponse(true, "Election deleted successfully");
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to delete election: " + e.getMessage());
        }
    }
    
    /**
     * ✅ EXISTING ENDPOINT - Get tally results (now respects threshold)
     */
    @GetMapping("/{id}/tally")
    public ApiResponse getTallyResults(@PathVariable Long id) {
        try {
            Election election = electionService.getElectionById(id);
            
            // Check if results are published
            if (election.getState() != ElectionState.RESULTS_PUBLISHED) {
                return new ApiResponse(false, 
                    "Results not available yet. Election status: " + election.getState() + 
                    ". Need threshold decryption.");
            }
            
            // If results are published, show them
            // For now, we'll return simple tally
            Map<String, Integer> results = tallyService.simpleTallyVotes(id);
            return new ApiResponse(true, "Election results", results);
            
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to get tally: " + e.getMessage());
        }
    }

   /**
 * ✅ FINAL: Manual publish results (for testing)
 */
@PostMapping("/{id}/publish-manual")
@PreAuthorize("hasanyRole('ADMIN') or hasRole('ELECTION_OFFICER')")
public ApiResponse publishResultsManually(@PathVariable Long id) {
    try {
        System.out.println("=== MANUAL PUBLISH REQUEST ===");
        
        Election election = electionService.getElectionById(id);
        
        if (election.getState() != ElectionState.AWAITING_THRESHOLD) {
            return new ApiResponse(false, 
                "Election must be in AWAITING_THRESHOLD state. Current: " + election.getState());
        }
        
        // Get actual tally
        Map<String, Integer> results = tallyService.simpleTallyVotes(id);
        
        // Create results string
        String resultsStr = "MANUAL_PUBLISH: " + results.toString();
        
        // Update election state
        election.setState(ElectionState.RESULTS_PUBLISHED);
        electionRepository.save(election); // Now this will work
        
        Map<String, Object> response = new HashMap<>();
        response.put("electionId", id);
        response.put("title", election.getTitle());
        response.put("results", results);
        response.put("state", ElectionState.RESULTS_PUBLISHED);
        response.put("publishedAt", java.time.LocalDateTime.now());
        
        System.out.println("✅ MANUAL PUBLISH SUCCESS: " + results);
        
        return new ApiResponse(true, "Results published manually", response);
        
    } catch (Exception e) {
        System.out.println("❌ MANUAL PUBLISH ERROR: " + e.getMessage());
        return new ApiResponse(false, "Manual publish failed: " + e.getMessage());
    }
}
}