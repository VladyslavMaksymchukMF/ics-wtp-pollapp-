package com.example.pollapp.web;

import com.example.pollapp.dto.OptionCount;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.QuestionResultView;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ResultsWebControllerTest {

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

        mvc = MockMvcBuilders.standaloneSetup(new ResultsWebController(pollService, answerService))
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

    @Test
    void resultsRender() throws Exception {
        PollResponse poll = new PollResponse(1L, "Colour", "d", null, false, false, true, "alice", List.of(), List.of());
        QuestionResultView v = new QuestionResultView(10L, "Pick one", AnswerType.SINGLE_CHOICE, 3);
        v.setOptions(List.of(new OptionCount("A", 2, 66), new OptionCount("B", 1, 33)));
        when(pollService.getById(1L, "alice")).thenReturn(poll);
        when(answerService.getPollResults(1L, "alice")).thenReturn(List.of(v));

        mvc.perform(get("/polls/1/results"))
                .andExpect(status().isOk())
                .andExpect(view().name("polls/results"))
                .andExpect(content().string(containsString("Pick one")));
    }

    @Test
    void resultsNotAvailableRedirectsToVote() throws Exception {
        PollResponse poll = new PollResponse(1L, "Colour", "d", null, false, false, true, "carol", List.of(), List.of());
        when(pollService.getById(1L, "alice")).thenReturn(poll);
        when(answerService.getPollResults(1L, "alice"))
                .thenThrow(new ConflictException("Results are available after you vote or after the poll closes"));

        mvc.perform(get("/polls/1/results"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1/vote"))
                .andExpect(flash().attributeExists("error"));
    }
}
