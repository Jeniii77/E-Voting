package com.example.evotingsystem.models;

public class TokenIssueRequest {
    private String governmentId;
    private Long electionId;

    public TokenIssueRequest() {}

    public TokenIssueRequest(String governmentId, Long electionId) {
        this.governmentId = governmentId;
        this.electionId = electionId;
    }

    public String getGovernmentId() { return governmentId; }
    public void setGovernmentId(String governmentId) { this.governmentId = governmentId; }

    public Long getElectionId() { return electionId; }
    public void setElectionId(Long electionId) { this.electionId = electionId; }

    @Override
    public String toString() {
        return "TokenIssueRequest{" +
                "governmentId='" + governmentId + '\'' +
                ", electionId=" + electionId +
                '}';
    }
}