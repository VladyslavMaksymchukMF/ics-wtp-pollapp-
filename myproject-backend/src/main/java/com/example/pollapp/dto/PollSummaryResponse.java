package com.example.pollapp.dto;

import java.time.LocalDateTime;

public class PollSummaryResponse {
    private final Long id;
    private final String title;
    private final LocalDateTime dueDate;
    private final boolean finished;
    private final String creatorUsername;

    public PollSummaryResponse(Long id, String title, LocalDateTime dueDate,
                               boolean finished, String creatorUsername) {
        this.id = id;
        this.title = title;
        this.dueDate = dueDate;
        this.finished = finished;
        this.creatorUsername = creatorUsername;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public LocalDateTime getDueDate() { return dueDate; }
    public boolean isFinished() { return finished; }
    public String getCreatorUsername() { return creatorUsername; }
}