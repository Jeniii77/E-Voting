package com.evoting.evoting_backend.controller;

import com.evoting.evoting_backend.dto.ApiResponse;
import com.evoting.evoting_backend.dto.TrusteeCreateRequest;
import com.evoting.evoting_backend.dto.TrusteeResponse;
import com.evoting.evoting_backend.service.TrusteeService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trustee-management")
@PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
public class TrusteeManagementController {
    
    @Autowired
    private TrusteeService trusteeService;
    
    /**
     * ✅ Create trustee manually (for election officers)
     */
    @PostMapping("/create")
    public ApiResponse<TrusteeResponse> createTrustee(@Valid @RequestBody TrusteeCreateRequest request) {
        try {
            TrusteeResponse trustee = trusteeService.createManualTrustee(request);
            return new ApiResponse<>(true, "Trustee created successfully", trustee);
        } catch (Exception e) {
            e.printStackTrace(); // Add this for debugging
            return new ApiResponse<>(false, "Failed to create trustee: " + e.getMessage());
        }
    }
    
    /**
     * ✅ Alternative: Create trustee with Map (for Android compatibility)
     */
    @PostMapping("/create-map")
    public ApiResponse<Map<String, Object>> createTrusteeMap(@RequestBody Map<String, Object> request) {
        try {
            // Convert Map to TrusteeCreateRequest
            TrusteeCreateRequest trusteeRequest = new TrusteeCreateRequest();
            trusteeRequest.setName((String) request.get("name"));
            trusteeRequest.setUsername((String) request.get("username"));
            trusteeRequest.setPassword((String) request.get("password"));
            trusteeRequest.setEmail((String) request.get("email"));
            
            Object electionIdObj = request.get("electionId");
            if (electionIdObj != null) {
                if (electionIdObj instanceof Integer) {
                    trusteeRequest.setElectionId(((Integer) electionIdObj).longValue());
                } else if (electionIdObj instanceof Long) {
                    trusteeRequest.setElectionId((Long) electionIdObj);
                } else {
                    trusteeRequest.setElectionId(Long.parseLong(electionIdObj.toString()));
                }
            }
            
            TrusteeResponse trustee = trusteeService.createManualTrustee(trusteeRequest);
            
            // Convert to Map for Android
            Map<String, Object> response = new java.util.HashMap<>();
            response.put("id", trustee.getId());
            response.put("trusteeId", trustee.getTrusteeId());
            response.put("username", trustee.getUsername());
            response.put("name", trustee.getName());
            response.put("email", trustee.getEmail());
            response.put("electionId", trustee.getElectionId());
            response.put("shareProvided", trustee.isShareProvided());
            response.put("status", trustee.getStatus());
            
            return new ApiResponse<>(true, "Trustee created successfully", response);
            
        } catch (Exception e) {
            e.printStackTrace();
            return new ApiResponse<>(false, "Failed to create trustee: " + e.getMessage());
        }
    }
    
    /**
     * ✅ Get all trustees for an election
     */
    @GetMapping("/election/{electionId}")
    public ApiResponse<List<TrusteeResponse>> getTrusteesByElection(@PathVariable Long electionId) {
        try {
            List<TrusteeResponse> trustees = trusteeService.getTrusteesByElection(electionId);
            return new ApiResponse<>(true, "Trustees retrieved successfully", trustees);
        } catch (Exception e) {
            return new ApiResponse<>(false, "Failed to retrieve trustees: " + e.getMessage());
        }
    }
    
    /**
     * ✅ Alternative: Get trustees as Map (for Android)
     */
    @GetMapping("/election/{electionId}/map")
public ApiResponse<List<Map<String, Object>>> getTrusteesByElectionMap(@PathVariable Long electionId) {
    try {
        List<TrusteeResponse> trustees = trusteeService.getTrusteesByElection(electionId);
        List<Map<String, Object>> trusteeMaps = new java.util.ArrayList<>();
        
        for (TrusteeResponse trustee : trustees) {
            Map<String, Object> trusteeMap = new java.util.HashMap<>();
            // ✅ FIXED: Use Long instead of Double
            trusteeMap.put("id", trustee.getId()); // This should be Long
            trusteeMap.put("trusteeId", trustee.getTrusteeId());
            trusteeMap.put("username", trustee.getUsername());
            trusteeMap.put("name", trustee.getName());
            trusteeMap.put("email", trustee.getEmail());
            trusteeMap.put("electionId", trustee.getElectionId());
            trusteeMap.put("electionTitle", trustee.getElectionTitle());
            trusteeMap.put("shareProvided", trustee.isShareProvided());
            trusteeMap.put("status", trustee.getStatus());
            trusteeMaps.add(trusteeMap);
        }
        
        return new ApiResponse<>(true, "Trustees retrieved successfully", trusteeMaps);
    } catch (Exception e) {
        return new ApiResponse<>(false, "Failed to retrieve trustees: " + e.getMessage());
    }
}
    
    /**
     * ✅ Update trustee details
     */
    @PutMapping("/{trusteeId}")
    public ApiResponse<TrusteeResponse> updateTrustee(
            @PathVariable Long trusteeId,
            @Valid @RequestBody TrusteeCreateRequest request) {
        try {
            TrusteeResponse updatedTrustee = trusteeService.updateTrustee(trusteeId, request);
            return new ApiResponse<>(true, "Trustee updated successfully", updatedTrustee);
        } catch (Exception e) {
            return new ApiResponse<>(false, "Failed to update trustee: " + e.getMessage());
        }
    }
    
    /**
     * ✅ Delete trustee
     */
    @DeleteMapping("/{trusteeId}")
    public ApiResponse<Void> deleteTrustee(@PathVariable Long trusteeId) {
        try {
            boolean deleted = trusteeService.deleteTrustee(trusteeId);
            if (deleted) {
                return new ApiResponse<>(true, "Trustee deleted successfully");
            } else {
                return new ApiResponse<>(false, "Failed to delete trustee");
            }
        } catch (Exception e) {
            return new ApiResponse<>(false, "Failed to delete trustee: " + e.getMessage());
        }
    }
    
    /**
     * ✅ Setup threshold for manually created trustees
     */
    @PostMapping("/election/{electionId}/setup-threshold")
    public ApiResponse<Map<String, Object>> setupThreshold(
            @PathVariable Long electionId,
            @RequestParam int threshold) {
        try {
            Map<String, Object> result = trusteeService.setupThresholdForElection(electionId, threshold);
            return new ApiResponse<>(true, "Threshold setup completed", result);
        } catch (Exception e) {
            return new ApiResponse<>(false, "Failed to setup threshold: " + e.getMessage());
        }
    }
    
    /**
     * ✅ Get threshold readiness for election
     */
    @GetMapping("/election/{electionId}/threshold-readiness")
    @PreAuthorize("hasAnyRole('ADMIN', 'ELECTION_OFFICER', 'TRUSTEE')")
    public ApiResponse<Map<String, Object>> getThresholdReadiness(@PathVariable Long electionId) {
        try {
            Map<String, Object> status = trusteeService.getThresholdReadiness(electionId);
            return new ApiResponse<>(true, "Threshold readiness status", status);
        } catch (Exception e) {
            return new ApiResponse<>(false, "Failed to get threshold readiness: " + e.getMessage());
        }
    }
}