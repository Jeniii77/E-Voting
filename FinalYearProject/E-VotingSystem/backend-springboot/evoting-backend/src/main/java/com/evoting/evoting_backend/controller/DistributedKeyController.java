package com.evoting.evoting_backend.controller;

import com.evoting.evoting_backend.service.DistributedKeyGenerationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/dkg")
@PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER') or hasRole('TRUSTEE')")
public class DistributedKeyController {
    
    @Autowired
    private DistributedKeyGenerationService dkgService;
    
    @PostMapping("/election/{electionId}/initialize")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
    public Map<String, Object> initializeDKG(
            @PathVariable Long electionId,
            @RequestParam(defaultValue = "5") int trustees,
            @RequestParam(defaultValue = "3") int threshold) {
        
        return dkgService.initializeDKG(trustees, threshold, electionId);
    }
    
    @PostMapping("/trustee/{trusteeId}/submit-shares")
    @PreAuthorize("hasRole('TRUSTEE')")
    public Map<String, Object> submitDkgShares(
            @PathVariable String trusteeId,
            @RequestBody Map<String, Object> request) {
        
        Long electionId = Long.parseLong(request.get("electionId").toString());
        @SuppressWarnings("unchecked")
        Map<String, String> receivedShares = (Map<String, String>) request.get("receivedShares");
        
        Map<String, BigInteger> shares = new HashMap<>();
        for (Map.Entry<String, String> entry : receivedShares.entrySet()) {
            shares.put(entry.getKey(), new BigInteger(entry.getValue()));
        }
        
        return dkgService.verifyAndComputeShares(trusteeId, shares, electionId);
    }
    
    @PostMapping("/election/{electionId}/reconstruct-public-key")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
    public Map<String, Object> reconstructPublicKey(@PathVariable Long electionId) {
        return dkgService.reconstructPublicKey(electionId);
    }
    
    @GetMapping("/election/{electionId}/status")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER') or hasRole('TRUSTEE')")
    public Map<String, Object> getDkgStatus(@PathVariable Long electionId) {
        return dkgService.getDkgStatus(electionId);
    }
    
    @PostMapping("/generate-polynomial-shares")
    @PreAuthorize("hasRole('ADMIN') or hasRole('ELECTION_OFFICER')")
    public Map<String, Object> generatePolynomialShares(
            @RequestParam int trustees,
            @RequestParam int threshold) {
        
        return dkgService.generatePolynomialShares(trustees, threshold);
    }
}