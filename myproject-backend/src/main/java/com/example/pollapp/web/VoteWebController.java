package com.example.pollapp.web;

import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.QuestionResponse;
import com.example.pollapp.dto.SubmitAnswerRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.service.AnswerService;
import com.example.pollapp.service.PollService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-rendered voting: renders a poll's questions with the right inputs per answer type and
 * submits the responses through {@link AnswerService}. Creators are redirected to the detail page;
 * users who already voted or hit a closed poll are sent to the results page.
 */
@Controller
@RequestMapping("/polls/{pollId}/vote")
public class VoteWebController {

    private final PollService pollService;
    private final AnswerService answerService;

    public VoteWebController(PollService pollService, AnswerService answerService) {
        this.pollService = pollService;
        this.answerService = answerService;
    }

    @GetMapping
    public String voteForm(@PathVariable Long pollId,
                           @AuthenticationPrincipal UserDetails principal,
                           Model model,
                           RedirectAttributes flash) {
        String user = principal.getUsername();
        PollResponse poll = pollService.getById(pollId, user); // enforces visibility

        if (poll.getCreatorUsername().equals(user)) {
            return "redirect:/polls/" + pollId; // creators manage, they don't vote
        }
        if (answerService.hasAnswered(pollId, user)) {
            return "redirect:/polls/" + pollId + "/results";
        }
        if (poll.isClosed()) {
            flash.addFlashAttribute("error", "This poll is closed.");
            return "redirect:/polls/" + pollId + "/results";
        }
        model.addAttribute("poll", poll);
        return "polls/vote";
    }

    @PostMapping
    public String submit(@PathVariable Long pollId,
                         @RequestParam MultiValueMap<String, String> params,
                         @AuthenticationPrincipal UserDetails principal,
                         Model model,
                         RedirectAttributes flash) {
        String user = principal.getUsername();
        PollResponse poll = pollService.getById(pollId, user);

        List<SubmitAnswerRequest> requests = new ArrayList<>();
        for (QuestionResponse q : poll.getQuestions()) {
            List<String> values = params.get("q_" + q.getId());
            String value = switch (q.getAnswerType()) {
                case MULTIPLE_CHOICE -> values == null ? "" : String.join(",", values);
                default -> (values == null || values.isEmpty() || values.get(0) == null) ? "" : values.get(0);
            };
            SubmitAnswerRequest req = new SubmitAnswerRequest();
            req.setQuestionId(q.getId());
            req.setValue(value);
            requests.add(req);
        }

        try {
            answerService.submit(pollId, requests, user);
            flash.addFlashAttribute("message", "Thanks for voting!");
            return "redirect:/polls/" + pollId + "/results";
        } catch (ConflictException ex) {
            // Re-render the form instead of redirecting so the user's answers are not lost. The
            // raw request params (keyed q_<id>) let the template re-select/refill every input.
            model.addAttribute("poll", poll);
            model.addAttribute("submitted", params);
            model.addAttribute("error", ex.getMessage());
            return "polls/vote";
        }
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(NotFoundException ex, Model model) {
        model.addAttribute("message", ex.getMessage());
        return "error/not-found";
    }
}
