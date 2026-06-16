package com.example.pollapp.service;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.QuestionResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.Poll;
import com.example.pollapp.model.Question;
import com.example.pollapp.model.User;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class PollService {

    private final PollRepository pollRepository;
    private final UserRepository userRepository;

    public PollService(PollRepository pollRepository, UserRepository userRepository) {
        this.pollRepository = pollRepository;
        this.userRepository = userRepository;
    }

    public PollResponse create(CreatePollRequest request, String creatorUsername) {
        if (pollRepository.existsByTitle(request.getTitle())) {
            throw new ConflictException("Poll with this title already exists");
        }

        User creator = userRepository.findByUsername(creatorUsername)
                .orElseThrow(() -> new NotFoundException("User not found: " + creatorUsername));

        Poll poll = new Poll();
        poll.setTitle(request.getTitle());
        poll.setDescription(request.getDescription());
        poll.setDueDate(request.getDueDate());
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

    private PollResponse toResponse(Poll poll) {
        List<QuestionResponse> questions = poll.getQuestions().stream()
                .map(q -> new QuestionResponse(q.getId(), q.getQuestionText(), q.getAnswerType()))
                .collect(Collectors.toList());
        return new PollResponse(
                poll.getId(),
                poll.getTitle(),
                poll.getDescription(),
                poll.getDueDate(),
                poll.isFinished(),
                poll.getCreator().getUsername(),
                questions
        );
    }
}
