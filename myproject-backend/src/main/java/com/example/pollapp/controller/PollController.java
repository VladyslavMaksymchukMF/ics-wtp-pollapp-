package com.example.pollapp.controller;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.InviteRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.UpdatePollRequest;
import com.example.pollapp.service.PollService;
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
@Tag(name = "Polls")
public class PollController {

    private final PollService pollService;

    public PollController(PollService pollService) {
        this.pollService = pollService;
    }

    @GetMapping
    @Operation(summary = "List polls created by the authenticated user")
    public ResponseEntity<List<PollResponse>> list(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.listByCreator(principal.getUsername()));
    }

    @GetMapping("/invited")
    @Operation(summary = "List polls the authenticated user is invited to")
    public ResponseEntity<List<PollResponse>> invited(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.listInvited(principal.getUsername()));
    }

    @GetMapping("/public")
    @Operation(summary = "List public polls open to the authenticated user")
    public ResponseEntity<List<PollResponse>> publicPolls(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.listPublic(principal.getUsername()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single poll by ID")
    public ResponseEntity<PollResponse> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.getById(id, principal.getUsername()));
    }

    @PostMapping
    @Operation(summary = "Create a new poll")
    public ResponseEntity<PollResponse> create(
            @Valid @RequestBody CreatePollRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pollService.create(request, principal.getUsername()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update poll title, description, dueDate (creator only, not finished)")
    public ResponseEntity<PollResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePollRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.update(id, request, principal.getUsername()));
    }

    @PostMapping("/{id}/invites")
    @Operation(summary = "Invite a user to a poll (creator only)")
    public ResponseEntity<PollResponse> invite(
            @PathVariable Long id,
            @Valid @RequestBody InviteRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.invite(id, request.getUsername(), principal.getUsername()));
    }

    @DeleteMapping("/{id}/invites/{username}")
    @Operation(summary = "Remove an invited user (creator only)")
    public ResponseEntity<PollResponse> removeInvite(
            @PathVariable Long id,
            @PathVariable String username,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.removeInvite(id, username, principal.getUsername()));
    }

    @PostMapping("/{id}/finish")
    @Operation(summary = "Close a poll (creator only)")
    public ResponseEntity<PollResponse> finish(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(pollService.finish(id, principal.getUsername()));
    }
}