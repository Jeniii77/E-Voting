package com.evoting.evoting_backend.model;

import jakarta.persistence.*;
import java.util.Date;

@Entity
@Table(name = "trustees")
public class Trustee {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true, nullable = false)
    private String trusteeId;  // trustee_1, trustee_2, etc.
    
    @OneToOne
    @JoinColumn(name = "user_id")
    private User user;  // Links to User table
    
    @Column(columnDefinition = "TEXT")
    private String encryptedShare;
    
    @Column(name = "public_modulus", columnDefinition = "TEXT")
    private String publicModulus;
    
    @ManyToOne
    @JoinColumn(name = "election_id")
    private Election election;

    @Column(name = "public_key")
    private String publicKey;  // ADD THIS: Trustee's public key from DKG
    
    @Column(name = "dkg_commitment")
    private String dkgCommitment;  // ADD THIS: Commitment for verification

    @Column(name = "share_generation_phase")
    private int shareGenerationPhase = 0;  // 0=not started, 1=polynomial sent, 2=shares computed
    
    private boolean shareProvided = false;
    
    private String verificationKey;
    
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt = new Date();
    
    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getTrusteeId() { return trusteeId; }
    public void setTrusteeId(String trusteeId) { this.trusteeId = trusteeId; }
    
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    
    public String getEncryptedShare() { return encryptedShare; }
    public void setEncryptedShare(String encryptedShare) { this.encryptedShare = encryptedShare; }
    
    public boolean isShareProvided() { return shareProvided; }
    public void setShareProvided(boolean shareProvided) { this.shareProvided = shareProvided; }
    
    public String getVerificationKey() { return verificationKey; }
    public void setVerificationKey(String verificationKey) { this.verificationKey = verificationKey; }
    
    public Election getElection() { return election; }
    public void setElection(Election election) { this.election = election; }
    
    public String getPublicModulus() { return publicModulus; }
    public void setPublicModulus(String publicModulus) { this.publicModulus = publicModulus; }
    
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

        // Add getters and setters for new fields
    public String getPublicKey() { return publicKey; }
    public void setPublicKey(String publicKey) { this.publicKey = publicKey; }
    
    public String getDkgCommitment() { return dkgCommitment; }
    public void setDkgCommitment(String dkgCommitment) { this.dkgCommitment = dkgCommitment; }
    
    public int getShareGenerationPhase() { return shareGenerationPhase; }
    public void setShareGenerationPhase(int shareGenerationPhase) { 
        this.shareGenerationPhase = shareGenerationPhase; 
    }
}