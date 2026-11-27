package com.example.pollapp.dto;

/**
 * Projection for grouped "count per poll" queries (questions per poll, respondents per poll),
 * used to enrich the dashboard cards without a per-row query.
 */
public interface PollCount {
    Long getPollId();
    long getCnt();
}
