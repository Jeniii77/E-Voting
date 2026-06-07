package com.example.evotingsystem.models;

import java.io.Serializable;

public class Election implements Serializable {
    private Long id;
    private String title;
    private String description;
    private String state; // CREATED, OPEN, CLOSED

    public Election() {}

    public Election(String title, String description) {
        this.title = title;
        this.description = description;
        this.state = "CREATED";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public boolean isOpen() { return "OPEN".equals(state); }
    public boolean isClosed() { return "CLOSED".equals(state); }
    public boolean isCreated() { return "CREATED".equals(state); }
}