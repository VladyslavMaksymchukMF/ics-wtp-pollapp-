package com.example.pollapp.controller;

import com.example.pollapp.dto.RegisterRequest;
import com.example.pollapp.dto.UserResponse;
import com.example.pollapp.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = WebEnvironment.MOCK)
class SecurityRulesTest {

    @Autowired
    private WebApplicationContext context;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserService userService;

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

    @Test
    void getMe_withoutCredentials_returns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMe_withValidCredentials_returns200() throws Exception {
        String encodedPassword = passwordEncoder.encode("testpass");
        UserDetails mockDetails = org.springframework.security.core.userdetails.User
                .withUsername("alice")
                .password(encodedPassword)
                .roles("USER")
                .build();
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(mockDetails);

        UserResponse resp = new UserResponse(1L, "alice", "alice@example.com", "USER");
        when(userService.getByUsername("alice")).thenReturn(resp);

        mockMvc.perform(get("/api/auth/me")
                        .with(httpBasic("alice", "testpass")))
                .andExpect(status().isOk());
    }

    @Test
    void getMe_withWrongPassword_returns401() throws Exception {
        String encodedPassword = passwordEncoder.encode("rightpass");
        UserDetails mockDetails = org.springframework.security.core.userdetails.User
                .withUsername("alice")
                .password(encodedPassword)
                .roles("USER")
                .build();
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(mockDetails);

        mockMvc.perform(get("/api/auth/me")
                        .with(httpBasic("alice", "wrongpass")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMe_withUnknownUser_returns401() throws Exception {
        when(userDetailsService.loadUserByUsername("ghost"))
                .thenThrow(new UsernameNotFoundException("ghost"));

        mockMvc.perform(get("/api/auth/me")
                        .with(httpBasic("ghost", "pass")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void register_withoutAuth_isPublic_returns201() throws Exception {
        when(userService.register(any()))
                .thenReturn(new UserResponse(1L, "alice", "alice@example.com", "USER"));

        RegisterRequest req = new RegisterRequest();
        req.setUsername("alice");
        req.setEmail("alice@example.com");
        req.setPassword("securepass");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }
}