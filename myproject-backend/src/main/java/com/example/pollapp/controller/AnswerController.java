package com.example.pollapp.controller;

import com.example.pollapp.dto.AggregateResultResponse;
import com.example.pollapp.dto.MyAnswerResponse;
import com.example.pollapp.dto.QuestionResultResponse;
import com.example.pollapp.dto.SubmitAnswersRequest;
import com.example.pollapp.service.AnswerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/polls")
@Tag(name = "Answers")
public class AnswerController {

    private final AnswerService answerService;

    public AnswerController(AnswerService answerService) {
        this.answerService = answerService;
    }

    @PostMapping("/{id}/answers")
    @Operation(summary = "Submit answers for a poll (invited users only)")
    public ResponseEntity<Void> submit(
            @PathVariable Long id,
            @Valid @RequestBody SubmitAnswersRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        answerService.submit(id, request.getAnswers(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/{id}/answers")
    @Operation(summary = "Get all poll results (creator only)")
    public ResponseEntity<List<QuestionResultResponse>> results(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(answerService.getResults(id, principal.getUsername()));
    }

    @GetMapping("/{id}/my-answers")
    @Operation(summary = "Get current user's submitted answers")
    public ResponseEntity<List<MyAnswerResponse>> myAnswers(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(answerService.getMyAnswers(id, principal.getUsername()));
    }

    @GetMapping("/{id}/aggregates")
    @Operation(summary = "Get aggregated results for a poll (creator only, finished poll)")
    public ResponseEntity<List<AggregateResultResponse>> aggregates(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(answerService.getAggregateResults(id, principal.getUsername()));
    }
}