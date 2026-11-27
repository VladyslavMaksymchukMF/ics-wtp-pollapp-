package com.example.pollapp.web;

/**
 * Bean Validation group applied only when creating a poll. Lets the shared {@link PollForm}
 * require at least one question on create while the edit flow (which does not touch questions)
 * skips that constraint.
 */
public interface OnCreate {
}
