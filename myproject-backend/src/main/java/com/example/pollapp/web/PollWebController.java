package com.example.pollapp.web;

import com.example.pollapp.dto.CreatePollRequest;
import com.example.pollapp.dto.CreateQuestionRequest;
import com.example.pollapp.dto.PollResponse;
import com.example.pollapp.dto.UpdatePollRequest;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.service.PollService;
import com.example.pollapp.service.UserService;
import jakarta.validation.groups.Default;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Server-rendered (Thymeleaf) CRUD for polls. Thin: it delegates all business rules to
 * {@link PollService} and only maps between the form objects and the service DTOs.
 */
@Controller
@RequestMapping("/polls")
public class PollWebController {

    private final PollService pollService;
    private final UserService userService;

    public PollWebController(PollService pollService, UserService userService) {
        this.pollService = pollService;
        this.userService = userService;
    }

    @ModelAttribute("answerTypes")
    public AnswerType[] answerTypes() {
        return AnswerType.values();
    }

    // READ — dashboard: stats + enriched, searchable/filterable poll cards
    @GetMapping
    public String list(@AuthenticationPrincipal UserDetails principal,
                       @PageableDefault(size = 5, sort = "dueDate", direction = Sort.Direction.DESC) Pageable pageable,
                       @RequestParam(name = "q", required = false) String q,
                       @RequestParam(name = "filter", required = false, defaultValue = "all") String filter,
                       Model model) {
        String user = principal.getUsername();
        model.addAttribute("stats", pollService.dashboardStats(user));
        Page<com.example.pollapp.dto.PollCardView> page = pollService.listMyPollCards(user, pageable, q, filter);
        model.addAttribute("page", page);
        model.addAttribute("polls", page.getContent());
        // Polls the user can act on but did not create (open, not yet answered, not past due).
        model.addAttribute("invitedPolls", pollService.listInvitedCards(user, q));
        model.addAttribute("publicPolls", pollService.listPublicCards(user, q));
        model.addAttribute("q", q);
        model.addAttribute("filter", filter);
        return "polls/list";
    }

    // READ — single poll detail
    @GetMapping("/{id}")
    public String detail(@PathVariable Long id,
                         @AuthenticationPrincipal UserDetails principal,
                         Model model) {
        PollResponse poll = pollService.getById(id, principal.getUsername());
        boolean isOwner = poll.getCreatorUsername().equals(principal.getUsername());
        // Questions can only be managed before the poll is finished AND before any answers exist
        // (changing the question set afterwards would make respondents' answer sets inconsistent).
        boolean canManage = isOwner && !poll.isFinished() && !pollService.hasAnswers(id);
        // Invites can be changed by the creator while the poll is open (even after answers arrive).
        // New invites only make sense for a private poll (a public poll is open to everyone), so the
        // add form is additionally gated on !isPublic in the template; removing stays available.
        boolean canInvite = isOwner && !poll.isFinished();
        model.addAttribute("poll", poll);
        model.addAttribute("isOwner", isOwner);
        model.addAttribute("canManage", canManage);
        model.addAttribute("canInvite", canInvite);
        if (canInvite && !poll.isPublic()) {
            // Users not yet invited (and not the creator) — the pick-list for the invite dropdown.
            List<String> invitable = new ArrayList<>(userService.listInvitableUsers(principal.getUsername()));
            invitable.removeAll(poll.getInvitedUsernames());
            model.addAttribute("invitableUsers", invitable);
        }
        return "polls/detail";
    }

    // INVITES — add an invited user (creator, open poll, max 3)
    @PostMapping("/{id}/invites")
    public String invite(@PathVariable Long id,
                         @RequestParam String username,
                         @AuthenticationPrincipal UserDetails principal,
                         RedirectAttributes flash) {
        try {
            pollService.invite(id, username, principal.getUsername());
            flash.addFlashAttribute("message", "Invited " + username);
        } catch (ConflictException | NotFoundException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/polls/" + id;
    }

    // INVITES — remove an invited user
    @PostMapping("/{id}/invites/{username}/delete")
    public String removeInvite(@PathVariable Long id,
                               @PathVariable String username,
                               @AuthenticationPrincipal UserDetails principal,
                               RedirectAttributes flash) {
        try {
            pollService.removeInvite(id, username, principal.getUsername());
            flash.addFlashAttribute("message", "Removed " + username);
        } catch (ConflictException | NotFoundException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/polls/" + id;
    }

    // CREATE — show empty form
    @GetMapping("/new")
    public String newForm(@AuthenticationPrincipal UserDetails principal, Model model) {
        PollForm form = new PollForm();
        form.getQuestions().add(new QuestionForm()); // start with one empty question row
        model.addAttribute("pollForm", form);
        model.addAttribute("editing", false);
        model.addAttribute("invitableUsers", userService.listInvitableUsers(principal.getUsername()));
        return "polls/form";
    }

    // CREATE — submit
    @PostMapping
    public String create(@Validated({Default.class, OnCreate.class}) @ModelAttribute("pollForm") PollForm form,
                         BindingResult binding,
                         @AuthenticationPrincipal UserDetails principal,
                         Model model,
                         RedirectAttributes flash) {
        if (binding.hasErrors()) {
            model.addAttribute("editing", false);
            model.addAttribute("invitableUsers", userService.listInvitableUsers(principal.getUsername()));
            return "polls/form";
        }
        try {
            PollResponse created = pollService.create(toCreateRequest(form), principal.getUsername());
            flash.addFlashAttribute("message", "Poll created");
            return "redirect:/polls/" + created.getId();
        } catch (ConflictException | NotFoundException ex) {
            binding.reject("conflict", ex.getMessage());
            model.addAttribute("editing", false);
            model.addAttribute("invitableUsers", userService.listInvitableUsers(principal.getUsername()));
            return "polls/form";
        }
    }

    // UPDATE — show pre-filled form (title/description/dueDate; questions are not editable)
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id,
                           @AuthenticationPrincipal UserDetails principal,
                           Model model) {
        PollResponse poll = pollService.getById(id, principal.getUsername());
        if (!poll.getCreatorUsername().equals(principal.getUsername())) {
            throw new NotFoundException("Poll not found: " + id);
        }
        model.addAttribute("pollForm", toForm(poll));
        model.addAttribute("pollId", id);
        model.addAttribute("existingQuestions", poll.getQuestions());
        model.addAttribute("editing", true);
        return "polls/form";
    }

    // UPDATE — submit
    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Validated @ModelAttribute("pollForm") PollForm form,
                         BindingResult binding,
                         @AuthenticationPrincipal UserDetails principal,
                         Model model,
                         RedirectAttributes flash) {
        if (binding.hasErrors()) {
            model.addAttribute("pollId", id);
            model.addAttribute("editing", true);
            return "polls/form";
        }
        try {
            UpdatePollRequest request = new UpdatePollRequest();
            request.setTitle(form.getTitle());
            request.setDescription(form.getDescription());
            request.setDueDate(form.getDueDate());
            request.setPublic(form.isPublicPoll());
            pollService.update(id, request, principal.getUsername());
            flash.addFlashAttribute("message", "Poll updated");
            return "redirect:/polls/" + id;
        } catch (ConflictException ex) {
            binding.reject("conflict", ex.getMessage());
            model.addAttribute("pollId", id);
            model.addAttribute("editing", true);
            return "polls/form";
        }
    }

    // CLOSE — creator manually closes an open poll
    @PostMapping("/{id}/finish")
    public String finish(@PathVariable Long id,
                         @AuthenticationPrincipal UserDetails principal,
                         RedirectAttributes flash) {
        try {
            pollService.finish(id, principal.getUsername());
            flash.addFlashAttribute("message", "Poll closed");
        } catch (ConflictException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/polls/" + id;
    }

    // DELETE
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id,
                         @AuthenticationPrincipal UserDetails principal,
                         RedirectAttributes flash) {
        pollService.delete(id, principal.getUsername());
        flash.addFlashAttribute("message", "Poll deleted");
        return "redirect:/polls";
    }

    /** Render NotFound/Conflict escaping from GET handlers as a friendly HTML page, not JSON. */
    @ExceptionHandler({NotFoundException.class, ConflictException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(RuntimeException ex, Model model) {
        model.addAttribute("message", ex.getMessage());
        return "error/not-found";
    }

    private CreatePollRequest toCreateRequest(PollForm form) {
        CreatePollRequest request = new CreatePollRequest();
        request.setTitle(form.getTitle());
        request.setDescription(form.getDescription());
        request.setDueDate(form.getDueDate());
        request.setPublic(form.isPublicPoll());
        request.setInvitees(form.getInvitees());
        request.setQuestions(form.getQuestions().stream()
                .map(q -> {
                    CreateQuestionRequest cq = new CreateQuestionRequest();
                    cq.setQuestionText(q.getQuestionText());
                    cq.setAnswerType(q.getAnswerType());
                    cq.setOptions(q.optionsAsList());
                    return cq;
                })
                .collect(Collectors.toList()));
        return request;
    }

    private PollForm toForm(PollResponse poll) {
        PollForm form = new PollForm();
        form.setTitle(poll.getTitle());
        form.setDescription(poll.getDescription());
        form.setDueDate(poll.getDueDate());
        form.setPublicPoll(poll.isPublic());
        return form;
    }
}
