package com.example.pollapp.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Form-backing bean for the Thymeleaf create/edit pages. Server-side validated with {@code @Valid}
 * + {@code BindingResult} so errors render next to each field. Questions are only required on
 * create ({@link OnCreate} group); the edit flow does not modify questions.
 */
public class PollForm {

    @NotBlank(message = "Title must not be blank")
    @Size(max = 200, message = "Title must be at most 200 characters")
    private String title;

    private String description;

    // Only enforced on create. On edit the form pre-fills the existing (possibly past) due date,
    // and PollService.update permits re-sending it unchanged — so @Future must not fire there.
    @Future(message = "Due date must be in the future", groups = OnCreate.class)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime dueDate;

    private boolean publicPoll = false;

    @NotEmpty(message = "Add at least one question", groups = OnCreate.class)
    @Valid
    private List<QuestionForm> questions = new ArrayList<>();

    // Usernames ticked in the invite list at creation time (private polls; any number). Create only.
    private List<String> invitees = new ArrayList<>();

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public LocalDateTime getDueDate() { return dueDate; }
    public boolean isPublicPoll() { return publicPoll; }
    public List<QuestionForm> getQuestions() { return questions; }
    public List<String> getInvitees() { return invitees; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setDueDate(LocalDateTime dueDate) { this.dueDate = dueDate; }
    public void setPublicPoll(boolean publicPoll) { this.publicPoll = publicPoll; }
    public void setQuestions(List<QuestionForm> questions) { this.questions = questions; }
    public void setInvitees(List<String> invitees) { this.invitees = invitees; }
}
