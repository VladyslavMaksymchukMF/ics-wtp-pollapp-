package com.example.pollapp.dto;

import com.example.pollapp.model.AnswerType;

public class QuestionResponse {
    private final Long id;
    private final String questionText;
    private final AnswerType answerType;

    public QuestionResponse(Long id, String questionText, AnswerType answerType) {
        this.id = id;
        this.questionText = questionText;
        this.answerType = answerType;
    }

    public Long getId() { return id; }
    public String getQuestionText() { return questionText; }
    public AnswerType getAnswerType() { return answerType; }
}
