package com.example.pollapp.controller;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.service.PollService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/polls")
@Tag(name = "Polls")
public class PollController {

    private final PollService pollService;

    public PollController(PollService pollService) {
        this.pollService = pollService;
    }

    @PostMapping
    @Operation(summary = "Create a new poll")
    public ResponseEntity<PollResponse> create(
            @Valid @RequestBody CreatePollRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        PollResponse response = pollService.create(request, principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}