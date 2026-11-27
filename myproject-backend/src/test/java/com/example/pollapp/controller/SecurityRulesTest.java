package com.example.pollapp.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;

@SpringBootTest(webEnvironment = WebEnvironment.MOCK)
class SecurityRulesTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // --- Web (Thymeleaf) chain: form login / logout / access control ---

    @Test
    void webPage_withoutAuth_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/polls"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void loginPage_isPubliclyAccessible() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk());
    }

    @Test
    void formLogin_withValidCredentials_authenticatesAndRedirectsToPolls() throws Exception {
        UserDetails mockDetails = org.springframework.security.core.userdetails.User
                .withUsername("alice")
                .password(passwordEncoder.encode("testpass"))
                .roles("USER")
                .build();
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(mockDetails);

        mockMvc.perform(formLogin("/login").user("alice").password("testpass"))
                .andExpect(authenticated().withUsername("alice"))
                .andExpect(redirectedUrl("/polls"));
    }

    @Test
    void formLogin_withWrongPassword_failsAndRedirectsToLoginError() throws Exception {
        UserDetails mockDetails = org.springframework.security.core.userdetails.User
                .withUsername("alice")
                .password(passwordEncoder.encode("rightpass"))
                .roles("USER")
                .build();
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(mockDetails);

        mockMvc.perform(formLogin("/login").user("alice").password("wrongpass"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void logout_clearsSessionAndRedirectsToLogin() throws Exception {
        mockMvc.perform(logout("/logout"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?logout"));
    }
}