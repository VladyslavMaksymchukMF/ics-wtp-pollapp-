package com.example.pollapp.dto;

import com.example.pollapp.model.AnswerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class CreateQuestionRequest {

    @NotBlank
    private String questionText;

    @NotNull
    private AnswerType answerType;

    public String getQuestionText() { return questionText; }
    public AnswerType getAnswerType() { return answerType; }

    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public void setAnswerType(AnswerType answerType) { this.answerType = answerType; }
}
