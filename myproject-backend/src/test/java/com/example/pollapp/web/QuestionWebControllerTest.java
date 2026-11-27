package com.example.pollapp.web;

import com.example.pollapp.dto.QuestionResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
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
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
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

class QuestionWebControllerTest {

    private MockMvc mvc;
    private final PollService pollService = mock(PollService.class);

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

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mvc = MockMvcBuilders.standaloneSetup(new QuestionWebController(pollService))
                .setViewResolvers(viewResolver)
                .setValidator(validator)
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
    void newFormRenders() throws Exception {
        mvc.perform(get("/polls/1/questions/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("questions/form"))
                .andExpect(content().string(containsString("Add question")));
    }

    @Test
    void createValidRedirectsToPoll() throws Exception {
        when(pollService.addQuestion(eq(1L), eq("Q1"), eq(AnswerType.TEXT), anyList(), eq("alice")))
                .thenReturn(new QuestionResponse(5L, "Q1", AnswerType.TEXT));

        mvc.perform(post("/polls/1/questions")
                        .param("questionText", "Q1")
                        .param("answerType", "TEXT"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).addQuestion(eq(1L), eq("Q1"), eq(AnswerType.TEXT), anyList(), eq("alice"));
    }

    @Test
    void createBlankTextReRendersForm() throws Exception {
        mvc.perform(post("/polls/1/questions")
                        .param("questionText", "")
                        .param("answerType", "TEXT"))
                .andExpect(status().isOk())
                .andExpect(view().name("questions/form"))
                .andExpect(model().attributeHasFieldErrors("questionForm", "questionText"));
        verify(pollService, never()).addQuestion(any(), any(), any(), anyList(), any());
    }

    @Test
    void editFormRenders() throws Exception {
        when(pollService.getQuestion(1L, 5L, "alice"))
                .thenReturn(new QuestionResponse(5L, "Q1", AnswerType.NUMERIC));

        mvc.perform(get("/polls/1/questions/5/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("questions/form"))
                .andExpect(content().string(containsString("Edit question")));
    }

    @Test
    void updateValidRedirectsToPoll() throws Exception {
        mvc.perform(post("/polls/1/questions/5")
                        .param("questionText", "Changed")
                        .param("answerType", "BOOLEAN"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).updateQuestion(eq(1L), eq(5L), eq("Changed"), eq(AnswerType.BOOLEAN), anyList(), eq("alice"));
    }

    @Test
    void deleteRedirectsToPoll() throws Exception {
        mvc.perform(post("/polls/1/questions/5/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).deleteQuestion(1L, 5L, "alice");
    }

    @Test
    void deleteLastQuestionConflictRedirectsWithError() throws Exception {
        doThrow(new ConflictException("A poll must keep at least one question"))
                .when(pollService).deleteQuestion(1L, 5L, "alice");

        mvc.perform(post("/polls/1/questions/5/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void createOnAnsweredPollRedirectsWithError() throws Exception {
        doThrow(new ConflictException("Cannot change questions after answers have been submitted"))
                .when(pollService).addQuestion(eq(1L), any(), any(), anyList(), eq("alice"));

        mvc.perform(post("/polls/1/questions")
                        .param("questionText", "Q3")
                        .param("answerType", "TEXT"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void updateOnAnsweredPollRedirectsWithError() throws Exception {
        doThrow(new ConflictException("Cannot change questions after answers have been submitted"))
                .when(pollService).updateQuestion(eq(1L), eq(5L), any(), any(), anyList(), eq("alice"));

        mvc.perform(post("/polls/1/questions/5")
                        .param("questionText", "X")
                        .param("answerType", "TEXT"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void missingQuestionRendersNotFound() throws Exception {
        when(pollService.getQuestion(1L, 99L, "alice"))
                .thenThrow(new NotFoundException("Question not found: 99"));

        mvc.perform(get("/polls/1/questions/99/edit"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/not-found"));
    }
}
