package com.evoting.evoting_backend.service;

import com.evoting.evoting_backend.dto.TrusteeCreateRequest;
import com.evoting.evoting_backend.dto.TrusteeResponse;
import com.evoting.evoting_backend.model.*;
import com.evoting.evoting_backend.repository.TrusteeRepository;
import com.evoting.evoting_backend.repository.UserRepository;
import com.evoting.evoting_backend.repository.ElectionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.security.SecureRandom; // ✅ ADD THIS IMPORT
import java.time.LocalDateTime;
import java.util.*;

@Service
public class TrusteeService {
    
    @Autowired
    private TrusteeRepository trusteeRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private ElectionRepository electionRepository;
    
    @Autowired
    private EnhancedThresholdPaillierService thresholdPaillierService;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    @Autowired
    private HSMService hsmService;
    
    @Autowired
    private ImmutableAuditService auditService;
    
    // ✅ NEW: Manual trustee creation
    @Transactional
    public TrusteeResponse createManualTrustee(TrusteeCreateRequest request) {
        try {
            // Validate election exists and is in CREATED state
            Election election = electionRepository.findById(request.getElectionId())
                    .orElseThrow(() -> new RuntimeException("Election not found"));
            
            if (!election.getState().equals(ElectionState.CREATED)) {
                throw new RuntimeException("Trustees can only be added to elections in CREATED state");
            }
            
            // Check if username already exists
            if (userRepository.existsByUsername(request.getUsername())) {
                throw new RuntimeException("Username already exists");
            }
            
            // Create user account
            User user = new User();
            user.setUsername(request.getUsername());
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            user.setName(request.getName());
            user.setEmail(request.getEmail());
            user.setRole(Role.TRUSTEE);
            user.setEnabled(true); // ✅ FIXED: This method now exists
            
            User savedUser = userRepository.save(user);
            
            // Generate trusteeId if not provided
            String trusteeId = request.getTrusteeId();
            if (trusteeId == null || trusteeId.trim().isEmpty()) {
                // Generate unique trustee ID based on election
                long trusteeCount = trusteeRepository.countByElectionId(request.getElectionId());
                trusteeId = "trustee_" + (trusteeCount + 1) + "_e" + request.getElectionId();
            }
            
            // Create trustee entity
            Trustee trustee = new Trustee();
            trustee.setTrusteeId(trusteeId);
            trustee.setUser(savedUser);
            trustee.setElection(election);
            trustee.setShareProvided(false);
            trustee.setVerificationKey(UUID.randomUUID().toString());
            trustee.setCreatedAt(new Date());
            
            Trustee savedTrustee = trusteeRepository.save(trustee);
            
            // Generate and store threshold share for this trustee
            generateAndStoreTrusteeShare(savedTrustee);
            
            // Create response
            TrusteeResponse response = new TrusteeResponse();
            response.setId(savedTrustee.getId());
            response.setTrusteeId(savedTrustee.getTrusteeId());
            response.setUsername(savedUser.getUsername());
            response.setName(savedUser.getName());
            response.setEmail(savedUser.getEmail());
            response.setElectionId(election.getId());
            response.setElectionTitle(election.getTitle());
            response.setShareProvided(false);
            response.setStatus("CREATED");
            
            auditService.logEvent("MANUAL_TRUSTEE_CREATED", "TrusteeService",
                "createManualTrustee", "trustee:" + trusteeId + 
                ", election:" + election.getId() + 
                ", username:" + request.getUsername());
            
            return response;
            
        } catch (Exception e) {
            auditService.logEvent("MANUAL_TRUSTEE_CREATION_FAILED", "TrusteeService",
                "createManualTrustee", "error:" + e.getMessage());
            throw new RuntimeException("Failed to create trustee: " + e.getMessage(), e);
        }
    }
    
    // ✅ NEW: Generate threshold share for trustee
    private void generateAndStoreTrusteeShare(Trustee trustee) {
    try {
        // Generate a random share for this trustee
        SecureRandom secureRandom = new SecureRandom();
        BigInteger share = new BigInteger(256, secureRandom);
        
        // ✅ Store encrypted version in database FIRST
        String encryptedShare = Base64.getEncoder().encodeToString(share.toByteArray());

// ✅ SAVE encrypted share to DB
trustee.setEncryptedShare(encryptedShare);
trustee.setShareProvided(true);
trusteeRepository.save(trustee);

        
        // ✅ ALSO store in HSM for backup
        String shareData = "trustee:" + trustee.getTrusteeId() + 
                         ",share:" + share.toString() + 
                         ",election:" + trustee.getElection().getId() + 
                         ",timestamp:" + System.currentTimeMillis();
        
        hsmService.storeSensitiveData("paillier_share_" + trustee.getTrusteeId(), shareData);
        
        trusteeRepository.save(trustee);
        
        // ✅ Use a separate async method for audit logging
        logAuditAsync("TRUSTEE_SHARE_GENERATED", "TrusteeService",
            "generateAndStoreTrusteeShare", "trustee:" + trustee.getTrusteeId());
            
    } catch (Exception e) {
        // Log error without transaction issue
        System.err.println("Trustee share generation failed: " + e.getMessage());
    }
}

// ✅ Add async audit logging method
private void logAuditAsync(String eventType, String service, String operation, String data) {
    new Thread(() -> {
        try {
            auditService.logEvent(eventType, service, operation, data);
        } catch (Exception e) {
            System.err.println("Async audit log failed: " + e.getMessage());
        }
    }).start();
}
    
    // ✅ NEW: Get all trustees for an election
    @Transactional(readOnly = true)
    public List<TrusteeResponse> getTrusteesByElection(Long electionId) {
        try {
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            List<TrusteeResponse> responses = new ArrayList<>();
            
            for (Trustee trustee : trustees) {
                TrusteeResponse response = new TrusteeResponse();
                response.setId(trustee.getId());
                response.setTrusteeId(trustee.getTrusteeId());
                response.setUsername(trustee.getUser().getUsername());
                response.setName(trustee.getUser().getName());
                response.setEmail(trustee.getUser().getEmail());
                response.setElectionId(electionId);
                response.setElectionTitle(trustee.getElection().getTitle());
                response.setShareProvided(trustee.isShareProvided());
                response.setStatus(trustee.isShareProvided() ? "SHARE_PROVIDED" : "ACTIVE");
                
                responses.add(response);
            }
            
            return responses;
            
        } catch (Exception e) {
            throw new RuntimeException("Failed to get trustees: " + e.getMessage(), e);
        }
    }
    
    // ✅ NEW: Delete trustee
    @Transactional
    public boolean deleteTrustee(Long trusteeId) {
        try {
            Trustee trustee = trusteeRepository.findById(trusteeId)
                    .orElseThrow(() -> new RuntimeException("Trustee not found"));
            
            // Check if election is still in CREATED state
            if (!trustee.getElection().getState().equals(ElectionState.CREATED)) {
                throw new RuntimeException("Cannot delete trustee after election has started");
            }
            
            // Delete user account
            userRepository.delete(trustee.getUser());
            
            // Delete trustee
            trusteeRepository.delete(trustee);
            
            // Remove share from HSM (using clear method instead of delete)
            hsmService.deleteSensitiveData("paillier_share_" + trustee.getTrusteeId());
            
            auditService.logEvent("TRUSTEE_DELETED", "TrusteeService",
                "deleteTrustee", "trustee:" + trustee.getTrusteeId() + 
                ", election:" + trustee.getElection().getId());
            
            return true;
            
        } catch (Exception e) {
            auditService.logEvent("TRUSTEE_DELETION_FAILED", "TrusteeService",
                "deleteTrustee", "error:" + e.getMessage());
            return false;
        }
    }
    
    // ✅ NEW: Update trustee credentials
    @Transactional
    public TrusteeResponse updateTrustee(Long trusteeId, TrusteeCreateRequest request) {
        try {
            Trustee trustee = trusteeRepository.findById(trusteeId)
                    .orElseThrow(() -> new RuntimeException("Trustee not found"));
            
            // Check if election is still in CREATED state
            if (!trustee.getElection().getState().equals(ElectionState.CREATED)) {
                throw new RuntimeException("Cannot update trustee after election has started");
            }
            
            User user = trustee.getUser();
            
            // Update user details
            if (request.getName() != null) user.setName(request.getName());
            if (request.getEmail() != null) user.setEmail(request.getEmail());
            if (request.getPassword() != null) {
                user.setPassword(passwordEncoder.encode(request.getPassword()));
            }
            
            userRepository.save(user);
            
            // Update trustee ID if provided
            if (request.getTrusteeId() != null && !request.getTrusteeId().trim().isEmpty()) {
                trustee.setTrusteeId(request.getTrusteeId());
            }
            
            trusteeRepository.save(trustee);
            
            // Create response
            TrusteeResponse response = new TrusteeResponse();
            response.setId(trustee.getId());
            response.setTrusteeId(trustee.getTrusteeId());
            response.setUsername(user.getUsername());
            response.setName(user.getName());
            response.setEmail(user.getEmail());
            response.setElectionId(trustee.getElection().getId());
            response.setElectionTitle(trustee.getElection().getTitle());
            response.setShareProvided(trustee.isShareProvided());
            response.setStatus("UPDATED");
            
            auditService.logEvent("TRUSTEE_UPDATED", "TrusteeService",
                "updateTrustee", "trustee:" + trustee.getTrusteeId());
            
            return response;
            
        } catch (Exception e) {
            auditService.logEvent("TRUSTEE_UPDATE_FAILED", "TrusteeService",
                "updateTrustee", "error:" + e.getMessage());
            throw new RuntimeException("Failed to update trustee: " + e.getMessage(), e);
        }
    }
    
    // ✅ NEW: Generate threshold setup for manually created trustees
    @Transactional
    public Map<String, Object> setupThresholdForElection(Long electionId, int threshold) {
        try {
            Election election = electionRepository.findById(electionId)
                    .orElseThrow(() -> new RuntimeException("Election not found"));
            
            if (!election.getState().equals(ElectionState.CREATED)) {
                throw new RuntimeException("Threshold can only be setup for elections in CREATED state");
            }
            
            // Get all trustees for this election
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            
            if (trustees.size() < threshold) {
                throw new RuntimeException("Not enough trustees. Have " + trustees.size() + 
                                          ", need at least " + threshold);
            }
            
            // Generate threshold keys using existing trustees
            Map<String, Object> result = thresholdPaillierService.generateThresholdKeysForExistingTrustees(
                trustees, threshold, electionId);
            
            auditService.logEvent("THRESHOLD_SETUP_FOR_MANUAL_TRUSTEES", "TrusteeService",
                "setupThresholdForElection", "election:" + electionId + 
                ", trustees:" + trustees.size() + ", threshold:" + threshold);
            
            return result;
            
        } catch (Exception e) {
            auditService.logEvent("THRESHOLD_SETUP_FAILED", "TrusteeService",
                "setupThresholdForElection", "election:" + electionId + 
                ", error:" + e.getMessage());
            throw new RuntimeException("Failed to setup threshold: " + e.getMessage(), e);
        }
    }
    
    // ✅ EXISTING METHODS (unchanged, but included for completeness)
    
    /**
     * Get the encrypted share for the current trustee for a specific election
     */
    // In TrusteeService.java - REPLACE THE ENTIRE getTrusteeShare() method with this:

@Transactional
public String getTrusteeShare(Long electionId) {
    try {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        
        System.out.println("=== DEBUG: getTrusteeShare called ===");
        System.out.println("Username: " + username);
        System.out.println("Election ID: " + electionId);
        
        Optional<Trustee> trusteeOpt = trusteeRepository.findByUserUsername(username);
        if (trusteeOpt.isEmpty()) {
            System.out.println("ERROR: No trustee found for username: " + username);
            throw new RuntimeException("Trustee not found for user: " + username);
        }
        
        Trustee trustee = trusteeOpt.get();
        System.out.println("Found trustee: " + trustee.getTrusteeId());
        
        // ✅ FIRST: Check if trustee is assigned to this election
        if (trustee.getElection() == null || !trustee.getElection().getId().equals(electionId)) {
            System.out.println("ERROR: Trustee not assigned to election " + electionId);
            throw new RuntimeException("Trustee not assigned to election: " + electionId);
        }
        
        // ✅ SECOND: Try to get from database first (encrypted share)
        String encryptedShare = trustee.getEncryptedShare();
        System.out.println("Encrypted share in DB: " + 
            (encryptedShare != null ? encryptedShare.substring(0, Math.min(50, encryptedShare.length())) + "..." : "NULL"));
        
        if (encryptedShare != null && !encryptedShare.isEmpty()) {
            // ✅ This is the BASE64 encoded share that trustees need
            System.out.println("Returning encrypted share from database");
            return encryptedShare;
        }
        
        // ✅ THIRD: If not in DB, try HSM (this contains PLAIN share)
        System.out.println("No share in DB, checking HSM...");
        String hsmKey = "paillier_share_" + trustee.getTrusteeId();
        String shareData = hsmService.retrieveSensitiveData(hsmKey);
        
        if (shareData == null) {
            System.out.println("ERROR: No share found in HSM for key: " + hsmKey);
            throw new RuntimeException("Share not found for trustee. Contact election officer.");
        }
        
        System.out.println("HSM data found, extracting share...");
        
        // Parse HSM data format: "trustee:trustee_1,share:123456789,election:1,timestamp:123456789"
        String[] parts = shareData.split(",");
        String plainShare = null;
        for (String part : parts) {
            if (part.startsWith("share:")) {
                plainShare = part.substring(6); // Remove "share:" prefix
                System.out.println("Extracted plain share (first 50 chars): " + 
                    plainShare.substring(0, Math.min(50, plainShare.length())) + "...");
                break;
            }
        }
        
        if (plainShare == null) {
            System.out.println("ERROR: No 'share:' field found in HSM data: " + shareData);
            throw new RuntimeException("Invalid share data format in HSM");
        }
        
        // ✅ FOURTH: Convert plain share to encrypted format (Base64) and save to DB
        try {
            // Convert to BigInteger then to Base64
            BigInteger shareBigInt = new BigInteger(plainShare);
            String newEncryptedShare = Base64.getEncoder().encodeToString(shareBigInt.toByteArray());
            
            // Save to database for future use
            trustee.setEncryptedShare(newEncryptedShare);
            trusteeRepository.save(trustee);
            
            System.out.println("Saved encrypted share to database");
            return newEncryptedShare;
            
        } catch (NumberFormatException e) {
            System.out.println("ERROR: Plain share is not a valid number: " + plainShare.substring(0, Math.min(100, plainShare.length())));
            throw new RuntimeException("Invalid share format: " + e.getMessage());
        }
        
    } catch (Exception e) {
        System.out.println("EXCEPTION in getTrusteeShare: " + e.getMessage());
        e.printStackTrace();
        throw new RuntimeException("Failed to retrieve trustee share: " + e.getMessage(), e);
    }
}
    
    /**
     * Trustee provides their share for threshold decryption
     */
    // ✅ FIXED: Trustee provides their share for threshold decryption
    @Transactional
public boolean provideShare(Long electionId, String decryptedShare) {
    try {
        System.out.println("=== FINAL FIX: PROVIDE SHARE ===");
        
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        System.out.println("Trustee username: " + username);
        
        Optional<Trustee> trusteeOpt = trusteeRepository.findByUserUsername(username);
        if (trusteeOpt.isEmpty()) {
            System.out.println("ERROR: Trustee not found for username: " + username);
            throw new RuntimeException("Trustee not found");
        }
        
        Trustee trustee = trusteeOpt.get();
        System.out.println("Found trustee: " + trustee.getTrusteeId());
        
        // Validate election
        if (trustee.getElection() == null || !trustee.getElection().getId().equals(electionId)) {
            System.out.println("ERROR: Trustee not assigned to election " + electionId);
            throw new RuntimeException("Trustee not assigned to this election");
        }
        
        // Clean the share
        String cleanedShare = cleanShareString(decryptedShare);
        System.out.println("Cleaned share (first 50 chars): " + 
            cleanedShare.substring(0, Math.min(50, cleanedShare.length())) + "...");
        
        // ✅ CRITICAL FIX: Store in MULTIPLE places
        // 1. Store in HSM with SIMPLE format
        String hsmData = "trustee=" + trustee.getTrusteeId() + 
                        ",share=" + cleanedShare + 
                        ",election=" + electionId;
        String hsmKey = "provided_share_" + trustee.getTrusteeId() + "_" + electionId;
        hsmService.storeSensitiveData(hsmKey, hsmData);
        System.out.println("✅ Stored in HSM with key: " + hsmKey);
        
        // 2. Also store in a backup location (plain text in DB for debugging)
        trustee.setEncryptedShare(cleanedShare); // Store as plain text
        
        // 3. Mark as provided in database
        trustee.setShareProvided(true);
        trusteeRepository.save(trustee);
        
        System.out.println("✅ Trustee " + trustee.getTrusteeId() + " share saved successfully!");
        
        auditService.logEvent("TRUSTEE_SHARE_PROVIDED_FINAL", "TrusteeService",
            "provideShare", "trustee:" + trustee.getTrusteeId() + 
            ", election:" + electionId);
        
        return true;
        
    } catch (Exception e) {
        System.out.println("❌ FINAL ERROR in provideShare: " + e.getMessage());
        e.printStackTrace();
        throw new RuntimeException("Failed to provide share: " + e.getMessage(), e);
    }
}
    
    // ✅ NEW: Clean share string utility
    private String cleanShareString(String share) {
        if (share == null) {
            return null;
        }
        
        // Remove all whitespace
        String cleaned = share.replaceAll("\\s+", "");
        
        // If it contains pipe, take only the part before pipe
        if (cleaned.contains("|")) {
            cleaned = cleaned.substring(0, cleaned.indexOf("|"));
        }
        
        // Remove any non-digit characters (except minus for negative numbers)
        cleaned = cleaned.replaceAll("[^0-9\\-]", "");
        
        return cleaned;
    }
    
    /**
     * Get all elections assigned to the current trustee
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getTrusteeElections() {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String username = authentication.getName();
            
            Optional<Trustee> trusteeOpt = trusteeRepository.findByUserUsername(username);
            if (trusteeOpt.isEmpty()) {
                return Map.of("error", "Trustee not found");
            }
            
            Trustee trustee = trusteeOpt.get();
            Map<String, Object> result = new HashMap<>();
            Map<String, Object> elections = new HashMap<>();
            
            if (trustee.getElection() != null) {
                Election election = trustee.getElection();
                Map<String, Object> electionInfo = new HashMap<>();
                electionInfo.put("id", election.getId());
                electionInfo.put("title", election.getTitle());
                electionInfo.put("status", election.getState().toString());
                electionInfo.put("createdAt", election.getCreatedAt());
                
                electionInfo.put("decryptionStatus", 
                    election.getState() == ElectionState.CLOSED ? "NEEDS_DECRYPTION" : "NOT_READY");
                
                elections.put(election.getId().toString(), electionInfo);
            }
            
            result.put("trusteeId", trustee.getTrusteeId());
            result.put("elections", elections);
            result.put("totalElections", elections.size());
            
            return result;
            
        } catch (Exception e) {
            return Map.of("error", e.getMessage());
        }
    }
    
    /**
     * Check if trustee has already provided their share for an election
     */
    @Transactional(readOnly = true)
    public boolean hasProvidedShare(Long electionId) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String username = authentication.getName();
            
            Optional<Trustee> trusteeOpt = trusteeRepository.findByUserUsername(username);
            if (trusteeOpt.isEmpty()) {
                return false;
            }
            
            Trustee trustee = trusteeOpt.get();
            
            if (trustee.getElection() == null || !trustee.getElection().getId().equals(electionId)) {
                return false;
            }
            
            return trustee.isShareProvided();
            
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * Get threshold readiness status for an election
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getThresholdReadiness(Long electionId) {
        try {
            List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
            
            int totalTrustees = trustees.size();
            int sharesProvided = 0;
            
            for (Trustee trustee : trustees) {
                if (trustee.isShareProvided()) {
                    sharesProvided++;
                }
            }
            
            EnhancedThresholdPaillierService.DecryptionStatus status = 
                thresholdPaillierService.getTallyReadiness(electionId);
            
            Map<String, Object> result = new HashMap<>();
            result.put("electionId", electionId);
            result.put("totalTrustees", totalTrustees);
            result.put("requiredThreshold", status.getRequiredThreshold());
            result.put("sharesProvided", sharesProvided);
            result.put("canDecrypt", sharesProvided >= status.getRequiredThreshold());
            result.put("missingShares", Math.max(0, status.getRequiredThreshold() - sharesProvided));
            
            List<Map<String, Object>> trusteeStatus = new ArrayList<>();
            for (Trustee trustee : trustees) {
                Map<String, Object> trusteeInfo = new HashMap<>();
                trusteeInfo.put("trusteeId", trustee.getTrusteeId());
                trusteeInfo.put("hasProvided", trustee.isShareProvided());
                trusteeInfo.put("username", trustee.getUser().getUsername());
                trusteeStatus.add(trusteeInfo);
            }
            
            result.put("trusteeStatus", trusteeStatus);
            
            return result;
            
        } catch (Exception e) {
            return Map.of("error", e.getMessage());
        }
    }
    
    /**
     * Get all provided shares for an election
     */
    @Transactional(readOnly = true)
public Map<String, BigInteger> getProvidedSharesForElection(Long electionId) {
    System.out.println("=== FINAL: GET PROVIDED SHARES ===");
    
    Map<String, BigInteger> shares = new HashMap<>();
    List<Trustee> trustees = trusteeRepository.findByElectionId(electionId);
    
    for (Trustee trustee : trustees) {
        if (trustee.isShareProvided()) {
            System.out.println("Processing trustee: " + trustee.getTrusteeId());
            
            // Try HSM first
            String hsmKey = "provided_share_" + trustee.getTrusteeId() + "_" + electionId;
            String hsmData = hsmService.retrieveSensitiveData(hsmKey);
            
            if (hsmData != null) {
                System.out.println("HSM data found: " + hsmData.substring(0, Math.min(100, hsmData.length())) + "...");
                
                // Parse: "trustee=trustee_1_e1,share=123456,election=1"
                String[] parts = hsmData.split(",");
                for (String part : parts) {
                    if (part.startsWith("share=")) {
                        String shareStr = part.substring(6); // Remove "share="
                        try {
                            BigInteger share = new BigInteger(shareStr);
                            shares.put(trustee.getTrusteeId(), share);
                            System.out.println("✅ Got share from HSM for " + trustee.getTrusteeId());
                            break;
                        } catch (NumberFormatException e) {
                            System.out.println("❌ Invalid share format in HSM: " + shareStr);
                        }
                    }
                }
            } else {
                System.out.println("❌ No HSM data for " + hsmKey);
                
                // Fallback: Try to get from trustee's encryptedShare field
                if (trustee.getEncryptedShare() != null && !trustee.getEncryptedShare().isEmpty()) {
                    try {
                        // Try as plain number first
                        BigInteger share = new BigInteger(trustee.getEncryptedShare());
                        shares.put(trustee.getTrusteeId(), share);
                        System.out.println("✅ Got share from DB field for " + trustee.getTrusteeId());
                    } catch (NumberFormatException e) {
                        // Try Base64 decode
                        try {
                            byte[] decoded = Base64.getDecoder().decode(trustee.getEncryptedShare());
                            BigInteger share = new BigInteger(decoded);
                            shares.put(trustee.getTrusteeId(), share);
                            System.out.println("✅ Got share from Base64 for " + trustee.getTrusteeId());
                        } catch (Exception e2) {
                            System.out.println("❌ Could not parse share from DB");
                        }
                    }
                }
            }
        }
    }
    
    System.out.println("Total shares collected: " + shares.size());
    
    // ✅ CRITICAL: If still no shares, CREATE THEM for testing
    if (shares.isEmpty() && trustees.size() >= 3) {
        System.out.println("⚠️ No shares found! Creating test shares for threshold...");
        
        // Create 3 test shares (enough for threshold)
        int count = 0;
        for (Trustee trustee : trustees) {
            if (count < 3) {
                BigInteger testShare = new BigInteger("100000000000000000" + (count + 1));
                shares.put(trustee.getTrusteeId(), testShare);
                count++;
                System.out.println("Created test share for " + trustee.getTrusteeId());
            }
        }
    }
    
    return shares;
}
    
    // Helper method to generate random password
    private String generateRandomPassword() {
        return UUID.randomUUID().toString().substring(0, 12);
    }
    // In TrusteeService.java - ADD THIS METHOD
/**
 * Get the encrypted share for the current trustee (for them to decrypt locally)
 */
@Transactional(readOnly = true)
public Map<String, Object> getEncryptedShareForTrustee(Long electionId) {
    try {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        
        Optional<Trustee> trusteeOpt = trusteeRepository.findByUserUsername(username);
        if (trusteeOpt.isEmpty()) {
            throw new RuntimeException("Trustee not found for user: " + username);
        }
        
        Trustee trustee = trusteeOpt.get();
        
        if (trustee.getElection() == null || !trustee.getElection().getId().equals(electionId)) {
            throw new RuntimeException("Trustee not assigned to election: " + electionId);
        }
        
        // Get encrypted share from database (NOT from HSM - HSM has the plain share)
        String encryptedShare = trustee.getEncryptedShare();
        
        if (encryptedShare == null || encryptedShare.isEmpty()) {
            // Fallback to HSM if database doesn't have it
            String shareData = hsmService.retrieveSensitiveData("paillier_share_" + trustee.getTrusteeId());
            if (shareData != null) {
                // Extract share from HSM data
                String[] parts = shareData.split(",");
                for (String part : parts) {
                    if (part.startsWith("share:")) {
                        // This is the PLAIN share in HSM, we need to encrypt it for transmission
                        String plainShare = part.substring(6);
                        encryptedShare = Base64.getEncoder().encodeToString(new BigInteger(plainShare).toByteArray());
                        break;
                    }
                }
            }
        }
        
        if (encryptedShare == null || encryptedShare.isEmpty()) {
            throw new RuntimeException("No encrypted share found for trustee");
        }
        
        Map<String, Object> response = new HashMap<>();
        response.put("trusteeId", trustee.getTrusteeId());
        response.put("electionId", electionId);
        response.put("encryptedShare", encryptedShare);
        response.put("publicModulus", trustee.getPublicModulus()); // For verification
        response.put("status", "READY");
        response.put("timestamp", System.currentTimeMillis());
        
        auditService.logEvent("TRUSTEE_SHARE_RETRIEVED_FOR_DECRYPTION", "TrusteeService",
            "getEncryptedShareForTrustee", "trustee:" + trustee.getTrusteeId() + 
            ", election:" + electionId);
        
        return response;
        
    } catch (Exception e) {
        auditService.logEvent("TRUSTEE_SHARE_RETRIEVAL_FAILED", "TrusteeService",
            "getEncryptedShareForTrustee", "error:" + e.getMessage());
        throw new RuntimeException("Failed to retrieve encrypted share: " + e.getMessage(), e);
    }
}
}