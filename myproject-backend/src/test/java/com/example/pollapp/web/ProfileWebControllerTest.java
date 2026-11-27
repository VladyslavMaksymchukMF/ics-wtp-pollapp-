package com.example.pollapp.web;

import com.example.pollapp.dto.UserResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.service.UserService;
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

class ProfileWebControllerTest {

    private MockMvc mvc;
    private final UserService userService = mock(UserService.class);
    private final com.example.pollapp.service.PollService pollService = mock(com.example.pollapp.service.PollService.class);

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

        mvc = MockMvcBuilders.standaloneSetup(new ProfileWebController(userService, pollService))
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
    void viewRendersProfileWithStats() throws Exception {
        when(userService.getByUsername("alice"))
                .thenReturn(new UserResponse(1L, "alice", "alice@example.com", "USER"));
        when(pollService.dashboardStats("alice"))
                .thenReturn(new com.example.pollapp.dto.DashboardStats(3, 2, 1, 5, 4));

        mvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(view().name("profile/view"))
                .andExpect(content().string(containsString("alice@example.com")))
                .andExpect(content().string(containsString("Your activity")))
                .andExpect(content().string(containsString("Polls you voted on")));
    }

    @Test
    void editFormRenders() throws Exception {
        when(userService.getByUsername("alice"))
                .thenReturn(new UserResponse(1L, "alice", "alice@example.com", "USER"));

        mvc.perform(get("/profile/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("profile/form"))
                .andExpect(content().string(containsString("Edit profile")));
    }

    @Test
    void updateValidRedirectsToProfile() throws Exception {
        when(userService.updateProfile(eq("alice"), eq("new@example.com"), any()))
                .thenReturn(new UserResponse(1L, "alice", "new@example.com", "USER"));

        mvc.perform(post("/profile")
                        .param("email", "new@example.com")
                        .param("newPassword", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));
        verify(userService).updateProfile("alice", "new@example.com", "");
    }

    @Test
    void updateInvalidEmailReRendersForm() throws Exception {
        mvc.perform(post("/profile")
                        .param("email", "not-an-email")
                        .param("newPassword", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("profile/form"))
                .andExpect(model().attributeHasFieldErrors("profileForm", "email"));
        verify(userService, never()).updateProfile(any(), any(), any());
    }

    @Test
    void updateShortPasswordReRendersForm() throws Exception {
        mvc.perform(post("/profile")
                        .param("email", "alice@example.com")
                        .param("newPassword", "short"))
                .andExpect(status().isOk())
                .andExpect(view().name("profile/form"))
                .andExpect(model().attributeHasFieldErrors("profileForm", "newPassword"));
        verify(userService, never()).updateProfile(any(), any(), any());
    }

    @Test
    void updateDuplicateEmailReRendersFormWithGlobalError() throws Exception {
        when(userService.updateProfile(eq("alice"), eq("taken@example.com"), any()))
                .thenThrow(new ConflictException("Email already registered"));

        mvc.perform(post("/profile")
                        .param("email", "taken@example.com")
                        .param("newPassword", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("profile/form"))
                .andExpect(model().errorCount(1));
    }

    @Test
    void deleteAccountLogsOutAndRedirects() throws Exception {
        mvc.perform(post("/profile/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?deleted"));
        verify(userService).deleteAccount("alice");
    }

    @Test
    void deleteAccountBlockedByResponsesRedirectsToProfileWithError() throws Exception {
        doThrow(new ConflictException("Delete your polls that already have responses before deleting your account"))
                .when(userService).deleteAccount("alice");

        mvc.perform(post("/profile/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"))
                .andExpect(flash().attributeExists("error"));
    }
}
