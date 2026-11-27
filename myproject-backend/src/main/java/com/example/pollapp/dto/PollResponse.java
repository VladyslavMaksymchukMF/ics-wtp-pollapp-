package com.example.pollapp.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.List;

public class PollResponse {
    private final Long id;
    private final String title;
    private final String description;
    private final LocalDateTime dueDate;
    private final boolean finished;
    private final boolean closed;        // finished OR past its due date (see Poll.isClosedAt)
    private final boolean isPublic;
    private final String creatorUsername;
    private final List<QuestionResponse> questions;
    private final List<String> invitedUsernames;

    public PollResponse(Long id, String title, String description,
                        LocalDateTime dueDate, boolean finished, boolean closed, boolean isPublic,
                        String creatorUsername,
                        List<QuestionResponse> questions, List<String> invitedUsernames) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
        this.finished = finished;
        this.closed = closed;
        this.isPublic = isPublic;
        this.creatorUsername = creatorUsername;
        this.questions = questions;
        this.invitedUsernames = invitedUsernames;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public LocalDateTime getDueDate() { return dueDate; }
    public boolean isFinished() { return finished; }
    public boolean isClosed() { return closed; }
    @JsonProperty("isPublic")
    public boolean isPublic() { return isPublic; }
    public String getCreatorUsername() { return creatorUsername; }
    public List<QuestionResponse> getQuestions() { return questions; }
    public List<String> getInvitedUsernames() { return invitedUsernames; }
}