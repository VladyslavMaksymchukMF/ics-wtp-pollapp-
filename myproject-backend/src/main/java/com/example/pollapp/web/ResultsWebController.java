package com.example.pollapp.web;

import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.service.AnswerService;
import com.example.pollapp.service.PollService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Server-rendered results page. Access policy lives in {@link AnswerService#getPollResults}:
 * the creator always, a respondent after voting, anyone once the poll is closed.
 */
@Controller
@RequestMapping("/polls/{pollId}/results")
public class ResultsWebController {

    private final PollService pollService;
    private final AnswerService answerService;

    public ResultsWebController(PollService pollService, AnswerService answerService) {
        this.pollService = pollService;
        this.answerService = answerService;
    }

    @GetMapping
    public String results(@PathVariable Long pollId,
                          @AuthenticationPrincipal UserDetails principal,
                          Model model,
                          RedirectAttributes flash) {
        String user = principal.getUsername();
        try {
            PollResponse poll = pollService.getById(pollId, user);
            model.addAttribute("poll", poll);
            model.addAttribute("results", answerService.getPollResults(pollId, user));
            // Show the viewer their own submitted answers (if they voted).
            if (answerService.hasAnswered(pollId, user)) {
                model.addAttribute("myAnswers", answerService.getMyAnswers(pollId, user));
            }
            return "polls/results";
        } catch (ConflictException ex) {
            // Results not available yet (e.g. hasn't voted and poll still open) — go back with a note.
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/polls/" + pollId + "/vote";
        }
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(NotFoundException ex, Model model) {
        model.addAttribute("message", ex.getMessage());
        return "error/not-found";
    }
}
