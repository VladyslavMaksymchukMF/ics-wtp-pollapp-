package com.example.pollapp.dto;

import jakarta.validation.constraints.NotBlank;

public class InviteRequest {

    @NotBlank
    private String username;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
}