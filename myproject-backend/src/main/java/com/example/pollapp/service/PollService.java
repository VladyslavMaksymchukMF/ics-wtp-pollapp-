package com.example.pollapp.service;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.PollSummaryResponse;
import com.example.pollapp.dto.QuestionResponse;
import com.example.pollapp.dto.UpdatePollRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.Poll;
import com.example.pollapp.model.Question;
import com.example.pollapp.model.User;
import com.example.pollapp.repository.AnswerRepository;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PollService {

    private final PollRepository pollRepository;
    private final UserRepository userRepository;
    private final AnswerRepository answerRepository;

    public PollService(PollRepository pollRepository, UserRepository userRepository, AnswerRepository answerRepository) {
        this.pollRepository = pollRepository;
        this.userRepository = userRepository;
        this.answerRepository = answerRepository;
    }

    @Transactional(readOnly = true)
    public PollResponse getById(Long id, String requesterUsername) {
        Poll poll = pollRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + id));
        boolean isCreator = poll.getCreator().getUsername().equals(requesterUsername);
        boolean isInvited = poll.getInvitedUsers().stream()
                .anyMatch(u -> u.getUsername().equals(requesterUsername));
        // hasAnswered keeps a poll reachable for users whose invite was removed after they
        // answered (mirrors AnswerService.getMyAnswers); checked last to avoid the extra
        // query on the common paths.
        if (!isCreator && !isInvited && !poll.isPublic()
                && !answerRepository.existsByQuestion_Poll_IdAndRespondent_Username(id, requesterUsername)) {
            throw new NotFoundException("Poll not found: " + id);
        }
        return toResponse(poll);
    }

    @Transactional(readOnly = true)
    public List<PollResponse> listByCreator(String creatorUsername) {
        return pollRepository.findAllByCreator_UsernameOrderByDueDateDesc(creatorUsername)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<PollSummaryResponse> listAnsweredByUser(String username) {
        List<Long> pollIds = answerRepository.findDistinctPollIdsByRespondentUsername(username);
        if (pollIds.isEmpty()) return List.of();
        return pollRepository.findAllById(pollIds).stream()
                .map(this::toSummary)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<PollResponse> listPublic(String username) {
        // Public polls are visible to every authenticated user. Skip finished ones (nothing to
        // answer), the ones already shown elsewhere on the dashboard (own polls, explicit
        // invites) and the ones already answered.
        Set<Long> answeredPollIds = answeredPollIds(username);
        return pollRepository.findAllByIsPublicTrueOrderByDueDateDesc()
                .stream()
                .filter(poll -> !poll.isFinished())
                .filter(poll -> !poll.getCreator().getUsername().equals(username))
                .filter(poll -> poll.getInvitedUsers().stream()
                        .noneMatch(u -> u.getUsername().equals(username)))
                .filter(poll -> !answeredPollIds.contains(poll.getId()))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<PollResponse> listInvited(String username) {
        Set<Long> answeredPollIds = answeredPollIds(username);
        return pollRepository.findAllByInvitedUsers_UsernameOrderByDueDateDesc(username)
                .stream()
                .filter(poll -> !answeredPollIds.contains(poll.getId()))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private Set<Long> answeredPollIds(String username) {
        return new HashSet<>(answerRepository.findDistinctPollIdsByRespondentUsername(username));
    }

    @Transactional
    public PollResponse create(CreatePollRequest request, String creatorUsername) {
        // Title uniqueness is enforced globally (across all users), matching the DB unique constraint on Poll.title.
        if (pollRepository.existsByTitle(request.getTitle())) {
            throw new ConflictException("Poll with this title already exists");
        }

        User creator = userRepository.findByUsername(creatorUsername)
                .orElseThrow(() -> new NotFoundException("User not found: " + creatorUsername));

        Poll poll = new Poll();
        poll.setTitle(request.getTitle());
        poll.setDescription(request.getDescription());
        poll.setDueDate(request.getDueDate());
        poll.setPublic(request.isPublic());
        poll.setCreator(creator);

        List<Question> questions = request.getQuestions().stream()
                .map(qr -> {
                    Question q = new Question();
                    q.setQuestionText(qr.getQuestionText());
                    q.setAnswerType(qr.getAnswerType());
                    q.setPoll(poll);
                    return q;
                })
                .collect(Collectors.toList());
        poll.setQuestions(questions);

        Poll saved = pollRepository.save(poll);
        return toResponse(saved);
    }

    @Transactional
    public PollResponse update(Long pollId, UpdatePollRequest request, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        if (poll.isFinished()) throw new ConflictException("Cannot update a finished poll");

        if (!poll.getTitle().equals(request.getTitle()) && pollRepository.existsByTitle(request.getTitle())) {
            throw new ConflictException("Poll with this title already exists");
        }

        // If caller is explicitly setting a NEW due date (different calendar date), it must be in the future.
        // Re-sending the current (possibly past) due date — including with a different time component —
        // is allowed so that editing title/description does not fail on an expired poll.
        if (request.getDueDate() != null
                && (poll.getDueDate() == null
                        || !request.getDueDate().toLocalDate().equals(poll.getDueDate().toLocalDate()))
                && !request.getDueDate().isAfter(LocalDateTime.now())) {
            throw new ConflictException("New due date must be in the future");
        }

        poll.setTitle(request.getTitle());
        poll.setDescription(request.getDescription());
        poll.setDueDate(request.getDueDate());
        return toResponse(pollRepository.save(poll));
    }

    @Transactional
    public PollResponse invite(Long pollId, String targetUsername, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        if (poll.isFinished()) throw new ConflictException("Cannot invite to a finished poll");

        User target = userRepository.findByUsername(targetUsername)
                .orElseThrow(() -> new NotFoundException("User not found: " + targetUsername));
        if (target.getUsername().equals(requesterUsername)) {
            throw new ConflictException("Creator cannot invite themselves");
        }
        if (poll.getInvitedUsers().stream().anyMatch(u -> u.getUsername().equals(targetUsername))) {
            throw new ConflictException("User already invited: " + targetUsername);
        }
        if (poll.getInvitedUsers().size() >= 3) {
            throw new ConflictException("Cannot invite more than 3 users to a poll");
        }

        poll.getInvitedUsers().add(target);
        return toResponse(pollRepository.save(poll));
    }

    @Transactional
    public PollResponse removeInvite(Long pollId, String targetUsername, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        // Fix #6: mirror the finished guard that invite() already has
        if (poll.isFinished()) throw new ConflictException("Cannot modify invites on a finished poll");

        poll.getInvitedUsers().removeIf(u -> u.getUsername().equals(targetUsername));
        return toResponse(pollRepository.save(poll));
    }

    @Transactional
    public PollResponse finish(Long pollId, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        if (poll.isFinished()) throw new ConflictException("Poll is already finished");

        poll.setFinished(true);
        return toResponse(pollRepository.save(poll));
    }

    private void requireCreator(Poll poll, String username) {
        if (!poll.getCreator().getUsername().equals(username)) {
            throw new NotFoundException("Poll not found: " + poll.getId());
        }
    }

    private PollSummaryResponse toSummary(Poll poll) {
        return new PollSummaryResponse(
                poll.getId(),
                poll.getTitle(),
                poll.getDueDate(),
                poll.isFinished(),
                poll.getCreator().getUsername()
        );
    }

    private PollResponse toResponse(Poll poll) {
        List<QuestionResponse> questions = poll.getQuestions().stream()
                .map(q -> new QuestionResponse(q.getId(), q.getQuestionText(), q.getAnswerType()))
                .collect(Collectors.toList());
        List<String> invitedUsernames = poll.getInvitedUsers().stream()
                .map(User::getUsername)
                .sorted()
                .collect(Collectors.toList());
        return new PollResponse(
                poll.getId(),
                poll.getTitle(),
                poll.getDescription(),
                poll.getDueDate(),
                poll.isFinished(),
                poll.isPublic(),
                poll.getCreator().getUsername(),
                questions,
                invitedUsernames
        );
    }
}