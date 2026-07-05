package com.example.pollapp.controller;

import com.example.pollapp.dto.PollSummaryResponse;
import com.example.pollapp.repository.AnswerRepository;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.service.PollService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock private PollRepository pollRepository;
    @Mock private AnswerRepository answerRepository;
    @Mock private PollService pollService;

    @InjectMocks
    private UserController userController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(userController)
                .setControllerAdvice(new GlobalExceptionHandler())
                // standalone MockMvc does not register Spring Security's resolver for
                // @AuthenticationPrincipal parameters — without it every request fails with 500
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Populates SecurityContextHolder so that AuthenticationPrincipalArgumentResolver can
     * resolve @AuthenticationPrincipal (spring-security-test's authentication() post-processor
     * only stores the context in the request, which standalone MockMvc never reads).
     */
    private RequestPostProcessor auth(String username) {
        User principal = new User(username, "", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        return request -> {
            SecurityContextHolder.getContext().setAuthentication(token);
            return request;
        };
    }

    // ── GET /api/users/me/stats ───────────────────────────────────────────────

    @Test
    void myStats_returns200WithCounts() throws Exception {
        when(pollRepository.countByCreator_Username("alice")).thenReturn(4L);
        when(answerRepository.countDistinctPollsByRespondentUsername("alice")).thenReturn(2L);

        mockMvc.perform(get("/api/users/me/stats").with(auth("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(4))
                .andExpect(jsonPath("$.participatedCount").value(2));
    }

    @Test
    void myStats_newUser_returnsZeroCounts() throws Exception {
        when(pollRepository.countByCreator_Username("bob")).thenReturn(0L);
        when(answerRepository.countDistinctPollsByRespondentUsername("bob")).thenReturn(0L);

        mockMvc.perform(get("/api/users/me/stats").with(auth("bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(0))
                .andExpect(jsonPath("$.participatedCount").value(0));
    }

    // ── GET /api/users/me/polls/answered ─────────────────────────────────────

    @Test
    void myAnsweredPolls_returns200WithSummaries() throws Exception {
        PollSummaryResponse summary = new PollSummaryResponse(
                7L, "Answered Poll", LocalDateTime.now().plusDays(3), true, "alice");
        when(pollService.listAnsweredByUser("bob")).thenReturn(List.of(summary));

        mockMvc.perform(get("/api/users/me/polls/answered").with(auth("bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].title").value("Answered Poll"))
                .andExpect(jsonPath("$[0].finished").value(true))
                .andExpect(jsonPath("$[0].creatorUsername").value("alice"));
    }

    @Test
    void myAnsweredPolls_none_returnsEmptyList() throws Exception {
        when(pollService.listAnsweredByUser("bob")).thenReturn(List.of());

        mockMvc.perform(get("/api/users/me/polls/answered").with(auth("bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}