package com.evoting.evoting_backend.controller;

import com.evoting.evoting_backend.dto.ApiResponse;
import com.evoting.evoting_backend.model.Trustee;
import com.evoting.evoting_backend.service.TrusteeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/trustee")
@PreAuthorize("hasRole('TRUSTEE')")
public class TrusteeController {
    
    @Autowired
    private TrusteeService trusteeService;
    
    @GetMapping("/my-share")
    public ApiResponse getMyShare(@RequestParam Long electionId) {
        try {
            // Returns the trustee's encrypted share for a specific election
            String share = trusteeService.getTrusteeShare(electionId);
            return new ApiResponse(true, "Share retrieved", Map.of("encryptedShare", share));
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to retrieve share: " + e.getMessage());
        }
    }
    
    @PostMapping("/provide-share")
    public ApiResponse provideShare(@RequestBody Map<String, String> request) {
        try {
            // Trustee provides their decrypted share for threshold decryption
            Long electionId = Long.parseLong(request.get("electionId"));
            String decryptedShare = request.get("decryptedShare");
            
            boolean success = trusteeService.provideShare(electionId, decryptedShare);
            if (success) {
                return new ApiResponse(true, "Share provided successfully. Waiting for other trustees.");
            } else {
                return new ApiResponse(false, "Failed to provide share");
            }
        } catch (NumberFormatException e) {
            return new ApiResponse(false, "Invalid election ID format");
        } catch (Exception e) {
            return new ApiResponse(false, "Error providing share: " + e.getMessage());
        }
    }
    
    @GetMapping("/elections")
    public ApiResponse getMyElections() {
        try {
            // Returns elections this trustee is assigned to
            return new ApiResponse(true, "Elections retrieved", 
                trusteeService.getTrusteeElections());
        } catch (Exception e) {
            return new ApiResponse(false, "Failed to retrieve elections: " + e.getMessage());
        }
    }
    
    // ✅ NEW: Simple share verification endpoint
    @PostMapping("/verify-share-simple")
    public ApiResponse verifyShareSimple(@RequestBody Map<String, String> request) {
        try {
            Long electionId = Long.parseLong(request.get("electionId"));
            String share = request.get("share");
            
            // Basic validation - just check if it's a valid number
            try {
                java.math.BigInteger shareValue = new java.math.BigInteger(share);
                return new ApiResponse(true, "Share format is valid");
            } catch (NumberFormatException e) {
                return new ApiResponse(false, "Invalid share format. Must be a valid number.");
            }
        } catch (Exception e) {
            return new ApiResponse(false, "Verification failed: " + e.getMessage());
        }
    }

    // In TrusteeController.java - ADD THIS ENDPOINT
@GetMapping("/encrypted-share")
public ApiResponse getEncryptedShare(@RequestParam Long electionId) {
    try {
        // Returns the encrypted share that trustee needs to decrypt locally
        Map<String, Object> shareData = trusteeService.getEncryptedShareForTrustee(electionId);
        return new ApiResponse(true, "Encrypted share retrieved", shareData);
    } catch (Exception e) {
        return new ApiResponse(false, "Failed to retrieve encrypted share: " + e.getMessage());
    }
}
}