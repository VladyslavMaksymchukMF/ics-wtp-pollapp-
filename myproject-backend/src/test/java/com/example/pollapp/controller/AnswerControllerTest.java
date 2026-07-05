package com.example.pollapp.controller;

import com.example.pollapp.dto.AggregateResultResponse;
import com.example.pollapp.dto.AnswerEntryResponse;
import com.example.pollapp.dto.MyAnswerResponse;
import com.example.pollapp.dto.QuestionResultResponse;
import com.example.pollapp.dto.SubmitAnswerRequest;
import com.example.pollapp.dto.SubmitAnswersRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.service.AnswerService;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AnswerControllerTest {

    @Mock  private AnswerService answerService;
    @InjectMocks private AnswerController answerController;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders
                .standaloneSetup(answerController)
                .setValidator(validator)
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

    // ── POST /api/polls/{id}/answers ──────────────────────────────────────────

    @Test
    void submit_valid_returns201() throws Exception {
        doNothing().when(answerService).submit(eq(1L), anyList(), eq("bob"));

        SubmitAnswerRequest ans = new SubmitAnswerRequest();
        ans.setQuestionId(1L);
        ans.setValue("hello");

        SubmitAnswersRequest req = new SubmitAnswersRequest();
        req.setAnswers(List.of(ans));

        mockMvc.perform(post("/api/polls/1/answers")
                        .with(auth("bob"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }

    @Test
    void submit_notInvited_returns404() throws Exception {
        doThrow(new NotFoundException("Poll not found: 1"))
                .when(answerService).submit(eq(1L), anyList(), eq("stranger"));

        SubmitAnswerRequest ans = new SubmitAnswerRequest();
        ans.setQuestionId(1L);
        ans.setValue("x");

        SubmitAnswersRequest req = new SubmitAnswersRequest();
        req.setAnswers(List.of(ans));

        mockMvc.perform(post("/api/polls/1/answers")
                        .with(auth("stranger"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }

    @Test
    void submit_alreadyAnswered_returns409() throws Exception {
        doThrow(new ConflictException("You have already submitted answers for this poll"))
                .when(answerService).submit(eq(1L), anyList(), eq("bob"));

        SubmitAnswerRequest ans = new SubmitAnswerRequest();
        ans.setQuestionId(1L);
        ans.setValue("x");

        SubmitAnswersRequest req = new SubmitAnswersRequest();
        req.setAnswers(List.of(ans));

        mockMvc.perform(post("/api/polls/1/answers")
                        .with(auth("bob"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You have already submitted answers for this poll"));
    }

    @Test
    void submit_emptyAnswers_returns400() throws Exception {
        SubmitAnswersRequest req = new SubmitAnswersRequest();
        req.setAnswers(List.of()); // @NotEmpty violation

        mockMvc.perform(post("/api/polls/1/answers")
                        .with(auth("bob"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void submit_pollFinished_returns409() throws Exception {
        doThrow(new ConflictException("Poll is already finished"))
                .when(answerService).submit(eq(1L), anyList(), eq("bob"));

        SubmitAnswerRequest ans = new SubmitAnswerRequest();
        ans.setQuestionId(1L);
        ans.setValue("x");

        SubmitAnswersRequest req = new SubmitAnswersRequest();
        req.setAnswers(List.of(ans));

        mockMvc.perform(post("/api/polls/1/answers")
                        .with(auth("bob"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    // ── GET /api/polls/{id}/answers ───────────────────────────────────────────

    @Test
    void results_creator_returns200() throws Exception {
        QuestionResultResponse qr = new QuestionResultResponse(
                1L, "Q1", AnswerType.TEXT,
                List.of(new AnswerEntryResponse("bob", "hello")));
        when(answerService.getResults(1L, "alice")).thenReturn(List.of(qr));

        mockMvc.perform(get("/api/polls/1/answers").with(auth("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].questionText").value("Q1"))
                .andExpect(jsonPath("$[0].answers[0].respondentUsername").value("bob"))
                .andExpect(jsonPath("$[0].answers[0].value").value("hello"));
    }

    @Test
    void results_nonCreator_returns404() throws Exception {
        when(answerService.getResults(1L, "bob"))
                .thenThrow(new NotFoundException("Poll not found: 1"));

        mockMvc.perform(get("/api/polls/1/answers").with(auth("bob")))
                .andExpect(status().isNotFound());
    }

    @Test
    void results_noAnswers_returnsEmptyList() throws Exception {
        QuestionResultResponse qr = new QuestionResultResponse(
                1L, "Q1", AnswerType.TEXT, List.of());
        when(answerService.getResults(1L, "alice")).thenReturn(List.of(qr));

        mockMvc.perform(get("/api/polls/1/answers").with(auth("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].answers").isEmpty());
    }

    // ── GET /api/polls/{id}/my-answers ────────────────────────────────────────

    @Test
    void myAnswers_returns200() throws Exception {
        when(answerService.getMyAnswers(1L, "bob"))
                .thenReturn(List.of(new MyAnswerResponse(1L, "hello")));

        mockMvc.perform(get("/api/polls/1/my-answers").with(auth("bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].questionId").value(1))
                .andExpect(jsonPath("$[0].value").value("hello"));
    }

    @Test
    void myAnswers_notInvited_returns404() throws Exception {
        when(answerService.getMyAnswers(1L, "stranger"))
                .thenThrow(new NotFoundException("Poll not found: 1"));

        mockMvc.perform(get("/api/polls/1/my-answers").with(auth("stranger")))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/polls/{id}/aggregates ────────────────────────────────────────

    @Test
    void aggregates_creator_returns200() throws Exception {
        AggregateResultResponse agg = new AggregateResultResponse(
                1L, "Bool Q", AnswerType.BOOLEAN, 2L, 1L, null);
        when(answerService.getAggregateResults(1L, "alice")).thenReturn(List.of(agg));

        mockMvc.perform(get("/api/polls/1/aggregates").with(auth("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].answerType").value("BOOLEAN"))
                .andExpect(jsonPath("$[0].countYes").value(2))
                .andExpect(jsonPath("$[0].countNo").value(1));
    }

    @Test
    void aggregates_nonCreator_returns404() throws Exception {
        when(answerService.getAggregateResults(1L, "bob"))
                .thenThrow(new NotFoundException("Poll not found: 1"));

        mockMvc.perform(get("/api/polls/1/aggregates").with(auth("bob")))
                .andExpect(status().isNotFound());
    }
}
