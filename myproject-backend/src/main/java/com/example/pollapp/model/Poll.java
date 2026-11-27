package com.example.pollapp.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "polls", uniqueConstraints =
        @UniqueConstraint(name = "uk_poll_creator_title", columnNames = {"creator_id", "title"}))
public class Poll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Title is unique per creator (not globally), enforced by the composite constraint above.
    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Stored as a UTC instant so the deadline is unambiguous regardless of time zone.
    private Instant dueDate;

    @Column(nullable = false)
    private boolean finished = false;

    @Column(nullable = false)
    private boolean isPublic = false;

    @ManyToOne(optional = false)
    @JoinColumn(name = "creator_id", nullable = false)
    private User creator;

    @OneToMany(mappedBy = "poll", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Question> questions = new ArrayList<>();

    @ManyToMany
    @JoinTable(
        name = "poll_invited_users",
        joinColumns = @JoinColumn(name = "poll_id"),
        inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private Set<User> invitedUsers = new HashSet<>();

    public Poll() {}

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Instant getDueDate() { return dueDate; }
    public boolean isFinished() { return finished; }
    public boolean isPublic() { return isPublic; }
    public User getCreator() { return creator; }
    public List<Question> getQuestions() { return questions; }
    public Set<User> getInvitedUsers() { return invitedUsers; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setDueDate(Instant dueDate) { this.dueDate = dueDate; }
    public void setFinished(boolean finished) { this.finished = finished; }
    public void setPublic(boolean isPublic) { this.isPublic = isPublic; }
    public void setCreator(User creator) { this.creator = creator; }
    public void setQuestions(List<Question> questions) { this.questions = questions; }
    public void setInvitedUsers(Set<User> invitedUsers) { this.invitedUsers = invitedUsers; }

    /**
     * Canonical "closed" definition shared by the dashboard cards and the results-visibility
     * policy: a poll is closed once it is explicitly finished or its due date has passed. Keeping
     * it here avoids the predicate drifting between the places that need it.
     */
    public boolean isClosedAt(Instant now) {
        return finished || (dueDate != null && dueDate.isBefore(now));
    }
}