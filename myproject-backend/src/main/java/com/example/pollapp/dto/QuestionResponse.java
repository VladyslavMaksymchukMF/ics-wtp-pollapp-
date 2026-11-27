package com.example.pollapp.dto;

import com.example.pollapp.model.AnswerType;

import java.util.ArrayList;
import java.util.List;

public class QuestionResponse {
    private final Long id;
    private final String questionText;
    private final AnswerType answerType;
    private List<OptionResponse> options = new ArrayList<>();

    public QuestionResponse(Long id, String questionText, AnswerType answerType) {
        this.id = id;
        this.questionText = questionText;
        this.answerType = answerType;
    }

    public QuestionResponse(Long id, String questionText, AnswerType answerType, List<OptionResponse> options) {
        this(id, questionText, answerType);
        this.options = options;
    }

    public Long getId() { return id; }
    public String getQuestionText() { return questionText; }
    public AnswerType getAnswerType() { return answerType; }
    public List<OptionResponse> getOptions() { return options; }

    public void setOptions(List<OptionResponse> options) { this.options = options; }
}
