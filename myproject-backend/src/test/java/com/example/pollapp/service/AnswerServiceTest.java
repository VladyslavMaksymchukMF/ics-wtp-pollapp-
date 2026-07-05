package com.example.pollapp.service;

import com.example.pollapp.dto.AggregateResultResponse;
import com.example.pollapp.dto.MyAnswerResponse;
import com.example.pollapp.dto.QuestionResultResponse;
import com.example.pollapp.dto.SubmitAnswerRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.Answer;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.model.Poll;
import com.example.pollapp.model.Question;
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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnswerServiceTest {

    @Mock private AnswerRepository answerRepository;
    @Mock private PollRepository pollRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private AnswerService answerService;

    private User creator;
    private User invitee;
    private Poll poll;
    private Question textQuestion;
    private Question boolQuestion;
    private Question numericQuestion;

    @BeforeEach
    void setUp() {
        creator  = makeUser("alice");
        invitee  = makeUser("bob");

        poll = new Poll();
        poll.setCreator(creator);
        poll.setTitle("Test Poll");
        poll.setFinished(false);
        poll.setInvitedUsers(new HashSet<>(Set.of(invitee)));

        textQuestion    = makeQuestion(1L, "Text Q",    AnswerType.TEXT);
        boolQuestion    = makeQuestion(2L, "Bool Q",    AnswerType.BOOLEAN);
        numericQuestion = makeQuestion(3L, "Numeric Q", AnswerType.NUMERIC);

        poll.setQuestions(new ArrayList<>(List.of(textQuestion)));
    }

    // ── submit ───────────────────────────────────────────────────────────────

    @Test
    void submit_valid_savesAnswers() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        answerService.submit(1L, List.of(submitReq(1L, "hello")), "bob");

        verify(answerRepository).saveAll(any());
    }

    @Test
    void submit_pollNotFound_throwsNotFound() {
        when(pollRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> answerService.submit(99L, List.of(), "bob"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void submit_notInvited_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "x")), "stranger"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void submit_strangerOnPublicPoll_savesAnswers() {
        poll.setPublic(true);
        User stranger = makeUser("carol");
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "carol")).thenReturn(false);
        when(userRepository.findByUsername("carol")).thenReturn(Optional.of(stranger));

        answerService.submit(1L, List.of(submitReq(1L, "hello")), "carol");

        verify(answerRepository).saveAll(any());
    }

    @Test
    void submit_creatorOnOwnPublicPoll_throwsConflict() {
        poll.setPublic(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "x")), "alice"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("own poll");
        verify(answerRepository, never()).saveAll(any());
    }

    @Test
    void submit_creatorOnOwnPrivatePoll_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "x")), "alice"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("own poll");
    }

    @Test
    void submit_strangerOnPublicFinishedPoll_throwsConflict() {
        poll.setPublic(true);
        poll.setFinished(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "x")), "carol"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("finished");
    }

    @Test
    void submit_strangerOnPublicPoll_secondSubmission_throwsConflict() {
        poll.setPublic(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "carol")).thenReturn(true);

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "x")), "carol"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already submitted");
    }

    @Test
    void submit_pollFinished_throwsConflict() {
        poll.setFinished(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "x")), "bob"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("finished");
    }

    @Test
    void submit_alreadyAnswered_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(true);

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "x")), "bob"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already submitted");
    }

    @Test
    void submit_missingQuestion_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);

        // Submitting answer for question 99 which doesn't exist in poll
        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(99L, "x")), "bob"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void submit_duplicateQuestionId_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);

        List<SubmitAnswerRequest> dups = List.of(submitReq(1L, "a"), submitReq(1L, "b"));

        assertThatThrownBy(() -> answerService.submit(1L, dups, "bob"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Duplicate");
    }

    @Test
    void submit_invalidBooleanValue_throwsConflict() {
        poll.setQuestions(new ArrayList<>(List.of(boolQuestion)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        // "yes" is not a valid BOOLEAN value — must be "true" or "false"
        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(2L, "yes")), "bob"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("BOOLEAN");
    }

    @Test
    void submit_invalidNumericValue_throwsConflict() {
        poll.setQuestions(new ArrayList<>(List.of(numericQuestion)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        // "abc" is not a valid NUMERIC value
        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(3L, "abc")), "bob"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("NUMERIC");
    }

    // ── getResults ────────────────────────────────────────────────────────────

    @Test
    void getResults_creator_returnsGroupedAnswers() {
        Answer answer = makeAnswer(textQuestion, invitee, "hello");
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of(answer));

        List<QuestionResultResponse> results = answerService.getResults(1L, "alice");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getAnswers()).hasSize(1);
        assertThat(results.get(0).getAnswers().get(0).getValue()).isEqualTo("hello");
    }

    @Test
    void getResults_nonCreator_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> answerService.getResults(1L, "bob"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getResults_noAnswers_returnsEmptyEntries() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of());

        List<QuestionResultResponse> results = answerService.getResults(1L, "alice");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getAnswers()).isEmpty();
    }

    // ── getMyAnswers ──────────────────────────────────────────────────────────

    @Test
    void getMyAnswers_invitedUser_returnsAnswers() {
        Answer answer = makeAnswer(textQuestion, invitee, "my answer");
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(true);
        when(answerRepository.findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(1L, "bob"))
                .thenReturn(List.of(answer));

        List<MyAnswerResponse> result = answerService.getMyAnswers(1L, "bob");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getValue()).isEqualTo("my answer");
    }

    @Test
    void getMyAnswers_notInvitedAndNotAnswered_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "stranger")).thenReturn(false);

        assertThatThrownBy(() -> answerService.getMyAnswers(1L, "stranger"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getMyAnswers_invitedNotYetAnswered_returnsEmpty() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(answerRepository.findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(1L, "bob"))
                .thenReturn(List.of());

        List<MyAnswerResponse> result = answerService.getMyAnswers(1L, "bob");

        assertThat(result).isEmpty();
    }

    @Test
    void getMyAnswers_strangerOnPublicPoll_returnsAnswers() {
        poll.setPublic(true);
        Answer answer = makeAnswer(textQuestion, makeUser("carol"), "public answer");
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "carol")).thenReturn(true);
        when(answerRepository.findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(1L, "carol"))
                .thenReturn(List.of(answer));

        List<MyAnswerResponse> result = answerService.getMyAnswers(1L, "carol");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getValue()).isEqualTo("public answer");
    }

    @Test
    void getMyAnswers_strangerOnPublicPollNotYetAnswered_returnsEmpty() {
        poll.setPublic(true);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "carol")).thenReturn(false);
        when(answerRepository.findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(1L, "carol"))
                .thenReturn(List.of());

        assertThat(answerService.getMyAnswers(1L, "carol")).isEmpty();
    }

    // ── getAggregateResults ───────────────────────────────────────────────────

    @Test
    void getAggregates_booleanQuestion_countsYesNo() {
        poll.setQuestions(new ArrayList<>(List.of(boolQuestion)));
        Answer yes1 = makeAnswer(boolQuestion, invitee, "true");
        Answer yes2 = makeAnswer(boolQuestion, makeUser("carol"), "true");
        Answer no1  = makeAnswer(boolQuestion, makeUser("dave"), "false");

        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of(yes1, yes2, no1));

        List<AggregateResultResponse> result = answerService.getAggregateResults(1L, "alice");

        assertThat(result).hasSize(1);
        AggregateResultResponse agg = result.get(0);
        assertThat(agg.getCountYes()).isEqualTo(2L);
        assertThat(agg.getCountNo()).isEqualTo(1L);
        assertThat(agg.getAverage()).isNull();
    }

    @Test
    void getAggregates_numericQuestion_calculatesAverage() {
        poll.setQuestions(new ArrayList<>(List.of(numericQuestion)));
        Answer a1 = makeAnswer(numericQuestion, invitee, "3");
        Answer a2 = makeAnswer(numericQuestion, makeUser("carol"), "5");

        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of(a1, a2));

        List<AggregateResultResponse> result = answerService.getAggregateResults(1L, "alice");

        assertThat(result.get(0).getAverage()).isEqualTo(4.0);
        assertThat(result.get(0).getCountYes()).isNull();
    }

    @Test
    void getAggregates_textQuestion_returnsNullFields() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of());

        List<AggregateResultResponse> result = answerService.getAggregateResults(1L, "alice");

        AggregateResultResponse agg = result.get(0);
        assertThat(agg.getCountYes()).isNull();
        assertThat(agg.getCountNo()).isNull();
        assertThat(agg.getAverage()).isNull();
    }

    @Test
    void getAggregates_noAnswers_numericReturnsNullAverage() {
        poll.setQuestions(new ArrayList<>(List.of(numericQuestion)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of());

        List<AggregateResultResponse> result = answerService.getAggregateResults(1L, "alice");

        assertThat(result.get(0).getAverage()).isNull();
    }

    @Test
    void getAggregates_nonCreator_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> answerService.getAggregateResults(1L, "bob"))
                .isInstanceOf(NotFoundException.class);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private User makeUser(String username) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@example.com");
        u.setPassword("$hashed$");
        return u;
    }

    private Question makeQuestion(Long id, String text, AnswerType type) {
        Question q = new Question() {
            @Override public Long getId() { return id; }
        };
        q.setQuestionText(text);
        q.setAnswerType(type);
        q.setPoll(poll);
        return q;
    }

    private Answer makeAnswer(Question question, User respondent, String value) {
        Answer a = new Answer();
        a.setQuestion(question);
        a.setRespondent(respondent);
        a.setValue(value);
        return a;
    }

    private SubmitAnswerRequest submitReq(Long questionId, String value) {
        SubmitAnswerRequest r = new SubmitAnswerRequest();
        r.setQuestionId(questionId);
        r.setValue(value);
        return r;
    }
}
