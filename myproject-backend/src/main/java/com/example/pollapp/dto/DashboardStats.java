package com.example.pollapp.dto;

/** Top-of-dashboard summary counters for the signed-in user. */
public class DashboardStats {
    private final long created;
    private final long openCreated;
    private final long closedCreated;
    private final long voted;
    private final long pendingInvites;

    public DashboardStats(long created, long openCreated, long closedCreated, long voted, long pendingInvites) {
        this.created = created;
        this.openCreated = openCreated;
        this.closedCreated = closedCreated;
        this.voted = voted;
        this.pendingInvites = pendingInvites;
    }

    public long getCreated() { return created; }
    public long getOpenCreated() { return openCreated; }
    public long getClosedCreated() { return closedCreated; }
    public long getVoted() { return voted; }
    public long getPendingInvites() { return pendingInvites; }
}
