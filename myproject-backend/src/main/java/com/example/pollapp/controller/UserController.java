package com.example.pollapp.controller;

import com.example.pollapp.dto.PollSummaryResponse;
import com.example.pollapp.dto.UserStatsResponse;
import com.example.pollapp.repository.AnswerRepository;
import com.example.pollapp.repository.PollRepository;
import com.example.pollapp.service.PollService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users")
public class UserController {

    private final PollRepository pollRepository;
    private final AnswerRepository answerRepository;
    private final PollService pollService;

    public UserController(PollRepository pollRepository, AnswerRepository answerRepository,
                          PollService pollService) {
        this.pollRepository = pollRepository;
        this.answerRepository = answerRepository;
        this.pollService = pollService;
    }

    @GetMapping("/me/stats")
    @Operation(summary = "Get statistics for the authenticated user")
    public ResponseEntity<UserStatsResponse> myStats(@AuthenticationPrincipal UserDetails principal) {
        String username = principal.getUsername();
        long created = pollRepository.countByCreator_Username(username);
        long participated = answerRepository.countDistinctPollsByRespondentUsername(username);
        return ResponseEntity.ok(new UserStatsResponse(created, participated));
    }

    @GetMapping("/me/polls/answered")
    @Operation(summary = "List polls the authenticated user has submitted answers to")
    public ResponseEntity<List<PollSummaryResponse>> myAnsweredPolls(
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.listAnsweredByUser(principal.getUsername()));
    }
}