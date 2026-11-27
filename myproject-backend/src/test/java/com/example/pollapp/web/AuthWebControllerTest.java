package com.example.pollapp.web;

import com.example.pollapp.dto.UserResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.thymeleaf.extras.springsecurity6.dialect.SpringSecurityDialect;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Renders the real login/register templates (standalone MockMvc + Thymeleaf) and verifies the
 * self-service registration flow. The actual form-login/logout authentication is covered by
 * {@code SecurityRulesTest} against the full application context.
 */
class AuthWebControllerTest {

    private MockMvc mvc;
    private final UserService userService = mock(UserService.class);
    private final org.springframework.security.authentication.AuthenticationManager authenticationManager =
            mock(org.springframework.security.authentication.AuthenticationManager.class);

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

        mvc = MockMvcBuilders.standaloneSetup(new AuthWebController(userService, authenticationManager))
                .setViewResolvers(viewResolver)
                .setValidator(validator)
                .setControllerAdvice(new WebModelAdvice())
                .build();
    }

    @Test
    void rootRedirectsToPolls() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls"));
    }

    @Test
    void loginPageRenders() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(content().string(containsString("Sign in")));
    }

    @Test
    void registerPageRenders() throws Exception {
        mvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(content().string(containsString("Create account")));
    }

    @Test
    void registerWithValidDataAutoLoginsAndRedirectsToPolls() throws Exception {
        when(userService.register(any()))
                .thenReturn(new UserResponse(1L, "alice", "alice@example.com", "USER"));
        when(authenticationManager.authenticate(any())).thenReturn(
                new UsernamePasswordAuthenticationToken("alice", "securepass", List.of()));

        mvc.perform(post("/register")
                        .param("username", "alice")
                        .param("email", "alice@example.com")
                        .param("password", "securepass"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/polls"));
        verify(userService).register(any());
        verify(authenticationManager).authenticate(any());
    }

    @Test
    void registerWithInvalidDataReRendersFormWithErrors() throws Exception {
        mvc.perform(post("/register")
                        .param("username", "ab")          // too short (min 3)
                        .param("email", "not-an-email")    // invalid
                        .param("password", "short"))       // too short (min 8)
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("registerRequest", "username", "email", "password"));
        verify(userService, never()).register(any());
    }

    @Test
    void registerWithDuplicateUsernameReRendersFormWithGlobalError() throws Exception {
        when(userService.register(any()))
                .thenThrow(new ConflictException("Username already taken"));

        mvc.perform(post("/register")
                        .param("username", "alice")
                        .param("email", "alice@example.com")
                        .param("password", "securepass"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().errorCount(1));
    }
}
