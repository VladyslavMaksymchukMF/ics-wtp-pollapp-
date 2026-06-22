package com.example.pollapp.model;

import jakarta.persistence.*;

@Entity
@Table(name = "answers", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"question_id", "respondent_id"})
})
public class Answer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @ManyToOne(optional = false)
    @JoinColumn(name = "respondent_id", nullable = false)
    private User respondent;

    @Column(name = "answer_value", nullable = false)
    private String value;

    public Answer() {}

    public Long getId() { return id; }
    public Question getQuestion() { return question; }
    public User getRespondent() { return respondent; }
    public String getValue() { return value; }

    public void setQuestion(Question question) { this.question = question; }
    public void setRespondent(User respondent) { this.respondent = respondent; }
    public void setValue(String value) { this.value = value; }
}