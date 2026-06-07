package com.example.evotingsystem.models;

import java.io.Serializable;

public class Candidate implements Serializable {
    private Long id;
    private String name;
    private String party;
    private String description;
    private Long electionId;
    private String photoUrl;
    private Integer voteCount;

    public Candidate() {}

    public Candidate(String name, String party, String description, Long electionId) {
        this.name = name;
        this.party = party;
        this.description = description;
        this.electionId = electionId;
    }

    // Getters and setters with null safety
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name != null ? name : ""; }
    public void setName(String name) { this.name = name; }

    public String getParty() { return party != null ? party : ""; }
    public void setParty(String party) { this.party = party; }

    public String getDescription() { return description != null ? description : ""; }
    public void setDescription(String description) { this.description = description; }

    public Long getElectionId() { return electionId; }
    public void setElectionId(Long electionId) { this.electionId = electionId; }

    public String getPhotoUrl() { return photoUrl != null ? photoUrl : ""; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    public Integer getVoteCount() { return voteCount != null ? voteCount : 0; }
    public void setVoteCount(Integer voteCount) { this.voteCount = voteCount; }

    @Override
    public String toString() {
        return "Candidate{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", party='" + party + '\'' +
                ", electionId=" + electionId +
                '}';
    }
}