package com.example.evotingsystem.models;

public class EncryptedVoteRequest {
    private String encryptedVote;
    private Long electionId;
    private Long candidateId;

    public EncryptedVoteRequest(String encryptedVote, Long electionId, Long candidateId) {
        this.encryptedVote = encryptedVote;
        this.electionId = electionId;
        this.candidateId = candidateId;
    }

    public String getEncryptedVote() { return encryptedVote; }
    public void setEncryptedVote(String encryptedVote) { this.encryptedVote = encryptedVote; }

    public Long getElectionId() { return electionId; }
    public void setElectionId(Long electionId) { this.electionId = electionId; }

    public Long getCandidateId() { return candidateId; }
    public void setCandidateId(Long candidateId) { this.candidateId = candidateId; }
}