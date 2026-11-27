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

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.example.pollapp.repository.PollRepository pollRepository;

    @Mock
    private com.example.pollapp.repository.AnswerRepository answerRepository;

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
    void listInvitableUsers_excludesGivenUser() {
        User alice = new User();
        alice.setUsername("alice");
        alice.setEmail("alice@example.com");
        User bob = new User();
        bob.setUsername("bob");
        bob.setEmail("bob@example.com");
        when(userRepository.findAllByOrderByUsernameAsc()).thenReturn(List.of(alice, bob));

        List<String> result = userService.listInvitableUsers("alice");

        assertThat(result).containsExactly("bob");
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
        UserService svc = new UserService(userRepository, pollRepository, answerRepository, realEncoder);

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

    // ── updateProfile ───────────────────────────────────────────────────────

    @Test
    void updateProfile_changesEmailAndPassword() {
        User user = makeUser("alice", 1L, "old@example.com");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(passwordEncoder.encode("newpass123")).thenReturn("$enc$");
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UserResponse resp = userService.updateProfile("alice", "new@example.com", "newpass123");

        assertThat(resp.getEmail()).isEqualTo("new@example.com");
        assertThat(user.getPassword()).isEqualTo("$enc$");
    }

    @Test
    void updateProfile_blankPassword_keepsCurrent() {
        User user = makeUser("alice", 1L, "old@example.com");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        userService.updateProfile("alice", "new@example.com", "");

        assertThat(user.getPassword()).isEqualTo("$hashed$");
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void updateProfile_duplicateEmail_throwsConflict() {
        User user = makeUser("alice", 1L, "old@example.com");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateProfile("alice", "taken@example.com", ""))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).save(any());
    }

    // ── deleteAccount ─────────────────────────────────────────────────────────

    @Test
    void deleteAccount_noPolls_deletesAnswersAndUser() {
        User user = makeUser("alice", 1L, "alice@example.com");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(pollRepository.findAllByInvitedUsers_UsernameOrderByDueDateDesc("alice")).thenReturn(List.of());
        when(pollRepository.findAllByCreator_UsernameOrderByDueDateDesc("alice")).thenReturn(List.of());

        userService.deleteAccount("alice");

        verify(answerRepository).deleteByRespondentId(1L);
        verify(userRepository).delete(user);
    }

    @Test
    void deleteAccount_ownPollWithoutResponses_deletesPollAndUser() {
        User user = makeUser("alice", 1L, "alice@example.com");
        com.example.pollapp.model.Poll own = new com.example.pollapp.model.Poll() {
            @Override public Long getId() { return 10L; }
        };
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(pollRepository.findAllByCreator_UsernameOrderByDueDateDesc("alice")).thenReturn(List.of(own));
        when(answerRepository.existsByQuestion_Poll_Id(10L)).thenReturn(false);
        when(pollRepository.findAllByInvitedUsers_UsernameOrderByDueDateDesc("alice")).thenReturn(List.of());

        userService.deleteAccount("alice");

        verify(pollRepository).deleteAll(List.of(own));
        verify(userRepository).delete(user);
    }

    @Test
    void deleteAccount_ownPollWithResponses_throwsConflict() {
        User user = makeUser("alice", 1L, "alice@example.com");
        com.example.pollapp.model.Poll own = new com.example.pollapp.model.Poll() {
            @Override public Long getId() { return 10L; }
        };
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(pollRepository.findAllByCreator_UsernameOrderByDueDateDesc("alice")).thenReturn(List.of(own));
        when(answerRepository.existsByQuestion_Poll_Id(10L)).thenReturn(true);

        assertThatThrownBy(() -> userService.deleteAccount("alice"))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).delete(any());
        verify(pollRepository, never()).deleteAll(any());
    }

    @Test
    void deleteAccount_unknownUser_throwsNotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.deleteAccount("ghost"))
                .isInstanceOf(NotFoundException.class);
    }

    private User makeUser(String username, Long id, String email) {
        User u = new User() {
            @Override public Long getId() { return id; }
        };
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword("$hashed$");
        return u;
    }
}
