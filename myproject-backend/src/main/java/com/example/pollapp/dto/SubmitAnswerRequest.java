package com.example.pollapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class SubmitAnswerRequest {

    @NotNull
    private Long questionId;

    @NotBlank
    private String value;

    public Long getQuestionId() { return questionId; }
    public String getValue() { return value; }

    public void setQuestionId(Long questionId) { this.questionId = questionId; }
    public void setValue(String value) { this.value = value; }
}