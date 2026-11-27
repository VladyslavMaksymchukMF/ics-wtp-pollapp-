package com.example.pollapp.service;

import com.example.pollapp.dto.MyAnswerView;
import com.example.pollapp.dto.OptionCount;
import com.example.pollapp.dto.QuestionResultView;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AnswerService {

    /** Max characters accepted for a free-text answer; keeps a single response within answer_value. */
    static final int MAX_TEXT_ANSWER_LENGTH = 2000;

    private final AnswerRepository answerRepository;
    private final PollRepository pollRepository;
    private final UserRepository userRepository;

    public AnswerService(AnswerRepository answerRepository,
                         PollRepository pollRepository,
                         UserRepository userRepository) {
        this.answerRepository = answerRepository;
        this.pollRepository = pollRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void submit(Long pollId, List<SubmitAnswerRequest> requests, String username) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));

        // Mirrors the self-invite ban: without this a creator could answer their own public poll
        if (poll.getCreator().getUsername().equals(username)) {
            throw new ConflictException("Creator cannot answer their own poll");
        }

        boolean isInvited = poll.getInvitedUsers().stream()
                .anyMatch(u -> u.getUsername().equals(username));
        boolean canParticipate = isInvited || poll.isPublic();
        if (!canParticipate) throw new NotFoundException("Poll not found: " + pollId);

        if (poll.isFinished()) throw new ConflictException("Poll is already finished");

        if (poll.getDueDate() != null && poll.getDueDate().isBefore(Instant.now())) {
            throw new ConflictException("Poll is past its due date");
        }

        if (answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(pollId, username)) {
            throw new ConflictException("You have already submitted answers for this poll");
        }

        Set<Long> pollQuestionIds = poll.getQuestions().stream()
                .map(Question::getId)
                .collect(Collectors.toSet());
        Set<Long> submittedIds = requests.stream()
                .map(SubmitAnswerRequest::getQuestionId)
                .collect(Collectors.toSet());
        if (requests.size() != submittedIds.size()) {
            throw new ConflictException("Duplicate question IDs in submission");
        }
        if (!submittedIds.equals(pollQuestionIds)) {
            throw new ConflictException("Submission must include an answer for every poll question");
        }

        User respondent = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found: " + username));

        Map<Long, Question> questionMap = poll.getQuestions().stream()
                .collect(Collectors.toMap(Question::getId, q -> q));

        // Validate value against answer type before persisting
        for (SubmitAnswerRequest req : requests) {
            Question question = questionMap.get(req.getQuestionId());
            String value = req.getValue();
            if (value == null || value.isBlank()) {
                throw new ConflictException("Answer every question");
            }
            if (question.getAnswerType() == AnswerType.BOOLEAN) {
                if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                    throw new ConflictException("BOOLEAN question requires 'true' or 'false'");
                }
            } else if (question.getAnswerType() == AnswerType.NUMERIC) {
                try {
                    double parsed = Double.parseDouble(value);
                    if (!Double.isFinite(parsed)) {
                        throw new ConflictException("NUMERIC question requires a finite number");
                    }
                } catch (NumberFormatException e) {
                    throw new ConflictException("NUMERIC question requires a valid number");
                }
            } else if (question.getAnswerType().isChoice()) {
                Set<Long> validOptionIds = question.getOptions().stream()
                        .map(o -> o.getId())
                        .collect(Collectors.toSet());
                List<Long> picked = parseOptionIds(value);
                if (picked.isEmpty()) {
                    throw new ConflictException("Select an option for every choice question");
                }
                if (picked.size() != new java.util.HashSet<>(picked).size()) {
                    throw new ConflictException("The same option was selected more than once");
                }
                if (question.getAnswerType() == AnswerType.SINGLE_CHOICE && picked.size() != 1) {
                    throw new ConflictException("A single-choice question accepts exactly one option");
                }
                if (!validOptionIds.containsAll(picked)) {
                    throw new ConflictException("Invalid option selected");
                }
            } else if (question.getAnswerType() == AnswerType.TEXT) {
                if (value.length() > MAX_TEXT_ANSWER_LENGTH) {
                    throw new ConflictException(
                            "Text answer must be at most " + MAX_TEXT_ANSWER_LENGTH + " characters");
                }
            }
        }

        List<Answer> answers = requests.stream().map(req -> {
            Answer a = new Answer();
            a.setQuestion(questionMap.get(req.getQuestionId()));
            a.setRespondent(respondent);
            a.setValue(req.getValue());
            return a;
        }).collect(Collectors.toList());

        answerRepository.saveAll(answers);
    }

    @Transactional(readOnly = true)
    public boolean hasAnswered(Long pollId, String username) {
        return answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(pollId, username);
    }

    /**
     * The current user's own submitted answers, in question order, formatted for display: choice
     * option ids are resolved to their text and booleans to Yes/No. Empty if they have not voted.
     */
    @Transactional(readOnly = true)
    public List<MyAnswerView> getMyAnswers(Long pollId, String username) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));

        Map<Long, String> optionText = new java.util.HashMap<>();
        for (Question q : poll.getQuestions()) {
            for (var o : q.getOptions()) optionText.put(o.getId(), o.getText());
        }
        Map<Long, String> valueByQuestion = answerRepository
                .findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(pollId, username)
                .stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), Answer::getValue, (a, b) -> a));

        List<MyAnswerView> views = new java.util.ArrayList<>();
        for (Question q : poll.getQuestions()) {
            String raw = valueByQuestion.get(q.getId());
            if (raw == null) continue;
            views.add(new MyAnswerView(q.getQuestionText(), formatAnswer(q, raw, optionText)));
        }
        return views;
    }

    private String formatAnswer(Question q, String raw, Map<Long, String> optionText) {
        if (q.getAnswerType().isChoice()) {
            return parseOptionIds(raw).stream()
                    .map(id -> optionText.getOrDefault(id, "?"))
                    .collect(Collectors.joining(", "));
        }
        if (q.getAnswerType() == AnswerType.BOOLEAN) {
            return "true".equalsIgnoreCase(raw) ? "Yes" : "No";
        }
        return raw;
    }

    /**
     * Aggregated results for the server-rendered results page. Visible to the creator anytime, to
     * a respondent after they have voted, and to anyone (who may see the poll) once it has closed.
     */
    @Transactional(readOnly = true)
    public List<QuestionResultView> getPollResults(Long pollId, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));

        assertCanSeeAggregates(poll, requesterUsername);

        List<Answer> allAnswers = answerRepository.findAllByQuestion_Poll_Id(pollId);
        Map<Long, List<Answer>> byQuestion = allAnswers.stream()
                .collect(Collectors.groupingBy(a -> a.getQuestion().getId()));

        return poll.getQuestions().stream().map(q -> {
            List<Answer> answers = byQuestion.getOrDefault(q.getId(), List.of());
            QuestionResultView view = new QuestionResultView(q.getId(), q.getQuestionText(), q.getAnswerType(), answers.size());

            switch (q.getAnswerType()) {
                case SINGLE_CHOICE, MULTIPLE_CHOICE -> {
                    long total = answers.size();
                    List<OptionCount> counts = q.getOptions().stream().map(o -> {
                        long c = answers.stream().filter(a -> parseOptionIds(a.getValue()).contains(o.getId())).count();
                        int pct = total == 0 ? 0 : (int) Math.round(c * 100.0 / total);
                        return new OptionCount(o.getText(), c, pct);
                    }).collect(Collectors.toList());
                    view.setOptions(counts);
                }
                case BOOLEAN -> {
                    view.setYesCount(answers.stream().filter(a -> "true".equalsIgnoreCase(a.getValue())).count());
                    view.setNoCount(answers.stream().filter(a -> "false".equalsIgnoreCase(a.getValue())).count());
                }
                case NUMERIC -> {
                    OptionalDouble avg = answers.stream()
                            .mapToDouble(a -> {
                                try { return Double.parseDouble(a.getValue()); }
                                catch (NumberFormatException e) { return Double.NaN; }
                            })
                            .filter(v -> !Double.isNaN(v))
                            .average();
                    view.setAverage(avg.isPresent() ? Math.round(avg.getAsDouble() * 100.0) / 100.0 : null);
                }
                case TEXT -> view.setTextAnswers(answers.stream().map(Answer::getValue).collect(Collectors.toList()));
            }
            return view;
        }).collect(Collectors.toList());
    }

    /**
     * Shared visibility policy for aggregated results (counts/percentages — not per-respondent
     * data): the creator anytime, a respondent after voting, anyone who may see the poll once it
     * has closed. Used by both the web results page and the REST aggregate endpoint.
     */
    private void assertCanSeeAggregates(Poll poll, String username) {
        if (poll.getCreator().getUsername().equals(username)) {
            return;
        }
        boolean answered = answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(poll.getId(), username);
        boolean invitedOrPublic = poll.isPublic() || poll.getInvitedUsers().stream()
                .anyMatch(u -> u.getUsername().equals(username));
        boolean closed = poll.isClosedAt(Instant.now());
        if (!invitedOrPublic && !answered) {
            throw new NotFoundException("Poll not found: " + poll.getId());
        }
        if (!answered && !closed) {
            throw new ConflictException("Results are available after you vote or after the poll closes");
        }
    }

    /** Parses a stored choice value ("3" or "3,5,7") into option ids; invalid tokens yield -1. */
    private List<Long> parseOptionIds(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<Long> ids = new java.util.ArrayList<>();
        for (String part : value.split(",")) {
            String t = part.trim();
            if (t.isEmpty()) continue;
            try { ids.add(Long.parseLong(t)); }
            catch (NumberFormatException e) { ids.add(-1L); }
        }
        return ids;
    }

}
