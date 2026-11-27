package com.example.pollapp.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public class CreatePollRequest {

    @NotBlank
    @Size(max = 200)
    private String title;

    private String description;

    @Future
    private LocalDateTime dueDate;

    @NotEmpty
    @Valid
    private List<CreateQuestionRequest> questions;

    private boolean isPublic = false;

    // Usernames to invite at creation time (optional; resolved by the service, no limit on count).
    private List<String> invitees;

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public LocalDateTime getDueDate() { return dueDate; }
    public List<CreateQuestionRequest> getQuestions() { return questions; }
    public boolean isPublic() { return isPublic; }
    public List<String> getInvitees() { return invitees; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setDueDate(LocalDateTime dueDate) { this.dueDate = dueDate; }
    public void setQuestions(List<CreateQuestionRequest> questions) { this.questions = questions; }
    public void setPublic(boolean isPublic) { this.isPublic = isPublic; }
    public void setInvitees(List<String> invitees) { this.invitees = invitees; }
}
