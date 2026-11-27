package com.example.pollapp.dto;

/**
 * One of the current user's own submitted answers, formatted for display on the results page:
 * choice option ids are resolved to their text and booleans to Yes/No.
 */
public class MyAnswerView {
    private final String questionText;
    private final String displayValue;

    public MyAnswerView(String questionText, String displayValue) {
        this.questionText = questionText;
        this.displayValue = displayValue;
    }

    public String getQuestionText() { return questionText; }
    public String getDisplayValue() { return displayValue; }
}
