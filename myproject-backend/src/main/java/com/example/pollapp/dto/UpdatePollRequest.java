package com.example.pollapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class UpdatePollRequest {

    @NotBlank
    @Size(max = 200)
    private String title;

    private String description;

    // No @Future here intentionally: the frontend re-sends the existing dueDate when editing
    // title/description, so we cannot reject a currently-past date outright. Instead, PollService.update()
    // validates @Future only when the caller is explicitly setting a NEW date that differs from the current one.
    private LocalDateTime dueDate;

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public LocalDateTime getDueDate() { return dueDate; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setDueDate(LocalDateTime dueDate) { this.dueDate = dueDate; }
}
