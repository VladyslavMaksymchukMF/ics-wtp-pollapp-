package com.example.pollapp.config;

import com.example.pollapp.service.PollService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically closes polls whose due date has passed, so an expired poll is actually marked
 * {@code finished} (not just blocked from new votes). Runs once a minute.
 */
@Component
public class PollScheduler {

    private static final Logger log = LoggerFactory.getLogger(PollScheduler.class);

    private final PollService pollService;

    public PollScheduler(PollService pollService) {
        this.pollService = pollService;
    }

    @Scheduled(fixedRate = 60_000)
    public void closeExpiredPolls() {
        int closed = pollService.closeExpiredPolls();
        if (closed > 0) {
            log.info("Auto-closed {} expired poll(s)", closed);
        }
    }
}
