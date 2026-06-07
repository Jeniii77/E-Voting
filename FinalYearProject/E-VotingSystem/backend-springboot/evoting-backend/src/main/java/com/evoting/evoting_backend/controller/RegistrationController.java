// RegistrationController.java
package com.evoting.evoting_backend.controller;

import com.evoting.evoting_backend.dto.ApiResponse;
import com.evoting.evoting_backend.model.AnonymousVotingToken;
import com.evoting.evoting_backend.model.KYCVerification;
import com.evoting.evoting_backend.service.AnonymousTokenService;
import com.evoting.evoting_backend.service.AtomicTokenService;
import com.evoting.evoting_backend.service.EnhancedKYCRegistrationService;
import com.evoting.evoting_backend.service.BlindSignSessionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/registration")
public class RegistrationController {
    
    @Autowired
    private AnonymousTokenService anonymousTokenService;
    
    @Autowired
    private AtomicTokenService atomicTokenService;
    
    @Autowired
    private EnhancedKYCRegistrationService kycRegistrationService;
    
    @Autowired
    private BlindSignSessionService blindSignSessionService;
    
    /**
     * KYC Session Start with actual KYC verification
     */
    @PostMapping("/verify-identity")
    public ApiResponse startKYCVerification(@RequestBody Map<String, Object> request) {
        try {
            System.out.println("=== KYC VERIFICATION REQUEST ===");
            System.out.println("Request: " + request);
            
            // Extract data from request
            String governmentId = (String) request.get("governmentId");
            String fullName = (String) request.get("fullName");
            String email = (String) request.get("email");
            String phone = (String) request.get("phone");
            
            // VALIDATE REQUIRED FIELDS
            if (governmentId == null || governmentId.trim().isEmpty()) {
                return new ApiResponse(false, "Government ID is required");
            }
            if (fullName == null || fullName.trim().isEmpty()) {
                return new ApiResponse(false, "Full name is required");
            }
            
            // Get election ID (default to 1 if not provided)
            Long electionId = 1L;
            Object electionIdObj = request.get("electionId");
            if (electionIdObj != null) {
                try {
                    if (electionIdObj instanceof Number) {
                        electionId = ((Number) electionIdObj).longValue();
                    } else {
                        electionId = Long.parseLong(electionIdObj.toString());
                    }
                } catch (Exception e) {
                    System.out.println("Warning: Invalid electionId, using default");
                }
            }
            
            System.out.println("Starting KYC verification for: " + fullName + ", ID: " + governmentId + ", Election: " + electionId);
            
            // STEP 1: PERFORM ACTUAL KYC VERIFICATION
            KYCVerification kyc = kycRegistrationService.verifyIdentityAndCreateSession(
                governmentId, fullName, email, phone, electionId);
            
            if (kyc == null) {
                return new ApiResponse(false, "KYC verification failed");
            }
            
            System.out.println("KYC verification successful. KYC ID: " + kyc.getId());
            
            // STEP 2: START BLIND SIGN SESSION FOR ANONYMOUS TOKEN
            AnonymousTokenService.BlindSignSessionResponse session = 
                anonymousTokenService.startBlindSignSession(kyc.getId(), electionId);
            
            if (session == null) {
                return new ApiResponse(false, "Failed to start blind sign session");
            }
            
            // STEP 3: RETURN SUCCESS RESPONSE
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("sessionId", session.getSessionId());
            responseData.put("blindingFactor", session.getBlindingFactor().toString());
            responseData.put("electionId", electionId);
            responseData.put("kycId", kyc.getId());
            responseData.put("message", "KYC verification successful");
            
            System.out.println("KYC session started successfully. Session ID: " + session.getSessionId());
            
            return new ApiResponse(true, "KYC verification successful", responseData);
            
        } catch (Exception e) {
            e.printStackTrace();
            return new ApiResponse(false, "KYC verification failed: " + e.getMessage());
        }
    }
    
    /**
     * Blind Signing
     */
    @PostMapping("/blind-sign")
    public ApiResponse performBlindSigning(@RequestBody Map<String, Object> request) {
        try {
            System.out.println("=== BLIND SIGNING REQUEST ===");
            
            String sessionId = (String) request.get("sessionId");
            BigInteger blindedMessage = new BigInteger(request.get("blindedMessage").toString());
            
            System.out.println("Session ID: " + sessionId);
            System.out.println("Blinded Message: " + blindedMessage.toString().substring(0, Math.min(50, blindedMessage.toString().length())) + "...");
            
            BigInteger blindedSignature = anonymousTokenService.signBlindedMessage(blindedMessage, sessionId);
            
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("blindedSignature", blindedSignature.toString());
            responseData.put("sessionId", sessionId);
            responseData.put("message", "Blind signing completed successfully");
            
            System.out.println("Blind signing completed for session: " + sessionId);
            
            return new ApiResponse(true, "Blind signing completed", responseData);
            
        } catch (Exception e) {
            System.out.println("=== ERROR in blind signing ===");
            e.printStackTrace();
            return new ApiResponse(false, "Blind signing failed: " + e.getMessage());
        }
    }
    
    /**
     * Token Issuance
     */
    @PostMapping("/issue-token")
    public ApiResponse issueAnonymousToken(@RequestBody Map<String, Object> request) {
        try {
            System.out.println("=== DEBUG: Issue Token Request ===");
            System.out.println("Request: " + request);
            
            // ADD NULL CHECKS FOR ALL REQUIRED FIELDS
            if (request.get("sessionId") == null) {
                return new ApiResponse(false, "Missing required field: sessionId");
            }
            if (request.get("electionId") == null) {
                return new ApiResponse(false, "Missing required field: electionId");
            }
            if (request.get("unblindedSignature") == null) {
                return new ApiResponse(false, "Missing required field: unblindedSignature");
            }
            if (request.get("blindingFactor") == null) {
                return new ApiResponse(false, "Missing required field: blindingFactor");
            }
            
            String sessionId = (String) request.get("sessionId");
            Long electionId = Long.valueOf(request.get("electionId").toString());
            BigInteger unblindedSignature = new BigInteger(request.get("unblindedSignature").toString());
            String blindingFactor = (String) request.get("blindingFactor");
            
            System.out.println("Session ID: " + sessionId);
            System.out.println("Election ID: " + electionId);
            System.out.println("Blinding Factor: " + blindingFactor);
            
            AnonymousVotingToken token = anonymousTokenService.issueAnonymousToken(
                sessionId, electionId, unblindedSignature, blindingFactor);
            
            if (token == null) {
                return new ApiResponse(false, "Token creation failed");
            }
            
            System.out.println("Token created successfully: " + token.getToken());
            
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("anonymousToken", token.getToken());
            responseData.put("electionId", token.getElectionId());
            responseData.put("expiresAt", token.getExpiresAt());
            responseData.put("message", "Anonymous token issued successfully");
            
            return new ApiResponse(true, "Anonymous token issued successfully", responseData);
            
        } catch (Exception e) {
            System.out.println("=== ERROR in issueAnonymousToken ===");
            e.printStackTrace();
            return new ApiResponse(false, "Token issuance failed: " + e.getMessage());
        }
    }
    
    /**
     * Token Validation
     */
    @PostMapping("/validate-token")
    public ApiResponse validateAnonymousToken(@RequestBody Map<String, Object> request) {
        try {
            String anonymousToken = (String) request.get("anonymousToken");
            Long electionId = Long.valueOf(request.get("electionId").toString());
            
            boolean isValid = anonymousTokenService.validateTokenQuick(anonymousToken, electionId);
            
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("valid", isValid);
            responseData.put("electionId", electionId);
            responseData.put("token", anonymousTokenService.maskToken(anonymousToken));
            
            return new ApiResponse(true, "Token validation completed", responseData);
            
        } catch (Exception e) {
            e.printStackTrace();
            return new ApiResponse(false, "Token validation failed: " + e.getMessage());
        }
    }
    
    /**
     * Debug endpoint to check session status
     */
    @GetMapping("/debug/session/{sessionId}")
    public ApiResponse debugSession(@PathVariable String sessionId) {
        try {
            var sessionOpt = blindSignSessionService.getSession(sessionId);
            
            if (sessionOpt.isPresent()) {
                var session = sessionOpt.get();
                Map<String, Object> data = new HashMap<>();
                data.put("sessionId", session.getSessionId());
                data.put("voterIdentityId", session.getVoterIdentityId());
                data.put("electionId", session.getElectionId());
                data.put("createdAt", session.getCreatedAt());
                data.put("expiresAt", session.getExpiresAt());
                data.put("used", session.isUsed());
                data.put("valid", session.getExpiresAt().isAfter(java.time.LocalDateTime.now()));
                
                return new ApiResponse(true, "Session found", data);
            } else {
                return new ApiResponse(false, "Session not found");
            }
            
        } catch (Exception e) {
            return new ApiResponse(false, "Error: " + e.getMessage());
        }
    }
}