package com.example.pollapp.service;

import com.example.pollapp.dto.CreatePollRequest;
    import com.example.pollapp.dto.CreateQuestionRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.model.Poll;
import com.example.pollapp.model.User;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PollServiceTest {

    @Mock
    private PollRepository pollRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PollService pollService;

    private User creator;
    private CreatePollRequest validRequest;

    @BeforeEach
    void setUp() {
        creator = new User();
        creator.setUsername("alice");
        creator.setEmail("alice@example.com");
        creator.setPassword("$hashed$");

        CreateQuestionRequest q = new CreateQuestionRequest();
        q.setQuestionText("Sample question");
        q.setAnswerType(AnswerType.TEXT);

        validRequest = new CreatePollRequest();
        validRequest.setTitle("My Poll");
        validRequest.setDescription("Some description");
        validRequest.setDueDate(LocalDateTime.now().plusDays(7));
        validRequest.setQuestions(List.of(q));
    }

    @Test
    void create_validRequest_returnsPollResponse() {
        when(pollRepository.existsByTitle("My Poll")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> {
            Poll p = inv.getArgument(0);
            return p;
        });

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.getTitle()).isEqualTo("My Poll");
        assertThat(response.getDescription()).isEqualTo("Some description");
        assertThat(response.getCreatorUsername()).isEqualTo("alice");
        assertThat(response.isFinished()).isFalse();
        verify(pollRepository).save(any());
    }

    @Test
    void create_duplicateTitle_throwsConflict() {
        when(pollRepository.existsByTitle("My Poll")).thenReturn(true);

        assertThatThrownBy(() -> pollService.create(validRequest, "alice"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
        verify(pollRepository, never()).save(any());
    }

    @Test
    void create_unknownCreator_throwsNotFound() {
        when(pollRepository.existsByTitle("My Poll")).thenReturn(false);
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pollService.create(validRequest, "ghost"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("ghost");
        verify(pollRepository, never()).save(any());
    }

    @Test
    void create_withoutDueDate_savesSuccessfully() {
        validRequest.setDueDate(null);
        when(pollRepository.existsByTitle("My Poll")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.getDueDate()).isNull();
    }

    @Test
    void create_finishedDefaultsFalse() {
        when(pollRepository.existsByTitle("My Poll")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.isFinished()).isFalse();
    }
}