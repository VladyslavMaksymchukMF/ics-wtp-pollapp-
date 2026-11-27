package com.example.pollapp.service;

import com.example.pollapp.dto.RegisterRequest;
import com.example.pollapp.dto.UserResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.Poll;
import com.example.pollapp.model.User;
import com.example.pollapp.repository.AnswerRepository;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PollRepository pollRepository;
    private final AnswerRepository answerRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PollRepository pollRepository,
                       AnswerRepository answerRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.pollRepository = pollRepository;
        this.answerRepository = answerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new ConflictException("Username already taken");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email already registered");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    public List<String> listInvitableUsers(String excludeUsername) {
        return userRepository.findAllByOrderByUsernameAsc().stream()
                .map(User::getUsername)
                .filter(username -> !username.equals(excludeUsername))
                .toList();
    }

    public UserResponse getByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found: " + username));
        return toResponse(user);
    }

    /** Updates the user's email and, when a non-blank value is supplied, their password. */
    @Transactional
    public UserResponse updateProfile(String username, String newEmail, String newPassword) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found: " + username));
        if (!user.getEmail().equals(newEmail) && userRepository.existsByEmail(newEmail)) {
            throw new ConflictException("Email already registered");
        }
        user.setEmail(newEmail);
        if (StringUtils.hasText(newPassword)) {
            user.setPassword(passwordEncoder.encode(newPassword));
        }
        return toResponse(userRepository.save(user));
    }

    /**
     * Deletes a user account and the data that is solely theirs: their own answers, their
     * membership in other polls' invite lists, and the polls they created.
     *
     * <p>Refuses to proceed if any of the user's polls already holds responses from other users —
     * otherwise deleting the account would silently destroy data belonging to those respondents.
     * The user must delete such polls explicitly first (an informed, deliberate action).
     */
    @Transactional
    public void deleteAccount(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found: " + username));

        List<Poll> own = pollRepository.findAllByCreator_UsernameOrderByDueDateDesc(username);
        boolean hasResponses = own.stream().anyMatch(p -> answerRepository.existsByQuestion_Poll_Id(p.getId()));
        if (hasResponses) {
            throw new ConflictException(
                    "Delete your polls that already have responses before deleting your account");
        }

        answerRepository.deleteByRespondentId(user.getId());

        for (Poll invited : pollRepository.findAllByInvitedUsers_UsernameOrderByDueDateDesc(username)) {
            invited.getInvitedUsers().removeIf(u -> u.getId().equals(user.getId()));
            pollRepository.save(invited);
        }

        pollRepository.deleteAll(own);
        userRepository.delete(user);
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole());
    }
}