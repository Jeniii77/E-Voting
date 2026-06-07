package com.example.evotingsystem.models;

public class User {
    private String username;
    private String password;
    private String role;
    private String token;

    // Add default constructor
    public User() {}

    // Add parameterized constructor
    public User(String username, String password, String role) {
        this.username = username;
        this.password = password;
        this.role = role;
    }

    public User(String username, String password, String role, String token) {
        this.username = username;
        this.password = password;
        this.role = role;
        this.token = token;
    }

    // Getters and setters
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
}