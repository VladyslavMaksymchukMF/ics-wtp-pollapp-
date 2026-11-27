package com.example.pollapp.dto;

import java.time.LocalDateTime;

/**
 * Enriched poll row for the dashboard: on top of the basics it carries the question/response
 * counts and a human-readable deadline label.
 */
public class PollCardView {
    private final Long id;
    private final String title;
    private final LocalDateTime dueDate;
    private final boolean finished;
    private final boolean closed;        // finished OR past its due date
    private final boolean isPublic;
    private final String creatorUsername;
    private final int questionCount;
    private final long responseCount;
    private final String dueLabel;       // "No deadline" / "Closes in 3 days" / "Closed"

    public PollCardView(Long id, String title, LocalDateTime dueDate, boolean finished, boolean closed,
                        boolean isPublic, String creatorUsername, int questionCount, long responseCount,
                        String dueLabel) {
        this.id = id;
        this.title = title;
        this.dueDate = dueDate;
        this.finished = finished;
        this.closed = closed;
        this.isPublic = isPublic;
        this.creatorUsername = creatorUsername;
        this.questionCount = questionCount;
        this.responseCount = responseCount;
        this.dueLabel = dueLabel;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public LocalDateTime getDueDate() { return dueDate; }
    public boolean isFinished() { return finished; }
    public boolean isClosed() { return closed; }
    public boolean isPublic() { return isPublic; }
    public String getCreatorUsername() { return creatorUsername; }
    public int getQuestionCount() { return questionCount; }
    public long getResponseCount() { return responseCount; }
    public String getDueLabel() { return dueLabel; }
}
