// BlindSignSessionRepository.java
package com.evoting.evoting_backend.repository;

import com.evoting.evoting_backend.model.BlindSignSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.time.LocalDateTime;
import java.util.List;

public interface BlindSignSessionRepository extends JpaRepository<BlindSignSession, String> {
    
    Optional<BlindSignSession> findBySessionId(String sessionId);
    
    @Query("SELECT s FROM BlindSignSession s WHERE s.voterIdentityId = :voterIdentityId AND s.electionId = :electionId AND s.expiresAt > :now AND s.used = false")
    Optional<BlindSignSession> findActiveSession(@Param("voterIdentityId") Long voterIdentityId, 
                                               @Param("electionId") Long electionId, 
                                               @Param("now") LocalDateTime now);
    
    @Query("SELECT COUNT(s) > 0 FROM BlindSignSession s WHERE s.voterIdentityId = :voterIdentityId AND s.electionId = :electionId AND s.used = false AND s.expiresAt > :now")
    boolean hasActiveSession(@Param("voterIdentityId") Long voterIdentityId, 
                           @Param("electionId") Long electionId, 
                           @Param("now") LocalDateTime now);
    
    @Query("SELECT s FROM BlindSignSession s WHERE s.expiresAt < :now AND s.used = false")
    List<BlindSignSession> findExpiredSessions(@Param("now") LocalDateTime now);
    
    // New: Check if session exists and is valid
    @Query("SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END FROM BlindSignSession s WHERE s.sessionId = :sessionId AND s.expiresAt > :now AND s.used = false")
    boolean isValidSession(@Param("sessionId") String sessionId, @Param("now") LocalDateTime now);
}