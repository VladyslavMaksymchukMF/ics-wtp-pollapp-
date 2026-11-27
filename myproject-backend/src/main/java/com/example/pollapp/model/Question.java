package com.example.pollapp.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "questions")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "question_text", nullable = false)
    private String questionText;

    @Enumerated(EnumType.STRING)
    @Column(name = "answer_type", nullable = false)
    private AnswerType answerType;

    @ManyToOne(optional = false)
    @JoinColumn(name = "poll_id", nullable = false)
    private Poll poll;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Option> options = new ArrayList<>();

    public Question() {}

    public Long getId() { return id; }
    public String getQuestionText() { return questionText; }
    public AnswerType getAnswerType() { return answerType; }
    public Poll getPoll() { return poll; }
    public List<Option> getOptions() { return options; }

    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public void setAnswerType(AnswerType answerType) { this.answerType = answerType; }
    public void setPoll(Poll poll) { this.poll = poll; }
    public void setOptions(List<Option> options) { this.options = options; }
}
