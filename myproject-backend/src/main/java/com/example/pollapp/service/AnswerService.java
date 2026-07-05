package com.example.pollapp.service;

import com.example.pollapp.dto.AggregateResultResponse;
import com.example.pollapp.dto.AnswerEntryResponse;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AnswerService {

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
    public List<QuestionResultResponse> getResults(Long pollId, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        if (!poll.getCreator().getUsername().equals(requesterUsername)) {
            throw new NotFoundException("Poll not found: " + pollId);
        }

        List<Answer> allAnswers = answerRepository.findAllByQuestion_Poll_Id(pollId);
        Map<Long, List<Answer>> byQuestion = allAnswers.stream()
                .collect(Collectors.groupingBy(a -> a.getQuestion().getId()));

        return poll.getQuestions().stream()
                .map(q -> {
                    List<AnswerEntryResponse> entries = byQuestion
                            .getOrDefault(q.getId(), List.of())
                            .stream()
                            .map(a -> new AnswerEntryResponse(a.getRespondent().getUsername(), a.getValue()))
                            .collect(Collectors.toList());
                    return new QuestionResultResponse(q.getId(), q.getQuestionText(), q.getAnswerType(), entries);
                })
                .collect(Collectors.toList());
    }
    @Transactional(readOnly = true)
    public List<AggregateResultResponse> getAggregateResults(Long pollId, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        if (!poll.getCreator().getUsername().equals(requesterUsername)) {
            throw new NotFoundException("Poll not found: " + pollId);
        }

        List<Answer> allAnswers = answerRepository.findAllByQuestion_Poll_Id(pollId);
        Map<Long, List<Answer>> byQuestion = allAnswers.stream()
                .collect(Collectors.groupingBy(a -> a.getQuestion().getId()));

        return poll.getQuestions().stream()
                .map(q -> {
                    List<Answer> answers = byQuestion.getOrDefault(q.getId(), List.of());
                    Long countYes = null;
                    Long countNo = null;
                    Double average = null;

                    if (q.getAnswerType() == AnswerType.BOOLEAN) {
                        countYes = answers.stream().filter(a -> "true".equalsIgnoreCase(a.getValue())).count();
                        countNo = answers.stream().filter(a -> "false".equalsIgnoreCase(a.getValue())).count();
                    } else if (q.getAnswerType() == AnswerType.NUMERIC) {
                        OptionalDouble avg = answers.stream()
                                .mapToDouble(a -> {
                                    try { return Double.parseDouble(a.getValue()); }
                                    catch (NumberFormatException e) { return Double.NaN; }
                                })
                                .filter(v -> !Double.isNaN(v))
                                .average();
                        average = avg.isPresent() ? Math.round(avg.getAsDouble() * 100.0) / 100.0 : null;
                    }

                    return new AggregateResultResponse(
                            q.getId(), q.getQuestionText(), q.getAnswerType(),
                            countYes, countNo, average);
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MyAnswerResponse> getMyAnswers(Long pollId, String username) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));

        boolean isInvited = poll.getInvitedUsers().stream()
                .anyMatch(u -> u.getUsername().equals(username));
        boolean hasAnswered = answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(pollId, username);

        if (!isInvited && !poll.isPublic() && !hasAnswered) throw new NotFoundException("Poll not found: " + pollId);

        return answerRepository.findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(pollId, username)
                .stream()
                .map(a -> new MyAnswerResponse(a.getQuestion().getId(), a.getValue()))
                .collect(Collectors.toList());
    }
}
