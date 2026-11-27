package com.example.pollapp.web;

import com.example.pollapp.dto.OptionResponse;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.QuestionResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.service.AnswerService;
import com.example.pollapp.service.PollService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.extras.springsecurity6.dialect.SpringSecurityDialect;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class VoteWebControllerTest {

    private MockMvc mvc;
    private final PollService pollService = mock(PollService.class);
    private final AnswerService answerService = mock(AnswerService.class);

    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");

        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        engine.addDialect(new SpringSecurityDialect());
        org.springframework.context.support.ResourceBundleMessageSource messageSource =
                new org.springframework.context.support.ResourceBundleMessageSource();
        messageSource.setBasename("messages");
        messageSource.setDefaultEncoding("UTF-8");
        engine.setTemplateEngineMessageSource(messageSource);

        ThymeleafViewResolver viewResolver = new ThymeleafViewResolver();
        viewResolver.setTemplateEngine(engine);
        viewResolver.setCharacterEncoding("UTF-8");

        mvc = MockMvcBuilders.standaloneSetup(new VoteWebController(pollService, answerService))
                .setViewResolvers(viewResolver)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new WebModelAdvice())
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        User.withUsername("alice").password("x").authorities("ROLE_USER").build(),
                        null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /** Poll created by "carol", public, open, one single-choice question. */
    private PollResponse votablePoll() {
        QuestionResponse q = new QuestionResponse(10L, "Pick one", AnswerType.SINGLE_CHOICE,
                List.of(new OptionResponse(100L, "A"), new OptionResponse(101L, "B")));
        return new PollResponse(1L, "Colour", "pick", null, false, false, true, "carol", List.of(q), List.of());
    }

    @Test
    void voteFormRenders() throws Exception {
        when(pollService.getById(1L, "alice")).thenReturn(votablePoll());
        when(answerService.hasAnswered(1L, "alice")).thenReturn(false);

        mvc.perform(get("/polls/1/vote"))
                .andExpect(status().isOk())
                .andExpect(view().name("polls/vote"))
                .andExpect(content().string(containsString("Pick one")));
    }

    @Test
    void creatorRedirectedToDetail() throws Exception {
        PollResponse ownPoll = new PollResponse(1L, "Colour", "d", null, false, false, true, "alice", List.of(), List.of());
        when(pollService.getById(1L, "alice")).thenReturn(ownPoll);

        mvc.perform(get("/polls/1/vote"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
    }

    @Test
    void alreadyAnsweredRedirectsToResults() throws Exception {
        when(pollService.getById(1L, "alice")).thenReturn(votablePoll());
        when(answerService.hasAnswered(1L, "alice")).thenReturn(true);

        mvc.perform(get("/polls/1/vote"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1/results"));
    }

    @Test
    void submitRedirectsToResults() throws Exception {
        when(pollService.getById(1L, "alice")).thenReturn(votablePoll());

        mvc.perform(post("/polls/1/vote").param("q_10", "100"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1/results"));
        verify(answerService).submit(eq(1L), anyList(), eq("alice"));
    }

    @Test
    void submitConflictReRendersFormKeepingAnswers() throws Exception {
        when(pollService.getById(1L, "alice")).thenReturn(votablePoll());
        doThrow(new ConflictException("Answer every question"))
                .when(answerService).submit(eq(1L), anyList(), eq("alice"));

        mvc.perform(post("/polls/1/vote").param("q_10", "100"))
                .andExpect(status().isOk())
                .andExpect(view().name("polls/vote"))
                .andExpect(content().string(containsString("Answer every question")))
                // the previously selected option is re-checked, so the user's input is not lost
                .andExpect(content().string(containsString("checked")));
    }
}
