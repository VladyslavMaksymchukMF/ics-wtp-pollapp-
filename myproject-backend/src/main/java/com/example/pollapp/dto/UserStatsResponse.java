package com.example.pollapp.dto;

public class UserStatsResponse {
    private final long createdCount;
    private final long participatedCount;

    public UserStatsResponse(long createdCount, long participatedCount) {
        this.createdCount = createdCount;
        this.participatedCount = participatedCount;
    }

    public long getCreatedCount() { return createdCount; }
    public long getParticipatedCount() { return participatedCount; }
}
