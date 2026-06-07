package com.evoting.evoting_backend.model;

public enum Role {
    ADMIN,
    ELECTION_OFFICER,
    VOTER,
    TRUSTEE;  // ✅ ADDED FOR THRESHOLD CRYPTOGRAPHY
    
    public static final String ROLE_PREFIX = "ROLE_";
}