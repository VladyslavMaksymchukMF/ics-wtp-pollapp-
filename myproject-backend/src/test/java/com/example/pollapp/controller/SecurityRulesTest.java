package com.example.pollapp.controller;

import com.example.pollapp.config.SecurityConfig;
import com.example.pollapp.dto.RegisterRequest;
import com.example.pollapp.dto.UserResponse;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class SecurityRulesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserService userService;

    @MockBean
    private UserDetailsService userDetailsService;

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
                .thenReturn(new UserResponse(1L, "bob", "bob@example.com", "USER"));

        RegisterRequest req = new RegisterRequest();
        req.setUsername("bob");
        req.setEmail("bob@example.com");
        req.setPassword("securepass");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }
}
