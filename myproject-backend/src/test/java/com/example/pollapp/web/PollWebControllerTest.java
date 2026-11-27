package com.example.pollapp.web;

import com.example.pollapp.dto.DashboardStats;
import com.example.pollapp.dto.PollCardView;
import com.example.pollapp.dto.PollResponse;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Renders the real Thymeleaf templates through a standalone MockMvc (same approach as the other
 * controller tests, with a Thymeleaf view resolver added) so template/fragment errors surface,
 * and verifies the CRUD flow of the server-rendered poll pages.
 */
class PollWebControllerTest {

    private MockMvc mvc;
    private final PollService pollService = mock(PollService.class);
    private final com.example.pollapp.service.UserService userService = mock(com.example.pollapp.service.UserService.class);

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

        mvc = MockMvcBuilders.standaloneSetup(new PollWebController(pollService, userService))
                .setViewResolvers(viewResolver)
                .setValidator(validator)
                .setCustomArgumentResolvers(
                        new AuthenticationPrincipalArgumentResolver(),
                        new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new WebModelAdvice())
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        User.withUsername("alice").password("x").authorities("ROLE_USER").build(),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private PollResponse samplePoll() {
        return new PollResponse(1L, "Favourite colour", "pick one", null, false, false, false,
                "alice", List.of(new QuestionResponse(10L, "Colour?", AnswerType.TEXT)), List.of());
    }

    @Test
    void listRendersPolls() throws Exception {
        PollCardView card = new PollCardView(
                1L, "Favourite colour", null, false, false, false, "alice", 2, 5, "No deadline");
        when(pollService.dashboardStats("alice")).thenReturn(new DashboardStats(1, 1, 0, 0, 0));
        when(pollService.listMyPollCards(eq("alice"), any(Pageable.class), any(), any()))
                .thenReturn(new PageImpl<>(List.of(card)));
        when(pollService.listInvitedCards(eq("alice"), any())).thenReturn(List.of());
        when(pollService.listPublicCards(eq("alice"), any())).thenReturn(List.of());

        mvc.perform(get("/polls"))
                .andExpect(status().isOk())
                .andExpect(view().name("polls/list"))
                .andExpect(content().string(containsString("Favourite colour")))
                .andExpect(content().string(containsString("2 questions")))
                .andExpect(content().string(containsString("5 responses")));
    }

    @Test
    void detailRendersPoll() throws Exception {
        when(pollService.getById(1L, "alice")).thenReturn(samplePoll());

        mvc.perform(get("/polls/1"))
                .andExpect(status().isOk())
                .andExpect(view().name("polls/detail"))
                .andExpect(content().string(containsString("Colour?")));
    }

    @Test
    void newFormRenders() throws Exception {
        mvc.perform(get("/polls/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("polls/form"))
                .andExpect(content().string(containsString("New poll")));
    }

    @Test
    void createWithInvalidDataReRendersFormWithErrors() throws Exception {
        mvc.perform(post("/polls")
                        .param("title", "")
                        .param("questions[0].questionText", "")
                        .param("questions[0].answerType", "TEXT"))
                .andExpect(status().isOk())
                .andExpect(view().name("polls/form"))
                .andExpect(model().attributeHasFieldErrors("pollForm", "title"));
        verify(pollService, never()).create(any(), any());
    }

    @Test
    void createValidRedirectsToDetail() throws Exception {
        when(pollService.create(any(), eq("alice"))).thenReturn(samplePoll());

        mvc.perform(post("/polls")
                        .param("title", "New poll")
                        .param("questions[0].questionText", "Q1")
                        .param("questions[0].answerType", "TEXT"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).create(any(), eq("alice"));
    }

    @Test
    void createDuplicateTitleReRendersFormWithGlobalError() throws Exception {
        when(pollService.create(any(), eq("alice")))
                .thenThrow(new ConflictException("Poll with this title already exists"));

        mvc.perform(post("/polls")
                        .param("title", "Dup")
                        .param("questions[0].questionText", "Q1")
                        .param("questions[0].answerType", "TEXT"))
                .andExpect(status().isOk())
                .andExpect(view().name("polls/form"))
                .andExpect(model().errorCount(1));
    }

    @Test
    void updateRedirectsToDetail() throws Exception {
        when(pollService.update(eq(1L), any(), eq("alice"))).thenReturn(samplePoll());

        mvc.perform(post("/polls/1")
                        .param("title", "Renamed"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).update(eq(1L), any(), eq("alice"));
    }

    @Test
    void updateAllowsReSendingPastDueDate() throws Exception {
        // Editing an expired-but-open poll re-sends its existing (past) due date; @Future must not
        // fire on update, so this must pass validation and reach the service (not re-render the form).
        when(pollService.update(eq(1L), any(), eq("alice"))).thenReturn(samplePoll());

        mvc.perform(post("/polls/1")
                        .param("title", "Renamed")
                        .param("dueDate", "2000-01-01T10:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).update(eq(1L), any(), eq("alice"));
    }

    @Test
    void finishRedirectsToDetail() throws Exception {
        when(pollService.finish(eq(1L), eq("alice"))).thenReturn(samplePoll());

        mvc.perform(post("/polls/1/finish"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).finish(eq(1L), eq("alice"));
    }

    @Test
    void deleteRedirectsToList() throws Exception {
        mvc.perform(post("/polls/1/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls"));
        verify(pollService).delete(1L, "alice");
    }

    @Test
    void inviteRedirectsToDetail() throws Exception {
        when(pollService.invite(1L, "bob", "alice")).thenReturn(samplePoll());

        mvc.perform(post("/polls/1/invites").param("username", "bob"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).invite(1L, "bob", "alice");
    }

    @Test
    void inviteConflictRedirectsWithError() throws Exception {
        when(pollService.invite(1L, "bob", "alice"))
                .thenThrow(new ConflictException("User already invited: bob"));

        mvc.perform(post("/polls/1/invites").param("username", "bob"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void removeInviteRedirectsToDetail() throws Exception {
        when(pollService.removeInvite(1L, "bob", "alice")).thenReturn(samplePoll());

        mvc.perform(post("/polls/1/invites/bob/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls/1"));
        verify(pollService).removeInvite(1L, "bob", "alice");
    }

    @Test
    void missingPollRendersNotFoundPage() throws Exception {
        when(pollService.getById(99L, "alice")).thenThrow(new NotFoundException("Poll not found: 99"));

        mvc.perform(get("/polls/99"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/not-found"));
    }
}
