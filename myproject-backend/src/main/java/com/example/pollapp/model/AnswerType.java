package com.example.pollapp.model;

public enum AnswerType {
    TEXT, BOOLEAN, NUMERIC, SINGLE_CHOICE, MULTIPLE_CHOICE;

    public boolean isChoice() {
        return this == SINGLE_CHOICE || this == MULTIPLE_CHOICE;
    }
}
