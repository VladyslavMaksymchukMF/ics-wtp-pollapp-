package com.example.pollapp.dto;

import com.example.pollapp.model.AnswerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.ArrayList;
import java.util.List;

public class CreateQuestionRequest {

    @NotBlank
    private String questionText;

    @NotNull
    private AnswerType answerType;

    // Only used for SINGLE_CHOICE / MULTIPLE_CHOICE questions; ignored for other types.
    private List<String> options = new ArrayList<>();

    public String getQuestionText() { return questionText; }
    public AnswerType getAnswerType() { return answerType; }
    public List<String> getOptions() { return options; }

    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public void setAnswerType(AnswerType answerType) { this.answerType = answerType; }
    public void setOptions(List<String> options) { this.options = options; }
}
