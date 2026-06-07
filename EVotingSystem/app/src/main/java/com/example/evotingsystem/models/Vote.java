package com.example.evotingsystem.models;

import java.time.LocalDateTime;

public class Vote {
    private Long id;
    private String encryptedVote;
    private String trackingCode;
    private String timestamp;  // Change from LocalDateTime to String
    private Long electionId;
    private Long candidateId;

    public Vote() {}

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getEncryptedVote() { return encryptedVote; }
    public void setEncryptedVote(String encryptedVote) { this.encryptedVote = encryptedVote; }

    public String getTrackingCode() { return trackingCode; }
    public void setTrackingCode(String trackingCode) { this.trackingCode = trackingCode; }

    public String getTimestamp() { return timestamp; }  // String instead of LocalDateTime
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public Long getElectionId() { return electionId; }
    public void setElectionId(Long electionId) { this.electionId = electionId; }

    public Long getCandidateId() { return candidateId; }
    public void setCandidateId(Long candidateId) { this.candidateId = candidateId; }
}