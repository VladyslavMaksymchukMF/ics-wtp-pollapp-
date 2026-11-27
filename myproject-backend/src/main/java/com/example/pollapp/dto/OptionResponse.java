package com.example.pollapp.dto;

public class OptionResponse {
    private final Long id;
    private final String text;

    public OptionResponse(Long id, String text) {
        this.id = id;
        this.text = text;
    }

    public Long getId() { return id; }
    public String getText() { return text; }
}
