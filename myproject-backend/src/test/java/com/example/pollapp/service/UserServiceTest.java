package com.example.pollapp.service;

import com.example.pollapp.dto.RegisterRequest;
import com.example.pollapp.dto.UserResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.User;
import com.example.pollapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private RegisterRequest validRequest;

    @BeforeEach
    void setup() {
        validRequest = new RegisterRequest();
        validRequest.setUsername("alice");
        validRequest.setEmail("alice@example.com");
        validRequest.setPassword("securepass");
    }

    @Test
    void register_validRequest_savesAndReturnsUser() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("securepass")).thenReturn("$hashed$");

        User saved = new User();
        saved.setUsername("alice");
        saved.setEmail("alice@example.com");
        saved.setPassword("$hashed$");
        when(userRepository.save(any())).thenReturn(saved);

        UserResponse resp = userService.register(validRequest);

        assertThat(resp.getUsername()).isEqualTo("alice");
        assertThat(resp.getEmail()).isEqualTo("alice@example.com");
        verify(passwordEncoder).encode("securepass");
        verify(userRepository).save(any());
    }

    @Test
    void register_duplicateUsername_throwsConflict() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(validRequest))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Username already taken");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(validRequest))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Email already registered");
        verify(userRepository, never()).save(any());
    }

    @Test
    void getByUsername_existing_returnsUser() {
        User user = new User();
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));

        UserResponse resp = userService.getByUsername("alice");

        assertThat(resp.getUsername()).isEqualTo("alice");
    }

    @Test
    void getByUsername_missing_throwsNotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getByUsername("ghost"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void register_passwordIsHashed() {
        PasswordEncoder realEncoder = new BCryptPasswordEncoder();
        UserService svc = new UserService(userRepository, realEncoder);

        when(userRepository.existsByUsername(any())).thenReturn(false);
        when(userRepository.existsByEmail(any())).thenReturn(false);

        User saved = new User();
        saved.setUsername("alice");
        saved.setEmail("alice@example.com");
        saved.setPassword("$stored$");
        when(userRepository.save(any())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            assertThat(u.getPassword()).doesNotContain("securepass");
            assertThat(realEncoder.matches("securepass", u.getPassword())).isTrue();
            return u;
        });

        svc.register(validRequest);
    }
}
