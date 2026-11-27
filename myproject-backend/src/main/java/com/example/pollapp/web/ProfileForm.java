package com.example.pollapp.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Form-backing bean for editing the current user's profile. The username is immutable; the
 * password is optional (left blank = unchanged).
 */
public class ProfileForm {

    @NotBlank(message = "Email must not be blank")
    @Email(message = "Enter a valid email")
    private String email;

    private String newPassword;

    public String getEmail() { return email; }
    public String getNewPassword() { return newPassword; }

    public void setEmail(String email) { this.email = email; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
}
