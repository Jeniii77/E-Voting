package com.example.evotingsystem.models;

public class IdentityVerificationRequest {
    private String governmentId;
    private String name;
    private String email;
    private String phone;

    public IdentityVerificationRequest() {}

    public IdentityVerificationRequest(String governmentId, String name, String email, String phone) {
        this.governmentId = governmentId;
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    public String getGovernmentId() { return governmentId; }
    public void setGovernmentId(String governmentId) { this.governmentId = governmentId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    @Override
    public String toString() {
        return "IdentityVerificationRequest{" +
                "governmentId='" + governmentId + '\'' +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", phone='" + phone + '\'' +
                '}';
    }
}