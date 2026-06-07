package com.example.evotingsystem.models;

public class SecureVoteResponse {
    private boolean success;
    private String message;
    private Vote data;
    private String trackingCode;
    private Long voteId;

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Vote getData() { return data; }
    public void setData(Vote data) { this.data = data; }

    public String getTrackingCode() { return trackingCode; }
    public void setTrackingCode(String trackingCode) { this.trackingCode = trackingCode; }

    public Long getVoteId() { return voteId; }
    public void setVoteId(Long voteId) { this.voteId = voteId; }
}