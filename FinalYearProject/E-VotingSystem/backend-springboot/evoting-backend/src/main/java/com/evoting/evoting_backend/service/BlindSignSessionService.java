// BlindSignSessionService.java
package com.evoting.evoting_backend.service;

import com.evoting.evoting_backend.model.BlindSignSession;
import com.evoting.evoting_backend.repository.BlindSignSessionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class BlindSignSessionService {
    
    @Autowired
    private BlindSignSessionRepository sessionRepository;
    
    @Autowired
    private BlindSignatureService blindSignatureService;
    
    /**
     * Create a blind signing session for a voter
     */
    @Transactional
    public BlindSignSession createSession(Long voterIdentityId, Long electionId) {
        // Check for existing active session
        if (sessionRepository.hasActiveSession(voterIdentityId, electionId, LocalDateTime.now())) {
            throw new RuntimeException("Active session already exists");
        }
        
        String sessionId = UUID.randomUUID().toString();
        
        // Generate blinding factor
        BigInteger blindingFactor = blindSignatureService.getBlindSignatureUtil()
                .generateSecureBlindingFactor();
        
        // Create and save session
        BlindSignSession session = new BlindSignSession();
        session.setSessionId(sessionId);
        session.setVoterIdentityId(voterIdentityId);
        session.setElectionId(electionId);
        session.setCreatedAt(LocalDateTime.now());
        session.setExpiresAt(LocalDateTime.now().plusMinutes(30));
        session.setBlindingFactor(blindingFactor.toString());
        session.setUsed(false);
        
        return sessionRepository.save(session);
    }
    
    /**
     * Get and validate a session
     */
    @Transactional(readOnly = true)
    public BlindSignSession validateSession(String sessionId) {
        Optional<BlindSignSession> sessionOpt = sessionRepository.findBySessionId(sessionId);
        
        if (sessionOpt.isEmpty()) {
            throw new RuntimeException("Session not found");
        }
        
        BlindSignSession session = sessionOpt.get();
        
        if (session.isUsed()) {
            throw new RuntimeException("Session already used");
        }
        
        if (session.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("Session expired");
        }
        
        return session;
    }
    
    /**
     * Mark session as used
     */
    @Transactional
    public void markSessionAsUsed(String sessionId) {
        Optional<BlindSignSession> sessionOpt = sessionRepository.findBySessionId(sessionId);
        if (sessionOpt.isPresent()) {
            BlindSignSession session = sessionOpt.get();
            session.setUsed(true);
            sessionRepository.save(session);
        }
    }
    
    /**
     * Get session by ID
     */
    @Transactional(readOnly = true)
    public Optional<BlindSignSession> getSession(String sessionId) {
        return sessionRepository.findBySessionId(sessionId);
    }
}