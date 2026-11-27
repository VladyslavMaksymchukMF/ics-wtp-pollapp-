package com.example.pollapp.web;

import com.example.pollapp.dto.QuestionResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.model.AnswerType;
import com.example.pollapp.service.PollService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Server-rendered CRUD for a poll's questions. Read is the questions table on the poll detail page;
 * create/update/delete live here. All business rules (creator-only, poll not finished, keep at
 * least one question) are enforced by {@link PollService}.
 */
@Controller
@RequestMapping("/polls/{pollId}/questions")
public class QuestionWebController {

    private final PollService pollService;

    public QuestionWebController(PollService pollService) {
        this.pollService = pollService;
    }

    @ModelAttribute("answerTypes")
    public AnswerType[] answerTypes() {
        return AnswerType.values();
    }

    @GetMapping("/new")
    public String newForm(@PathVariable Long pollId, Model model) {
        model.addAttribute("questionForm", new QuestionForm());
        model.addAttribute("pollId", pollId);
        model.addAttribute("editing", false);
        return "questions/form";
    }

    @PostMapping
    public String create(@PathVariable Long pollId,
                         @Valid @ModelAttribute("questionForm") QuestionForm form,
                         BindingResult binding,
                         @AuthenticationPrincipal UserDetails principal,
                         Model model,
                         RedirectAttributes flash) {
        if (binding.hasErrors()) {
            model.addAttribute("pollId", pollId);
            model.addAttribute("editing", false);
            return "questions/form";
        }
        try {
            pollService.addQuestion(pollId, form.getQuestionText(), form.getAnswerType(),
                    form.optionsAsList(), principal.getUsername());
            flash.addFlashAttribute("message", "Question added");
        } catch (ConflictException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/polls/" + pollId;
    }

    @GetMapping("/{questionId}/edit")
    public String editForm(@PathVariable Long pollId,
                           @PathVariable Long questionId,
                           @AuthenticationPrincipal UserDetails principal,
                           Model model) {
        QuestionResponse q = pollService.getQuestion(pollId, questionId, principal.getUsername());
        QuestionForm form = new QuestionForm();
        form.setQuestionText(q.getQuestionText());
        form.setAnswerType(q.getAnswerType());
        form.setOptionsText(q.getOptions().stream()
                .map(com.example.pollapp.dto.OptionResponse::getText)
                .collect(java.util.stream.Collectors.joining("\n")));
        model.addAttribute("questionForm", form);
        model.addAttribute("pollId", pollId);
        model.addAttribute("questionId", questionId);
        model.addAttribute("editing", true);
        return "questions/form";
    }

    @PostMapping("/{questionId}")
    public String update(@PathVariable Long pollId,
                         @PathVariable Long questionId,
                         @Valid @ModelAttribute("questionForm") QuestionForm form,
                         BindingResult binding,
                         @AuthenticationPrincipal UserDetails principal,
                         Model model,
                         RedirectAttributes flash) {
        if (binding.hasErrors()) {
            model.addAttribute("pollId", pollId);
            model.addAttribute("questionId", questionId);
            model.addAttribute("editing", true);
            return "questions/form";
        }
        try {
            pollService.updateQuestion(pollId, questionId, form.getQuestionText(), form.getAnswerType(),
                    form.optionsAsList(), principal.getUsername());
            flash.addFlashAttribute("message", "Question updated");
        } catch (ConflictException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/polls/" + pollId;
    }

    @PostMapping("/{questionId}/delete")
    public String delete(@PathVariable Long pollId,
                         @PathVariable Long questionId,
                         @AuthenticationPrincipal UserDetails principal,
                         RedirectAttributes flash) {
        try {
            pollService.deleteQuestion(pollId, questionId, principal.getUsername());
            flash.addFlashAttribute("message", "Question deleted");
        } catch (ConflictException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/polls/" + pollId;
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(NotFoundException ex, Model model) {
        model.addAttribute("message", ex.getMessage());
        return "error/not-found";
    }
}
