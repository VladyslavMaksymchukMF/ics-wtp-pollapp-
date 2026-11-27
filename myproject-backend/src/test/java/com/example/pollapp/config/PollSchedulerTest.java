package com.example.pollapp.config;

import com.example.pollapp.service.PollService;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class PollSchedulerTest {

    private final PollService pollService = mock(PollService.class);
    private final PollScheduler scheduler = new PollScheduler(pollService);

    @Test
    void closeExpiredPolls_whenSomeClosed_delegatesAndLogs() {
        when(pollService.closeExpiredPolls()).thenReturn(3);
        scheduler.closeExpiredPolls();
        verify(pollService).closeExpiredPolls();
    }

    @Test
    void closeExpiredPolls_whenNoneClosed_stillDelegates() {
        when(pollService.closeExpiredPolls()).thenReturn(0);
        scheduler.closeExpiredPolls();
        verify(pollService).closeExpiredPolls();
    }
}
