package com.example.pollapp.service;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.DashboardStats;
import com.example.pollapp.dto.OptionResponse;
import com.example.pollapp.dto.PollCardView;
import com.example.pollapp.dto.PollCount;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.QuestionResponse;
import com.example.pollapp.dto.UpdatePollRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.model.Option;
import com.example.pollapp.model.Poll;
import com.example.pollapp.model.Question;
import com.example.pollapp.model.User;
import com.example.pollapp.repository.AnswerRepository;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.repository.QuestionRepository;
import com.example.pollapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PollService {

    private final PollRepository pollRepository;
    private final UserRepository userRepository;
    private final AnswerRepository answerRepository;
    private final QuestionRepository questionRepository;
    private final org.springframework.context.MessageSource messages;

    /** Zone used to interpret/display the wall-clock due dates from the UI (stored as UTC instants). */
    @Value("${app.time-zone:UTC}")
    private String appTimeZone = "UTC";

    public PollService(PollRepository pollRepository, UserRepository userRepository,
                       AnswerRepository answerRepository, QuestionRepository questionRepository,
                       org.springframework.context.MessageSource messages) {
        this.pollRepository = pollRepository;
        this.userRepository = userRepository;
        this.answerRepository = answerRepository;
        this.questionRepository = questionRepository;
        this.messages = messages;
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

    private Set<Long> answeredPollIds(String username) {
        return new HashSet<>(answerRepository.findDistinctPollIdsByRespondentUsername(username));
    }

    // ── Dashboard ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public DashboardStats dashboardStats(String username) {
        long created = pollRepository.countByCreator_Username(username);
        // "Closed" = finished OR past its due date — matches the card badges (toCards) so the tiles
        // don't disagree with the list during the window before the scheduler flips the flag.
        long closed = pollRepository.countClosedByCreator(username, Instant.now());
        long voted = answerRepository.countDistinctPollsByRespondentUsername(username);
        long pendingInvites = pollRepository.countPendingInvites(username, Instant.now());
        return new DashboardStats(created, created - closed, closed, voted, pendingInvites);
    }

    /** "My polls" dashboard section: enriched cards with optional title search + status filter. */
    @Transactional(readOnly = true)
    public Page<PollCardView> listMyPollCards(String username, Pageable pageable, String query, String status) {
        String q = query == null ? "" : query.trim();
        String st = (status == null || status.isBlank()) ? "all" : status.trim();
        Page<Poll> page = pollRepository.searchByCreator(username, q, st, Instant.now(), pageable);
        List<PollCardView> cards = toCards(page.getContent());
        return new PageImpl<>(cards, pageable, page.getTotalElements());
    }

    /** "Invited to vote" cards (viewer's vote status included), optionally filtered by title. */
    @Transactional(readOnly = true)
    public List<PollCardView> listInvitedCards(String username, String query) {
        Instant now = Instant.now();
        Set<Long> answered = answeredPollIds(username);
        List<Poll> polls = pollRepository.findAllByInvitedUsers_UsernameOrderByDueDateDesc(username).stream()
                .filter(poll -> !answered.contains(poll.getId()))
                .filter(poll -> poll.getDueDate() == null || poll.getDueDate().isAfter(now))
                .filter(titleMatches(query))
                .collect(Collectors.toList());
        return toCards(polls);
    }

    /** "Public polls" cards (viewer's vote status included), optionally filtered by title. */
    @Transactional(readOnly = true)
    public List<PollCardView> listPublicCards(String username, String query) {
        Instant now = Instant.now();
        Set<Long> answered = answeredPollIds(username);
        // Own polls and explicit invites are already excluded by the query (no per-poll collection walk).
        List<Poll> polls = pollRepository.findSelectablePublicPolls(username).stream()
                .filter(poll -> !poll.isFinished())
                .filter(poll -> poll.getDueDate() == null || poll.getDueDate().isAfter(now))
                .filter(poll -> !answered.contains(poll.getId()))
                .filter(titleMatches(query))
                .collect(Collectors.toList());
        return toCards(polls);
    }

    private java.util.function.Predicate<Poll> titleMatches(String query) {
        if (query == null || query.isBlank()) {
            return poll -> true;
        }
        String needle = query.trim().toLowerCase();
        return poll -> poll.getTitle().toLowerCase().contains(needle);
    }

    /** Builds enriched cards for a list of polls, fetching question/response counts in two queries. */
    private List<PollCardView> toCards(List<Poll> polls) {
        if (polls.isEmpty()) {
            return List.of();
        }
        List<Long> ids = polls.stream().map(Poll::getId).collect(Collectors.toList());
        Map<Long, Long> questionCounts = questionRepository.countQuestionsByPollIds(ids).stream()
                .collect(Collectors.toMap(PollCount::getPollId, PollCount::getCnt));
        Map<Long, Long> responseCounts = answerRepository.countRespondentsByPollIds(ids).stream()
                .collect(Collectors.toMap(PollCount::getPollId, PollCount::getCnt));
        Instant now = Instant.now();
        return polls.stream().map(poll -> {
            boolean closed = poll.isClosedAt(now);
            return new PollCardView(
                    poll.getId(), poll.getTitle(), toLocal(poll.getDueDate()),
                    poll.isFinished(), closed, poll.isPublic(), poll.getCreator().getUsername(),
                    questionCounts.getOrDefault(poll.getId(), 0L).intValue(),
                    responseCounts.getOrDefault(poll.getId(), 0L),
                    dueLabel(poll.getDueDate(), closed, now));
        }).collect(Collectors.toList());
    }

    /** Human-readable, localized deadline label for the dashboard cards. */
    private String dueLabel(Instant due, boolean closed, Instant now) {
        java.util.Locale locale = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        if (closed) {
            return messages.getMessage("due.closed", null, locale);
        }
        if (due == null) {
            return messages.getMessage("due.nodeadline", null, locale);
        }
        Duration left = Duration.between(now, due);
        long days = left.toDays();
        if (days >= 1) {
            return messages.getMessage(days == 1 ? "due.day" : "due.days", new Object[]{days}, locale);
        }
        long hours = left.toHours();
        if (hours >= 1) {
            return messages.getMessage(hours == 1 ? "due.hour" : "due.hours", new Object[]{hours}, locale);
        }
        long minutes = Math.max(1, left.toMinutes());
        return messages.getMessage(minutes == 1 ? "due.minute" : "due.minutes", new Object[]{minutes}, locale);
    }

    @Transactional
    public PollResponse create(CreatePollRequest request, String creatorUsername) {
        // Title uniqueness is per creator (matches the composite unique constraint on Poll).
        if (pollRepository.existsByTitleAndCreator_Username(request.getTitle(), creatorUsername)) {
            throw new ConflictException("You already have a poll with this title");
        }

        User creator = userRepository.findByUsername(creatorUsername)
                .orElseThrow(() -> new NotFoundException("User not found: " + creatorUsername));

        Poll poll = new Poll();
        poll.setTitle(request.getTitle());
        poll.setDescription(request.getDescription());
        poll.setDueDate(toInstant(request.getDueDate()));
        poll.setPublic(request.isPublic());
        poll.setCreator(creator);

        List<Question> questions = request.getQuestions().stream()
                .map(qr -> {
                    Question q = new Question();
                    q.setQuestionText(qr.getQuestionText());
                    q.setAnswerType(qr.getAnswerType());
                    q.setPoll(poll);
                    applyOptions(q, qr.getOptions());
                    return q;
                })
                .collect(Collectors.toList());
        poll.setQuestions(questions);

        // Attach any users invited at creation time. Mirrors invite(): the creator is skipped and
        // unknown usernames are rejected. There is no limit on how many users may be invited.
        if (request.getInvitees() != null) {
            Set<String> targets = request.getInvitees().stream()
                    .filter(name -> name != null && !name.isBlank())
                    .map(String::trim)
                    .filter(name -> !name.equals(creatorUsername))
                    .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
            for (String name : targets) {
                User target = userRepository.findByUsername(name)
                        .orElseThrow(() -> new NotFoundException("User not found: " + name));
                poll.getInvitedUsers().add(target);
            }
        }

        Poll saved = pollRepository.save(poll);
        return toResponse(saved);
    }

    @Transactional
    public PollResponse update(Long pollId, UpdatePollRequest request, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        if (poll.isFinished()) throw new ConflictException("Cannot update a finished poll");

        if (!poll.getTitle().equals(request.getTitle())
                && pollRepository.existsByTitleAndCreator_Username(request.getTitle(), requesterUsername)) {
            throw new ConflictException("You already have a poll with this title");
        }

        // A NEW due date (different from the current one) must be in the future. Re-sending the
        // existing due date — the edit form pre-fills it — is allowed even if it has already passed,
        // so editing title/description does not fail on an expired poll.
        Instant newDueDate = toInstant(request.getDueDate());
        if (newDueDate != null
                && !newDueDate.equals(poll.getDueDate())
                && !newDueDate.isAfter(Instant.now())) {
            throw new ConflictException("New due date must be in the future");
        }

        poll.setTitle(request.getTitle());
        poll.setDescription(request.getDescription());
        poll.setDueDate(newDueDate);
        poll.setPublic(request.isPublic());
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

    /** Creator manually closes an open poll (sets finished); mirrors the scheduler's auto-close. */
    @Transactional
    public PollResponse finish(Long pollId, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        if (poll.isFinished()) throw new ConflictException("Poll is already finished");

        poll.setFinished(true);
        return toResponse(pollRepository.save(poll));
    }

    @Transactional
    public void delete(Long pollId, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        // Answers reference the poll's questions by FK; remove them first so the cascade
        // delete of questions (orphanRemoval on Poll.questions) does not hit a constraint.
        answerRepository.deleteByPollId(pollId);
        pollRepository.delete(poll);
    }

    // --- Question CRUD (questions live inside a poll; creator-only, poll must be open) ---

    @Transactional
    public QuestionResponse addQuestion(Long pollId, String questionText, AnswerType answerType,
                                        List<String> options, String requesterUsername) {
        Poll poll = requireEditablePoll(pollId, requesterUsername);
        Question q = new Question();
        q.setQuestionText(questionText);
        q.setAnswerType(answerType);
        q.setPoll(poll);
        applyOptions(q, options);
        poll.getQuestions().add(q);
        pollRepository.save(poll);
        return toQuestionResponse(q);
    }

    @Transactional(readOnly = true)
    public boolean hasAnswers(Long pollId) {
        return answerRepository.existsByQuestion_Poll_Id(pollId);
    }

    /** Marks every still-open poll whose due date has passed as finished. Returns how many closed. */
    @Transactional
    public int closeExpiredPolls() {
        return pollRepository.closeExpired(Instant.now());
    }

    @Transactional(readOnly = true)
    public QuestionResponse getQuestion(Long pollId, Long questionId, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        Question q = findQuestion(poll, questionId);
        return toQuestionResponse(q);
    }

    @Transactional
    public void updateQuestion(Long pollId, Long questionId, String questionText, AnswerType answerType,
                               List<String> options, String requesterUsername) {
        Poll poll = requireEditablePoll(pollId, requesterUsername);
        Question q = findQuestion(poll, questionId);
        q.setQuestionText(questionText);
        q.setAnswerType(answerType);
        applyOptions(q, options);
        pollRepository.save(poll);
    }

    @Transactional
    public void deleteQuestion(Long pollId, Long questionId, String requesterUsername) {
        Poll poll = requireEditablePoll(pollId, requesterUsername);
        Question q = findQuestion(poll, questionId);
        if (poll.getQuestions().size() == 1) {
            throw new ConflictException("A poll must keep at least one question");
        }
        // Remove answers to this question first, then let orphanRemoval delete the question.
        answerRepository.deleteByQuestionId(questionId);
        poll.getQuestions().remove(q);
        pollRepository.save(poll);
    }

    /**
     * Loads a poll and asserts it may have its questions changed: the requester is its creator,
     * it is not finished, and no answers have been submitted yet. The last rule keeps the
     * invariant that every respondent answered the same, type-consistent set of questions.
     */
    private Poll requireEditablePoll(Long pollId, String requesterUsername) {
        Poll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll not found: " + pollId));
        requireCreator(poll, requesterUsername);
        if (poll.isFinished()) {
            throw new ConflictException("Cannot modify questions of a finished poll");
        }
        if (answerRepository.existsByQuestion_Poll_Id(pollId)) {
            throw new ConflictException("Cannot change questions after answers have been submitted");
        }
        return poll;
    }

    private Question findQuestion(Poll poll, Long questionId) {
        return poll.getQuestions().stream()
                .filter(q -> q.getId().equals(questionId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Question not found: " + questionId));
    }

    /**
     * Rebuilds a question's options from the supplied texts. For choice questions at least two
     * non-blank options are required; for other types options are cleared/ignored.
     */
    private void applyOptions(Question q, List<String> optionTexts) {
        q.getOptions().clear();
        if (!q.getAnswerType().isChoice()) {
            return;
        }
        List<String> cleaned = (optionTexts == null ? List.<String>of() : optionTexts).stream()
                .map(s -> s == null ? "" : s.trim())
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        if (cleaned.size() < 2) {
            throw new ConflictException("A choice question needs at least two options");
        }
        for (String text : cleaned) {
            Option o = new Option();
            o.setText(text);
            o.setQuestion(q);
            q.getOptions().add(o);
        }
    }

    private QuestionResponse toQuestionResponse(Question q) {
        List<OptionResponse> opts = q.getOptions().stream()
                .map(o -> new OptionResponse(o.getId(), o.getText()))
                .collect(Collectors.toList());
        return new QuestionResponse(q.getId(), q.getQuestionText(), q.getAnswerType(), opts);
    }

    private void requireCreator(Poll poll, String username) {
        if (!poll.getCreator().getUsername().equals(username)) {
            throw new NotFoundException("Poll not found: " + poll.getId());
        }
    }

    private ZoneId zone() {
        return ZoneId.of(appTimeZone);
    }

    /** UI wall-clock time (in the app zone) -> stored UTC instant. */
    private Instant toInstant(LocalDateTime wallClock) {
        return wallClock == null ? null : wallClock.atZone(zone()).toInstant();
    }

    /** Stored UTC instant -> UI wall-clock time (in the app zone). */
    private LocalDateTime toLocal(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, zone());
    }

    private PollResponse toResponse(Poll poll) {
        List<QuestionResponse> questions = poll.getQuestions().stream()
                .map(this::toQuestionResponse)
                .collect(Collectors.toList());
        List<String> invitedUsernames = poll.getInvitedUsers().stream()
                .map(User::getUsername)
                .sorted()
                .collect(Collectors.toList());
        return new PollResponse(
                poll.getId(),
                poll.getTitle(),
                poll.getDescription(),
                toLocal(poll.getDueDate()),
                poll.isFinished(),
                poll.isClosedAt(Instant.now()),
                poll.isPublic(),
                poll.getCreator().getUsername(),
                questions,
                invitedUsernames
        );
    }
}