package com.example.evotingsystem.models;

import java.time.LocalDateTime;

public class TokenResponse {
    private String token;
    private Long electionId;
    private LocalDateTime expiresAt;

    public TokenResponse() {}

    public TokenResponse(String token, Long electionId, LocalDateTime expiresAt) {
        this.token = token;
        this.electionId = electionId;
        this.expiresAt = expiresAt;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public Long getElectionId() { return electionId; }
    public void setElectionId(Long electionId) { this.electionId = electionId; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    @Override
    public String toString() {
        return "TokenResponse{" +
                "token='" + token + '\'' +
                ", electionId=" + electionId +
                ", expiresAt=" + expiresAt +
                '}';
    }
}