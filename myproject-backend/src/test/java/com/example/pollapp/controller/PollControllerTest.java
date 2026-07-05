package com.example.pollapp.controller;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.CreateQuestionRequest;
import com.example.pollapp.dto.InviteRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.QuestionResponse;
import com.example.pollapp.dto.UpdatePollRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.service.PollService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class PollControllerTest {

    @Mock  private PollService pollService;
    @InjectMocks private PollController pollController;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    private PollResponse samplePoll;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders
                .standaloneSetup(pollController)
                .setValidator(validator)
                .setControllerAdvice(new GlobalExceptionHandler())
                // standalone MockMvc does not register Spring Security's resolver for
                // @AuthenticationPrincipal parameters — without it every request fails with 500
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        samplePoll = new PollResponse(
                1L, "My Poll", "Desc",
                LocalDateTime.now().plusDays(7), false, false, "alice",
                List.of(new QuestionResponse(1L, "Q1", AnswerType.TEXT)),
                List.of()
        );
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

    // ── GET /api/polls ────────────────────────────────────────────────────────

    @Test
    void list_returns200WithPolls() throws Exception {
        when(pollService.listByCreator("alice")).thenReturn(List.of(samplePoll));

        mockMvc.perform(get("/api/polls").with(auth("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("My Poll"));
    }

    @Test
    void list_emptyList_returns200() throws Exception {
        when(pollService.listByCreator("alice")).thenReturn(List.of());

        mockMvc.perform(get("/api/polls").with(auth("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/polls/invited ────────────────────────────────────────────────

    @Test
    void invited_returns200WithPolls() throws Exception {
        when(pollService.listInvited("bob")).thenReturn(List.of(samplePoll));

        mockMvc.perform(get("/api/polls/invited").with(auth("bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("My Poll"));
    }

    // ── GET /api/polls/public ─────────────────────────────────────────────────

    @Test
    void publicPolls_returns200WithPolls() throws Exception {
        PollResponse publicPoll = new PollResponse(
                2L, "Open Poll", "Anyone can answer",
                LocalDateTime.now().plusDays(3), false, true, "alice",
                List.of(), List.of());
        when(pollService.listPublic("bob")).thenReturn(List.of(publicPoll));

        mockMvc.perform(get("/api/polls/public").with(auth("bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Open Poll"))
                .andExpect(jsonPath("$[0].isPublic").value(true));
    }

    @Test
    void publicPolls_none_returnsEmptyList() throws Exception {
        when(pollService.listPublic("bob")).thenReturn(List.of());

        mockMvc.perform(get("/api/polls/public").with(auth("bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/polls/{id} ───────────────────────────────────────────────────

    @Test
    void getById_found_returns200() throws Exception {
        when(pollService.getById(1L, "alice")).thenReturn(samplePoll);

        mockMvc.perform(get("/api/polls/1").with(auth("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.creatorUsername").value("alice"));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        when(pollService.getById(99L, "alice")).thenThrow(new NotFoundException("Poll not found: 99"));

        mockMvc.perform(get("/api/polls/99").with(auth("alice")))
                .andExpect(status().isNotFound());
    }

    // ── POST /api/polls ───────────────────────────────────────────────────────

    @Test
    void create_valid_returns201() throws Exception {
        when(pollService.create(any(), eq("alice"))).thenReturn(samplePoll);

        CreateQuestionRequest q = new CreateQuestionRequest();
        q.setQuestionText("What is your name?");
        q.setAnswerType(AnswerType.TEXT);

        CreatePollRequest req = new CreatePollRequest();
        req.setTitle("My Poll");
        req.setDueDate(LocalDateTime.now().plusDays(5));
        req.setQuestions(List.of(q));

        mockMvc.perform(post("/api/polls")
                        .with(auth("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("My Poll"));
    }

    @Test
    void create_missingTitle_returns400() throws Exception {
        CreateQuestionRequest q = new CreateQuestionRequest();
        q.setQuestionText("Q");
        q.setAnswerType(AnswerType.TEXT);

        CreatePollRequest req = new CreatePollRequest();
        req.setQuestions(List.of(q)); // title missing

        mockMvc.perform(post("/api/polls")
                        .with(auth("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_duplicateTitle_returns409() throws Exception {
        when(pollService.create(any(), eq("alice")))
                .thenThrow(new ConflictException("Poll with this title already exists"));

        CreateQuestionRequest q = new CreateQuestionRequest();
        q.setQuestionText("Q");
        q.setAnswerType(AnswerType.TEXT);

        CreatePollRequest req = new CreatePollRequest();
        req.setTitle("Taken");
        req.setQuestions(List.of(q));

        mockMvc.perform(post("/api/polls")
                        .with(auth("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    // ── PUT /api/polls/{id} ───────────────────────────────────────────────────

    @Test
    void update_valid_returns200() throws Exception {
        when(pollService.update(eq(1L), any(), eq("alice"))).thenReturn(samplePoll);

        UpdatePollRequest req = new UpdatePollRequest();
        req.setTitle("Updated");

        mockMvc.perform(put("/api/polls/1")
                        .with(auth("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());
    }

    @Test
    void update_finishedPoll_returns409() throws Exception {
        when(pollService.update(eq(1L), any(), eq("alice")))
                .thenThrow(new ConflictException("Cannot update a finished poll"));

        UpdatePollRequest req = new UpdatePollRequest();
        req.setTitle("X");

        mockMvc.perform(put("/api/polls/1")
                        .with(auth("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    // ── POST /api/polls/{id}/invites ──────────────────────────────────────────

    @Test
    void invite_valid_returns200() throws Exception {
        PollResponse withInvite = new PollResponse(
                1L, "My Poll", "Desc", null, false, false, "alice",
                List.of(), List.of("bob"));
        when(pollService.invite(1L, "bob", "alice")).thenReturn(withInvite);

        InviteRequest req = new InviteRequest();
        req.setUsername("bob");

        mockMvc.perform(post("/api/polls/1/invites")
                        .with(auth("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitedUsernames[0]").value("bob"));
    }

    @Test
    void invite_limitExceeded_returns409() throws Exception {
        when(pollService.invite(eq(1L), any(), eq("alice")))
                .thenThrow(new ConflictException("Cannot invite more than 3 users"));

        InviteRequest req = new InviteRequest();
        req.setUsername("extra");

        mockMvc.perform(post("/api/polls/1/invites")
                        .with(auth("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    // ── DELETE /api/polls/{id}/invites/{username} ─────────────────────────────

    @Test
    void removeInvite_valid_returns200() throws Exception {
        when(pollService.removeInvite(1L, "bob", "alice")).thenReturn(samplePoll);

        mockMvc.perform(delete("/api/polls/1/invites/bob")
                        .with(auth("alice")))
                .andExpect(status().isOk());
    }

    // ── POST /api/polls/{id}/finish ───────────────────────────────────────────

    @Test
    void finish_valid_returns200WithFinishedTrue() throws Exception {
        PollResponse finished = new PollResponse(
                1L, "My Poll", "Desc", null, true, false, "alice", List.of(), List.of());
        when(pollService.finish(1L, "alice")).thenReturn(finished);

        mockMvc.perform(post("/api/polls/1/finish")
                        .with(auth("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finished").value(true));
    }

    @Test
    void finish_alreadyFinished_returns409() throws Exception {
        when(pollService.finish(1L, "alice"))
                .thenThrow(new ConflictException("Poll is already finished"));

        mockMvc.perform(post("/api/polls/1/finish")
                        .with(auth("alice")))
                .andExpect(status().isConflict());
    }
}
