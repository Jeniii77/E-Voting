package com.evoting.evoting_backend.dto;

public class TrusteeResponse {
    private Long id;
    private String trusteeId;
    private String username;
    private String name;
    private String email;
    private Long electionId;
    private String electionTitle;
    private boolean shareProvided;
    private String status;
    
    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getTrusteeId() { return trusteeId; }
    public void setTrusteeId(String trusteeId) { this.trusteeId = trusteeId; }
    
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    
    public Long getElectionId() { return electionId; }
    public void setElectionId(Long electionId) { this.electionId = electionId; }
    
    public String getElectionTitle() { return electionTitle; }
    public void setElectionTitle(String electionTitle) { this.electionTitle = electionTitle; }
    
    public boolean isShareProvided() { return shareProvided; }
    public void setShareProvided(boolean shareProvided) { this.shareProvided = shareProvided; }
    
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}