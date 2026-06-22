package com.example.pollapp.dto;

public class MyAnswerResponse {

    private final Long questionId;
    private final String value;

    public MyAnswerResponse(Long questionId, String value) {
        this.questionId = questionId;
        this.value = value;
    }

    public Long getQuestionId() { return questionId; }
    public String getValue() { return value; }
}