package com.example.pollapp.dto;

public class AnswerEntryResponse {

    private final String respondentUsername;
    private final String value;

    public AnswerEntryResponse(String respondentUsername, String value) {
        this.respondentUsername = respondentUsername;
        this.value = value;
    }

    public String getRespondentUsername() { return respondentUsername; }
    public String getValue() { return value; }
}