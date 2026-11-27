package com.example.pollapp.model;

import jakarta.persistence.*;

/**
 * A predefined choice for a SINGLE_CHOICE / MULTIPLE_CHOICE question. Votes reference an option
 * by its id (stored in {@link Answer#getValue()} — a single id, or a comma-separated list for
 * multiple choice).
 */
@Entity
@Table(name = "options")
public class Option {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "option_text", nullable = false)
    private String text;

    @ManyToOne(optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    public Option() {}

    public Long getId() { return id; }
    public String getText() { return text; }
    public Question getQuestion() { return question; }

    public void setText(String text) { this.text = text; }
    public void setQuestion(Question question) { this.question = question; }
}
