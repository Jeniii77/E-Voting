package com.example.evotingsystem.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public class RegistrationDTOs {

    public static class IdentityVerificationRequest {
        @NotBlank(message = "Government ID is required")
        @Pattern(regexp = "\\d{12}", message = "Government ID must be 12 digits")
        private String governmentId;

        @NotBlank(message = "Name is required")
        private String name;

        @Email(message = "Valid email is required")
        private String email;

        @Pattern(regexp = "\\d{10}", message = "Phone must be 10 digits")
        private String phone;

        // Getters and setters
        public String getGovernmentId() { return governmentId; }
        public void setGovernmentId(String governmentId) { this.governmentId = governmentId; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
    }

    public static class TokenIssueRequest {
        @NotBlank(message = "Government ID is required")
        private String governmentId;

        @NotNull(message = "Election ID is required")
        private Long electionId;

        // Getters and setters
        public String getGovernmentId() { return governmentId; }
        public void setGovernmentId(String governmentId) { this.governmentId = governmentId; }
        public Long getElectionId() { return electionId; }
        public void setElectionId(Long electionId) { this.electionId = electionId; }
    }

    public static class TokenValidationRequest {
        @NotBlank(message = "Token is required")
        private String token;

        @NotNull(message = "Election ID is required")
        private Long electionId;

        // Getters and setters
        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
        public Long getElectionId() { return electionId; }
        public void setElectionId(Long electionId) { this.electionId = electionId; }
    }

    public static class SecureVoteRequest {
        @NotBlank(message = "Encrypted vote is required")
        private String encryptedVote;

        @NotNull(message = "Election ID is required")
        private Long electionId;

        @NotNull(message = "Candidate ID is required")
        private Long candidateId;

        @NotBlank(message = "Anonymous token is required")
        private String anonymousToken;

        // Getters and setters
        public String getEncryptedVote() { return encryptedVote; }
        public void setEncryptedVote(String encryptedVote) { this.encryptedVote = encryptedVote; }
        public Long getElectionId() { return electionId; }
        public void setElectionId(Long electionId) { this.electionId = electionId; }
        public Long getCandidateId() { return candidateId; }
        public void setCandidateId(Long candidateId) { this.candidateId = candidateId; }
        public String getAnonymousToken() { return anonymousToken; }
        public void setAnonymousToken(String anonymousToken) { this.anonymousToken = anonymousToken; }
    }
}