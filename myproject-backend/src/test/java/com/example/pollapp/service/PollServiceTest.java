package com.example.pollapp.service;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.CreateQuestionRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.PollSummaryResponse;
import com.example.pollapp.dto.UpdatePollRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.model.Poll;
import com.example.pollapp.model.User;
import com.example.pollapp.repository.AnswerRepository;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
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
        poll.setDueDate(LocalDateTime.now().plusDays(7));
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
        when(pollRepository.existsByTitle("My Poll")).thenReturn(false);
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
        when(pollRepository.existsByTitle("My Poll")).thenReturn(true);

        assertThatThrownBy(() -> pollService.create(validRequest, "alice"))
                .isInstanceOf(ConflictException.class);
        verify(pollRepository, never()).save(any());
    }

    @Test
    void create_unknownCreator_throwsNotFound() {
        when(pollRepository.existsByTitle("My Poll")).thenReturn(false);
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pollService.create(validRequest, "ghost"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void create_publicFlagSet_returnsPublicPoll() {
        validRequest.setPublic(true);
        when(pollRepository.existsByTitle("My Poll")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.isPublic()).isTrue();
    }

    @Test
    void create_defaultRequest_isPrivate() {
        when(pollRepository.existsByTitle("My Poll")).thenReturn(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(creator));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PollResponse response = pollService.create(validRequest, "alice");

        assertThat(response.isPublic()).isFalse();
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

    // ── listByCreator ────────────────────────────────────────────────────────

    @Test
    void listByCreator_returnsList() {
        when(pollRepository.findAllByCreator_UsernameOrderByDueDateDesc("alice"))
                .thenReturn(List.of(poll));

        List<PollResponse> list = pollService.listByCreator("alice");

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getTitle()).isEqualTo("My Poll");
    }

    @Test
    void listByCreator_noPolls_returnsEmptyList() {
        when(pollRepository.findAllByCreator_UsernameOrderByDueDateDesc("alice"))
                .thenReturn(List.of());

        assertThat(pollService.listByCreator("alice")).isEmpty();
    }

    @Test
    void listByCreator_preservesDueDateDescOrder() {
        Poll early  = makePoll("Early");  early.setDueDate(LocalDateTime.now().plusDays(1));
        Poll middle = makePoll("Middle"); middle.setDueDate(LocalDateTime.now().plusDays(5));
        Poll late   = makePoll("Late");   late.setDueDate(LocalDateTime.now().plusDays(10));

        // Repository already returns in dueDate desc order (DB responsibility)
        when(pollRepository.findAllByCreator_UsernameOrderByDueDateDesc("alice"))
                .thenReturn(List.of(late, middle, early));

        List<PollResponse> list = pollService.listByCreator("alice");

        assertThat(list).extracting(PollResponse::getTitle)
                .containsExactly("Late", "Middle", "Early");
    }

    // ── listInvited ──────────────────────────────────────────────────────────

    @Test
    void listInvited_filtersAlreadyAnswered() {
        Poll answeredPoll = makePollWithId("Answered", 10L);
        Poll pendingPoll  = makePollWithId("Pending",  20L);

        when(pollRepository.findAllByInvitedUsers_UsernameOrderByDueDateDesc("bob"))
                .thenReturn(List.of(answeredPoll, pendingPoll));
        when(answerRepository.findDistinctPollIdsByRespondentUsername("bob")).thenReturn(List.of(10L));

        List<PollResponse> list = pollService.listInvited("bob");

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getTitle()).isEqualTo("Pending");
    }

    @Test
    void listInvited_allAnswered_returnsEmpty() {
        Poll p1 = makePollWithId("P1", 1L);
        Poll p2 = makePollWithId("P2", 2L);
        when(pollRepository.findAllByInvitedUsers_UsernameOrderByDueDateDesc("bob"))
                .thenReturn(List.of(p1, p2));
        when(answerRepository.findDistinctPollIdsByRespondentUsername("bob")).thenReturn(List.of(1L, 2L));

        assertThat(pollService.listInvited("bob")).isEmpty();
    }

    // ── listPublic ────────────────────────────────────────────────────────────

    @Test
    void listPublic_visibleToAnyUser() {
        Poll publicPoll = makePollWithId("Open Poll", 10L);
        publicPoll.setPublic(true);
        when(pollRepository.findAllByIsPublicTrueOrderByDueDateDesc()).thenReturn(List.of(publicPoll));
        when(answerRepository.findDistinctPollIdsByRespondentUsername("stranger")).thenReturn(List.of());

        List<PollResponse> list = pollService.listPublic("stranger");

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getTitle()).isEqualTo("Open Poll");
        assertThat(list.get(0).isPublic()).isTrue();
    }

    @Test
    void listPublic_excludesOwnPolls() {
        Poll ownPublicPoll = makePollWithId("Mine", 10L);
        ownPublicPoll.setPublic(true);
        when(pollRepository.findAllByIsPublicTrueOrderByDueDateDesc()).thenReturn(List.of(ownPublicPoll));

        assertThat(pollService.listPublic("alice")).isEmpty();
    }

    @Test
    void listPublic_excludesInvitedPolls() {
        // Polls the user is explicitly invited to already appear in the invited section
        Poll invitedPublicPoll = makePollWithId("Invited", 10L);
        invitedPublicPoll.setPublic(true);
        invitedPublicPoll.getInvitedUsers().add(invitee);
        when(pollRepository.findAllByIsPublicTrueOrderByDueDateDesc()).thenReturn(List.of(invitedPublicPoll));

        assertThat(pollService.listPublic("bob")).isEmpty();
    }

    @Test
    void listPublic_excludesFinished() {
        Poll finishedPoll = makePollWithId("Finished", 10L);
        finishedPoll.setPublic(true);
        finishedPoll.setFinished(true);
        when(pollRepository.findAllByIsPublicTrueOrderByDueDateDesc()).thenReturn(List.of(finishedPoll));

        assertThat(pollService.listPublic("bob")).isEmpty();
    }

    @Test
    void listPublic_excludesAlreadyAnswered() {
        Poll answeredPoll = makePollWithId("Answered", 10L);
        answeredPoll.setPublic(true);
        Poll pendingPoll = makePollWithId("Pending", 20L);
        pendingPoll.setPublic(true);
        when(pollRepository.findAllByIsPublicTrueOrderByDueDateDesc())
                .thenReturn(List.of(answeredPoll, pendingPoll));
        when(answerRepository.findDistinctPollIdsByRespondentUsername("bob")).thenReturn(List.of(10L));

        List<PollResponse> list = pollService.listPublic("bob");

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getTitle()).isEqualTo("Pending");
    }

    @Test
    void listPublic_noPublicPolls_returnsEmpty() {
        when(pollRepository.findAllByIsPublicTrueOrderByDueDateDesc()).thenReturn(List.of());

        assertThat(pollService.listPublic("bob")).isEmpty();
    }

    // ── listAnsweredByUser ────────────────────────────────────────────────────

    @Test
    void listAnsweredByUser_returnsSummaries() {
        Poll answered = makePollWithId("Answered Poll", 10L);
        answered.setFinished(true);
        when(answerRepository.findDistinctPollIdsByRespondentUsername("bob"))
                .thenReturn(List.of(10L));
        when(pollRepository.findAllById(List.of(10L))).thenReturn(List.of(answered));

        List<PollSummaryResponse> list = pollService.listAnsweredByUser("bob");

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getTitle()).isEqualTo("Answered Poll");
        assertThat(list.get(0).isFinished()).isTrue();
        assertThat(list.get(0).getCreatorUsername()).isEqualTo("alice");
    }

    @Test
    void listAnsweredByUser_noAnswers_returnsEmptyWithoutPollFetch() {
        when(answerRepository.findDistinctPollIdsByRespondentUsername("bob"))
                .thenReturn(List.of());

        assertThat(pollService.listAnsweredByUser("bob")).isEmpty();
        verify(pollRepository, never()).findAllById(any());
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
    void invite_moreThan3_throwsConflict() {
        poll.getInvitedUsers().addAll(Set.of(makeUser("u1"), makeUser("u2"), makeUser("u3")));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        assertThatThrownBy(() -> pollService.invite(1L, "bob", "alice"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("3");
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

    // ── finish ────────────────────────────────────────────────────────────────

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

    // ── update ────────────────────────────────────────────────────────────────

    @Test
    void update_validRequest_updatesFields() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.existsByTitle("New Title")).thenReturn(false);
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdatePollRequest req = makeUpdateRequest("New Title", "New Desc", LocalDateTime.now().plusDays(14));

        PollResponse response = pollService.update(1L, req, "alice");

        assertThat(response.getTitle()).isEqualTo("New Title");
        assertThat(response.getDescription()).isEqualTo("New Desc");
    }

    @Test
    void update_sameTitle_skipsUniquenessCheck() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdatePollRequest req = makeUpdateRequest("My Poll", "Updated desc", null);

        PollResponse response = pollService.update(1L, req, "alice");

        assertThat(response.getTitle()).isEqualTo("My Poll");
        verify(pollRepository, never()).existsByTitle(any());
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
        when(pollRepository.existsByTitle("Taken")).thenReturn(true);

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
        LocalDateTime pastDueDate = LocalDateTime.now().minusDays(2).withHour(23).withMinute(59).withSecond(59);
        poll.setDueDate(pastDueDate);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(pollRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Re-sending the same date (possibly with different time component within the same calendar day)
        PollResponse response = pollService.update(1L, makeUpdateRequest("New Title", null, pastDueDate), "alice");

        assertThat(response.getTitle()).isEqualTo("New Title");
        assertThat(response.isFinished()).isFalse();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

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
}
