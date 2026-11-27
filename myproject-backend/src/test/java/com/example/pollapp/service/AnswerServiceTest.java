package com.example.pollapp.service;

import com.example.pollapp.dto.QuestionResultView;
import com.example.pollapp.dto.SubmitAnswerRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.Answer;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.model.Option;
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

        poll = new Poll() {
            @Override public Long getId() { return 1L; }
        };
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
    void submit_pastDueDate_throwsConflict() {
        poll.setDueDate(java.time.Instant.now().minusSeconds(60));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "hello")), "bob"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("due date");
        verify(answerRepository, never()).saveAll(any());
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
    void submit_textAnswerTooLong_throwsConflict() {
        String tooLong = "a".repeat(AnswerService.MAX_TEXT_ANSWER_LENGTH + 1);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, tooLong)), "bob"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("at most");
        verify(answerRepository, never()).saveAll(any());
    }

    @Test
    void submit_textAnswerAtMaxLength_savesAnswers() {
        String atMax = "a".repeat(AnswerService.MAX_TEXT_ANSWER_LENGTH);
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        answerService.submit(1L, List.of(submitReq(1L, atMax)), "bob");

        verify(answerRepository).saveAll(any());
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

    // ── getPollResults (aggregation + visibility via assertCanSeeAggregates) ────

    @Test
    void pollResults_booleanQuestion_countsYesNo() {
        poll.setQuestions(new ArrayList<>(List.of(boolQuestion)));
        Answer yes1 = makeAnswer(boolQuestion, invitee, "true");
        Answer yes2 = makeAnswer(boolQuestion, makeUser("carol"), "true");
        Answer no1  = makeAnswer(boolQuestion, makeUser("dave"), "false");
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of(yes1, yes2, no1));

        QuestionResultView view = answerService.getPollResults(1L, "alice").get(0);

        assertThat(view.getYesCount()).isEqualTo(2L);
        assertThat(view.getNoCount()).isEqualTo(1L);
        assertThat(view.getAverage()).isNull();
    }

    @Test
    void pollResults_numericQuestion_calculatesAverage() {
        poll.setQuestions(new ArrayList<>(List.of(numericQuestion)));
        Answer a1 = makeAnswer(numericQuestion, invitee, "3");
        Answer a2 = makeAnswer(numericQuestion, makeUser("carol"), "5");
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of(a1, a2));

        assertThat(answerService.getPollResults(1L, "alice").get(0).getAverage()).isEqualTo(4.0);
    }

    @Test
    void pollResults_choiceQuestion_countsPerOption() {
        Question cq = makeChoiceQuestion(1L, AnswerType.SINGLE_CHOICE, makeOption(10L, "A"), makeOption(11L, "B"));
        poll.setQuestions(new ArrayList<>(List.of(cq)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of(
                makeAnswer(cq, invitee, "10"),
                makeAnswer(cq, makeUser("carol"), "10"),
                makeAnswer(cq, makeUser("dave"), "11")));

        QuestionResultView view = answerService.getPollResults(1L, "alice").get(0);

        assertThat(view.getOptions()).hasSize(2);
        assertThat(view.getOptions().get(0).getLabel()).isEqualTo("A");
        assertThat(view.getOptions().get(0).getCount()).isEqualTo(2L);
        assertThat(view.getOptions().get(0).getPercent()).isEqualTo(67);
        assertThat(view.getOptions().get(1).getCount()).isEqualTo(1L);
    }

    @Test
    void pollResults_invitedNonVoter_openPoll_throwsConflict() {
        // An invited user must vote (or wait for the poll to close) before seeing aggregate results.
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);

        assertThatThrownBy(() -> answerService.getPollResults(1L, "bob"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void pollResults_strangerOnPrivatePoll_throwsNotFound() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll)); // private; carol not invited
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "carol")).thenReturn(false);

        assertThatThrownBy(() -> answerService.getPollResults(1L, "carol"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getMyAnswers_resolvesChoiceTextAndBoolean() {
        Question cq = makeChoiceQuestion(1L, AnswerType.SINGLE_CHOICE, makeOption(10L, "A"), makeOption(11L, "B"));
        poll.setQuestions(new ArrayList<>(List.of(cq, boolQuestion)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(1L, "bob"))
                .thenReturn(List.of(makeAnswer(cq, invitee, "10"), makeAnswer(boolQuestion, invitee, "true")));

        var mine = answerService.getMyAnswers(1L, "bob");

        assertThat(mine).hasSize(2);
        assertThat(mine.get(0).getDisplayValue()).isEqualTo("A");   // option id resolved to text
        assertThat(mine.get(1).getDisplayValue()).isEqualTo("Yes"); // boolean formatted
    }

    // ── choice questions ───────────────────────────────────────────────────────

    @Test
    void submit_singleChoice_validOption_saves() {
        Question cq = makeChoiceQuestion(1L, AnswerType.SINGLE_CHOICE, makeOption(10L, "A"), makeOption(11L, "B"));
        poll.setQuestions(new ArrayList<>(List.of(cq)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        answerService.submit(1L, List.of(submitReq(1L, "10")), "bob");

        verify(answerRepository).saveAll(any());
    }

    @Test
    void submit_singleChoice_invalidOption_throwsConflict() {
        Question cq = makeChoiceQuestion(1L, AnswerType.SINGLE_CHOICE, makeOption(10L, "A"), makeOption(11L, "B"));
        poll.setQuestions(new ArrayList<>(List.of(cq)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "99")), "bob"))
                .isInstanceOf(ConflictException.class);
        verify(answerRepository, never()).saveAll(any());
    }

    @Test
    void submit_multipleChoice_validOptions_saves() {
        Question cq = makeChoiceQuestion(1L, AnswerType.MULTIPLE_CHOICE,
                makeOption(10L, "A"), makeOption(11L, "B"), makeOption(12L, "C"));
        poll.setQuestions(new ArrayList<>(List.of(cq)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        answerService.submit(1L, List.of(submitReq(1L, "10,12")), "bob");

        verify(answerRepository).saveAll(any());
    }

    @Test
    void getPollResults_choice_countsPerOption() {
        Question cq = makeChoiceQuestion(1L, AnswerType.SINGLE_CHOICE, makeOption(10L, "A"), makeOption(11L, "B"));
        poll.setQuestions(new ArrayList<>(List.of(cq)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.findAllByQuestion_Poll_Id(1L)).thenReturn(List.of(
                makeAnswer(cq, invitee, "10"),
                makeAnswer(cq, makeUser("carol"), "10"),
                makeAnswer(cq, makeUser("dave"), "11")));

        var results = answerService.getPollResults(1L, "alice"); // alice is the creator

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getTotalResponses()).isEqualTo(3);
        assertThat(results.get(0).getOptions().get(0).getCount()).isEqualTo(2); // A
        assertThat(results.get(0).getOptions().get(1).getCount()).isEqualTo(1); // B
    }

    @Test
    void getPollResults_openPoll_nonVoter_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll)); // bob is invited, hasn't voted
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);

        assertThatThrownBy(() -> answerService.getPollResults(1L, "bob"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void submit_blankAnswer_throwsConflict() {
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll)); // poll has one TEXT question
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "   ")), "bob"))
                .isInstanceOf(ConflictException.class);
        verify(answerRepository, never()).saveAll(any());
    }

    @Test
    void submit_multipleChoice_duplicateOption_throwsConflict() {
        Question cq = makeChoiceQuestion(1L, AnswerType.MULTIPLE_CHOICE, makeOption(10L, "A"), makeOption(11L, "B"));
        poll.setQuestions(new ArrayList<>(List.of(cq)));
        when(pollRepository.findById(1L)).thenReturn(Optional.of(poll));
        when(answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(1L, "bob")).thenReturn(false);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));

        assertThatThrownBy(() -> answerService.submit(1L, List.of(submitReq(1L, "10,10")), "bob"))
                .isInstanceOf(ConflictException.class);
        verify(answerRepository, never()).saveAll(any());
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Option makeOption(Long id, String text) {
        Option o = new Option() {
            @Override public Long getId() { return id; }
        };
        o.setText(text);
        return o;
    }

    private Question makeChoiceQuestion(Long id, AnswerType type, Option... opts) {
        Question q = makeQuestion(id, "Choice Q", type);
        q.getOptions().addAll(java.util.Arrays.asList(opts));
        return q;
    }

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
