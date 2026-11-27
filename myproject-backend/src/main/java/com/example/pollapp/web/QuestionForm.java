package com.example.pollapp.web;

import com.example.pollapp.model.AnswerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class QuestionForm {

    @NotBlank(message = "Question text must not be blank")
    private String questionText;

    @NotNull(message = "Choose an answer type")
    private AnswerType answerType = AnswerType.TEXT;

    /** Options for choice questions, one per line (ignored for other types). */
    private String optionsText = "";

    public String getQuestionText() { return questionText; }
    public AnswerType getAnswerType() { return answerType; }
    public String getOptionsText() { return optionsText; }

    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public void setAnswerType(AnswerType answerType) { this.answerType = answerType; }
    public void setOptionsText(String optionsText) { this.optionsText = optionsText; }

    /** Splits {@link #optionsText} into trimmed, non-blank option labels. */
    public List<String> optionsAsList() {
        if (optionsText == null || optionsText.isBlank()) {
            return List.of();
        }
        return Arrays.stream(optionsText.split("\\R"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
