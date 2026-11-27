package com.example.pollapp.service;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.CreateQuestionRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.UpdatePollRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.model.Poll;
import com.example.pollapp.model.Question;
import com.example.pollapp.model.User;
import com.example.pollapp.repository.AnswerRepository;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.repository.QuestionRepository;
import com.example.pollapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PollServiceTest {

    @Mock private PollRepository pollRepository;
    @Mock private UserRepository userRepository;
    @Mock private AnswerRepository answerRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private org.springframework.context.MessageSource messages;

    @InjectMocks
    private PollService pollService;

    private User creator;
    private User invitee;
    private Poll poll;
    private CreatePollRequest validRequest;

    @BeforeEach
    void setUp() {
        creator = makeUser("alice");
        invitee = makeUser("bob");

        poll = new Poll();
        poll.setTitle("My Poll");
        poll.setDescription("Desc");
        poll.setDueDate(Instant.now().plus(Duration.ofDays(7)));
        poll.setCreator(creator);
        poll.setQuestions(new ArrayList<>());
        poll.setInvitedUsers(new HashSet<>());

        CreateQuestionRequest q = new CreateQuestionRequest();
        q.setQuestionText("Sample question");
        q.setAnswerType(AnswerType.TEXT);

        validRequest = new CreatePollRequest();
        validRequest.setTitle("My Poll");
        validRequest.setDescription("Some description");
        validRequest.setDueDate(LocalDateTime.now().plusDays(7));
        validRequest.setQuestions(List.of(q));
    }

    // ── create ──────────────────────────────────────────────────────────────

    @Test
    void create_validRequest_returnsPollResponse() {
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.getTitle()).isEqualTo("My Poll");
        assertThat(response.getCreatorUsername()).isEqualTo("alice");
        assertThat(response.isFinished()).isFalse();
        verify(pollRepository).save(any());
    }

    @Test
    void create_duplicateTitle_throwsConflict() {
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(true);

        assertThatThrownBy(() -> pollService.create(validRequest, "alice"))
                .isInstanceOf(ConflictException.class);
        verify(pollRepository, never()).save(any());
    }

    @Test
    void create_unknownCreator_throwsNotFound() {
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "ghost")).thenReturn(false);
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pollService.create(validRequest, "ghost"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void create_publicFlagSet_returnsPublicPoll() {
        validRequest.setPublic(true);
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.isPublic()).isTrue();
    }

    @Test
    void create_defaultRequest_isPrivate() {
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.isPublic()).isFalse();
    }

    @Test
    void create_withoutDueDate_savesSuccessfully() {
        validRequest.setDueDate(null);
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.getDueDate()).isNull();
    }

    @Test
    void create_withInvitees_attachesThem() {
        validRequest.setInvitees(List.of("bob", "carol"));
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(makeUser("bob")));
        when(userRepository.findByUsername("carol")).thenReturn(Optional.of(makeUser("carol")));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.getInvitedUsernames()).containsExactlyInAnyOrder("bob", "carol");
    }

    @Test
    void create_invitees_excludeCreatorAndBlanks() {
        // The creator and any blank entries are dropped before the lookup, so only real invitees remain.
        validRequest.setInvitees(List.of("alice", "  ", "bob"));
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(makeUser("bob")));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.getInvitedUsernames()).containsExactly("bob");
        verify(userRepository, never()).findByUsername("  ");
    }

    @Test
    void create_manyInvitees_allAdded() {
        // There is no limit on how many users can be invited at creation time.
        validRequest.setInvitees(List.of("u1", "u2", "u3", "u4"));
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(userRepository.findByUsername("u1")).thenReturn(Optional.of(makeUser("u1")));
        when(userRepository.findByUsername("u2")).thenReturn(Optional.of(makeUser("u2")));
        when(userRepository.findByUsername("u3")).thenReturn(Optional.of(makeUser("u3")));
        when(userRepository.findByUsername("u4")).thenReturn(Optional.of(makeUser("u4")));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.getInvitedUsernames()).containsExactlyInAnyOrder("u1", "u2", "u3", "u4");
    }

    @Test
    void create_unknownInvitee_throwsNotFound() {
        validRequest.setInvitees(List.of("ghost"));
        when(pollRepository.existsByTitleAndCreator_Username("My Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pollService.create(validRequest, "alice"))
                .isInstanceOf(NotFoundException.class);
        verify(pollRepository, never()).save(any());
    }

    // ── getById ─────────────────────────────────────────────────────────────

    @Test
    void getById_creator_returnsPoll() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        PollResponse response = pollService.getById(1L, "alice");

        assertThat(response.getTitle()).isEqualTo("My Poll");
    }

    @Test
    void getById_invitedUser_returnsPoll() {
        poll.getInvitedUsers().add(invitee);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        PollResponse response = pollService.getById(1L, "bob");

        assertThat(response.getTitle()).isEqualTo("My Poll");
    }

    @Test
    void getById_stranger_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.getById(1L, "stranger"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getById_strangerOnPublicPoll_returnsPoll() {
        poll.setPublic(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        PollResponse response = pollService.getById(1L, "stranger");

        assertThat(response.getTitle()).isEqualTo("My Poll");
        assertThat(response.isPublic()).isTrue();
    }

    @Test
    void getById_answeredButUninvited_returnsPoll() {
        // A respondent whose invite was later removed must still be able to open the poll
        // listed under "Polls I've Answered" on the profile page.
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(true);

        PollResponse response = pollService.getById(1L, "bob");

        assertThat(response.getTitle()).isEqualTo("My Poll");
    }

    @Test
    void getById_missingPoll_throwsNotFound() {
        when(pollRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pollService.getById(99L, "alice"))
                .isInstanceOf(NotFoundException.class);
    }

    // ── invite ───────────────────────────────────────────────────────────────

    @Test
    void invite_validUser_addsToInvitedList() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.invite(1L, "bob", "alice");

        assertThat(response.getInvitedUsernames()).contains("bob");
    }

    @Test
    void invite_nonCreator_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.invite(1L, "bob", "stranger"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void invite_finishedPoll_throwsConflict() {
        poll.setFinished(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.invite(1L, "bob", "alice"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void invite_creatorInvitesSelf_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));

        assertThatThrownBy(() -> pollService.invite(1L, "alice", "alice"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void invite_alreadyInvited_throwsConflict() {
        poll.getInvitedUsers().add(invitee);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        assertThatThrownBy(() -> pollService.invite(1L, "bob", "alice"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already invited");
    }

    @Test
    void invite_beyondThree_succeeds() {
        // The invite limit has been removed: a poll may already have three invitees and still accept more.
        poll.getInvitedUsers().addAll(Set.of(makeUser("u1"), makeUser("u2"), makeUser("u3")));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.invite(1L, "bob", "alice");

        assertThat(response.getInvitedUsernames()).contains("bob");
    }

    // ── removeInvite ─────────────────────────────────────────────────────────

    @Test
    void removeInvite_removesUser() {
        poll.getInvitedUsers().add(invitee);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.removeInvite(1L, "bob", "alice");

        assertThat(response.getInvitedUsernames()).doesNotContain("bob");
    }

    @Test
    void removeInvite_finishedPoll_throwsConflict() {
        poll.setFinished(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.removeInvite(1L, "bob", "alice"))
                .isInstanceOf(ConflictException.class);
    }

    // ── update ────────────────────────────────────────────────────────────────

    @Test
    void update_validRequest_updatesFields() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.existsByTitleAndCreator_Username("New Title", "alice")).thenReturn(false);
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdatePollRequest req = makeUpdateRequest("New Title", "New Desc", LocalDateTime.now().plusDays(14));

        PollResponse response = pollService.update(1L, req, "alice");

        assertThat(response.getTitle()).isEqualTo("New Title");
        assertThat(response.getDescription()).isEqualTo("New Desc");
    }

    @Test
    void update_togglesPublicFlag() {
        poll.setPublic(false);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdatePollRequest req = makeUpdateRequest("My Poll", "desc", null); // same title → skips uniqueness
        req.setPublic(true);

        PollResponse response = pollService.update(1L, req, "alice");

        assertThat(response.isPublic()).isTrue();
    }

    @Test
    void update_sameTitle_skipsUniquenessCheck() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdatePollRequest req = makeUpdateRequest("My Poll", "Updated desc", null);

        PollResponse response = pollService.update(1L, req, "alice");

        assertThat(response.getTitle()).isEqualTo("My Poll");
        verify(pollRepository, never()).existsByTitleAndCreator_Username(any(), any());
    }

    @Test
    void update_finishedPoll_throwsConflict() {
        poll.setFinished(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.update(1L, makeUpdateRequest("X", null, null), "alice"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void update_duplicateTitle_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.existsByTitleAndCreator_Username("Taken", "alice")).thenReturn(true);

        assertThatThrownBy(() -> pollService.update(1L, makeUpdateRequest("Taken", null, null), "alice"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void update_nonCreator_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.update(1L, makeUpdateRequest("X", null, null), "stranger"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void update_nullDueDate_clearsDueDate() {
        // dueDate is optional — sending null clears it (intentional behaviour)
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.update(1L, makeUpdateRequest("My Poll", "desc", null), "alice");

        assertThat(response.getDueDate()).isNull();
    }

    @Test
    void update_newPastDueDate_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        LocalDateTime pastDate = LocalDateTime.now().minusDays(1);
        assertThatThrownBy(() -> pollService.update(1L, makeUpdateRequest("My Poll", null, pastDate), "alice"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void update_resendExistingPastDueDate_succeeds() {
        // A poll whose dueDate has already passed can still be edited (title/desc change)
        // by re-sending the same calendar date — this must not trigger the future-date check.
        LocalDateTime pastDueDate = LocalDateTime.now().minusDays(2).withHour(23).withMinute(59).withSecond(59).withNano(0);
        poll.setDueDate(pastDueDate.atZone(ZoneOffset.UTC).toInstant()); // matches toInstant() with the UTC app zone
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Re-sending the same date (possibly with different time component within the same calendar day)
        PollResponse response = pollService.update(1L, makeUpdateRequest("New Title", null, pastDueDate), "alice");

        assertThat(response.getTitle()).isEqualTo("New Title");
        assertThat(response.isFinished()).isFalse();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    @Test
    void closeExpiredPolls_delegatesToRepository() {
        when(pollRepository.closeExpired(any())).thenReturn(2);

        assertThat(pollService.closeExpiredPolls()).isEqualTo(2);
        verify(pollRepository).closeExpired(any());
    }

    // ── choice options ─────────────────────────────────────────────────────────

    @Test
    void create_choiceQuestion_buildsOptions() {
        CreateQuestionRequest cq = new CreateQuestionRequest();
        cq.setQuestionText("Pick one");
        cq.setAnswerType(AnswerType.SINGLE_CHOICE);
        cq.setOptions(List.of("A", "B", "C"));
        CreatePollRequest req = new CreatePollRequest();
        req.setTitle("Choice Poll");
        req.setQuestions(List.of(cq));

        when(pollRepository.existsByTitleAndCreator_Username("Choice Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse resp = pollService.create(req, "alice");

        assertThat(resp.getQuestions().get(0).getOptions()).hasSize(3);
    }

    @Test
    void create_choiceQuestion_tooFewOptions_throwsConflict() {
        CreateQuestionRequest cq = new CreateQuestionRequest();
        cq.setQuestionText("Pick one");
        cq.setAnswerType(AnswerType.SINGLE_CHOICE);
        cq.setOptions(List.of("Only one"));
        CreatePollRequest req = new CreatePollRequest();
        req.setTitle("Bad Poll");
        req.setQuestions(List.of(cq));

        when(pollRepository.existsByTitleAndCreator_Username("Bad Poll", "alice")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));

        assertThatThrownBy(() -> pollService.create(req, "alice"))
                .isInstanceOf(ConflictException.class);
    }

    // ── question CRUD ─────────────────────────────────────────────────────────

    @Test
    void addQuestion_validCreator_savesAndReturns() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resp = pollService.addQuestion(1L, "New Q", AnswerType.NUMERIC, List.of(), "alice");

        assertThat(resp.getQuestionText()).isEqualTo("New Q");
        assertThat(resp.getAnswerType()).isEqualTo(AnswerType.NUMERIC);
        assertThat(poll.getQuestions()).hasSize(1);
        verify(pollRepository).save(poll);
    }

    @Test
    void addQuestion_notCreator_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.addQuestion(1L, "Q", AnswerType.TEXT, List.of(), "bob"))
                .isInstanceOf(NotFoundException.class);
        verify(pollRepository, never()).save(any());
    }

    @Test
    void addQuestion_finishedPoll_throwsConflict() {
        poll.setFinished(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.addQuestion(1L, "Q", AnswerType.TEXT, List.of(), "alice"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void updateQuestion_validCreator_updatesFields() {
        poll.getQuestions().add(makeQuestion("Old", AnswerType.TEXT, 5L));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        pollService.updateQuestion(1L, 5L, "Changed", AnswerType.BOOLEAN, List.of(), "alice");

        assertThat(poll.getQuestions().get(0).getQuestionText()).isEqualTo("Changed");
        assertThat(poll.getQuestions().get(0).getAnswerType()).isEqualTo(AnswerType.BOOLEAN);
    }

    @Test
    void updateQuestion_unknownQuestion_throwsNotFound() {
        poll.getQuestions().add(makeQuestion("Old", AnswerType.TEXT, 5L));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.updateQuestion(1L, 99L, "x", AnswerType.TEXT, List.of(), "alice"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void deleteQuestion_lastRemaining_throwsConflict() {
        poll.getQuestions().add(makeQuestion("Only", AnswerType.TEXT, 5L));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.deleteQuestion(1L, 5L, "alice"))
                .isInstanceOf(ConflictException.class);
        verify(answerRepository, never()).deleteByQuestionId(any());
    }

    @Test
    void deleteQuestion_removesAnswersAndQuestion() {
        poll.getQuestions().add(makeQuestion("Q1", AnswerType.TEXT, 5L));
        poll.getQuestions().add(makeQuestion("Q2", AnswerType.TEXT, 6L));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        pollService.deleteQuestion(1L, 5L, "alice");

        verify(answerRepository).deleteByQuestionId(5L);
        assertThat(poll.getQuestions()).hasSize(1);
        assertThat(poll.getQuestions().get(0).getId()).isEqualTo(6L);
    }

    @Test
    void addQuestion_pollAlreadyHasAnswers_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_Id(1L)).thenReturn(true);

        assertThatThrownBy(() -> pollService.addQuestion(1L, "Q", AnswerType.TEXT, List.of(), "alice"))
                .isInstanceOf(ConflictException.class);
        verify(pollRepository, never()).save(any());
    }

    @Test
    void updateQuestion_pollAlreadyHasAnswers_throwsConflict() {
        poll.getQuestions().add(makeQuestion("Old", AnswerType.TEXT, 5L));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_Id(1L)).thenReturn(true);

        assertThatThrownBy(() -> pollService.updateQuestion(1L, 5L, "x", AnswerType.TEXT, List.of(), "alice"))
                .isInstanceOf(ConflictException.class);
        verify(pollRepository, never()).save(any());
    }

    @Test
    void deleteQuestion_pollAlreadyHasAnswers_throwsConflict() {
        poll.getQuestions().add(makeQuestion("a", AnswerType.TEXT, 5L));
        poll.getQuestions().add(makeQuestion("b", AnswerType.TEXT, 6L));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_Id(1L)).thenReturn(true);

        assertThatThrownBy(() -> pollService.deleteQuestion(1L, 5L, "alice"))
                .isInstanceOf(ConflictException.class);
        verify(answerRepository, never()).deleteByQuestionId(any());
    }

    private Question makeQuestion(String text, AnswerType type, Long id) {
        return new Question() {
            { setQuestionText(text); setAnswerType(type); }
            @Override public Long getId() { return id; }
        };
    }

    private User makeUser(String username) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@example.com");
        u.setPassword("$hashed$");
        return u;
    }

    private Poll makePoll(String title) {
        Poll p = new Poll();
        p.setTitle(title);
        p.setCreator(creator);
        p.setQuestions(new ArrayList<>());
        p.setInvitedUsers(new HashSet<>());
        return p;
    }

    /** Creates a Poll with a stable ID for tests that need per-poll identity (e.g. listInvited filter). */
    private Poll makePollWithId(String title, Long id) {
        return new Poll() {
            { setTitle(title); setCreator(creator); setQuestions(new ArrayList<>()); setInvitedUsers(new HashSet<>()); }
            @Override public Long getId() { return id; }
        };
    }

    private UpdatePollRequest makeUpdateRequest(String title, String description, LocalDateTime dueDate) {
        UpdatePollRequest req = new UpdatePollRequest();
        req.setTitle(title);
        req.setDescription(description);
        req.setDueDate(dueDate);
        return req;
    }

    @Test
    void dashboardStats_openCount_usesFinishedOrPastDueClosedDefinition() {
        // openCreated must be derived from the same finished-OR-past-due "closed" definition the
        // cards use (countClosedByCreator), so the tiles agree with the per-card badges even before
        // the scheduler flips a past-due poll to finished.
        when(pollRepository.countByCreator_Username("alice")).thenReturn(5L);
        when(pollRepository.countClosedByCreator(eq("alice"), any(Instant.class))).thenReturn(2L);
        when(answerRepository.countDistinctPollsByRespondentUsername("alice")).thenReturn(3L);
        when(pollRepository.countPendingInvites(eq("alice"), any(Instant.class))).thenReturn(4L);

        var stats = pollService.dashboardStats("alice");

        assertThat(stats.getCreated()).isEqualTo(5L);
        assertThat(stats.getClosedCreated()).isEqualTo(2L);
        assertThat(stats.getOpenCreated()).isEqualTo(3L);
        assertThat(stats.getPendingInvites()).isEqualTo(4L);
    }

    @Test
    void finish_activePoll_setsFinished() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.finish(1L, "alice");

        assertThat(response.isFinished()).isTrue();
    }

    @Test
    void finish_alreadyFinished_throwsConflict() {
        poll.setFinished(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.finish(1L, "alice"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void finish_nonCreator_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> pollService.finish(1L, "stranger"))
                .isInstanceOf(NotFoundException.class);
    }
}
