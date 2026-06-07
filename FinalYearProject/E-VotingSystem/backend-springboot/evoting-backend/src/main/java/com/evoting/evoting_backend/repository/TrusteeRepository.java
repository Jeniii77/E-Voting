package com.evoting.evoting_backend.repository;

import com.evoting.evoting_backend.model.Trustee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TrusteeRepository extends JpaRepository<Trustee, Long> {
    Optional<Trustee> findByTrusteeId(String trusteeId);
    Optional<Trustee> findByUserUsername(String username);
    List<Trustee> findByElectionId(Long electionId);
    List<Trustee> findByShareProvided(boolean shareProvided);
    Optional<Trustee> findByTrusteeIdAndElectionId(String trusteeId, Long electionId);
    
    // ✅ ADD THIS METHOD: Count trustees by election
    @Query("SELECT COUNT(t) FROM Trustee t WHERE t.election.id = :electionId")
    long countByElectionId(@Param("electionId") Long electionId);
}