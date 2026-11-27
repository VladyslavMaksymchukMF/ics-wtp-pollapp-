package com.example.pollapp.web;

import com.example.pollapp.dto.UserResponse;
import com.example.pollapp.exception.ConflictException;
import com.example.pollapp.exception.NotFoundException;
import com.example.pollapp.service.PollService;
import com.example.pollapp.service.UserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Server-rendered profile page for the current user: read, update (email / optional password)
 * and delete-account. Business logic lives in {@link UserService}.
 */
@Controller
@RequestMapping("/profile")
public class ProfileWebController {

    private final UserService userService;
    private final PollService pollService;

    public ProfileWebController(UserService userService, PollService pollService) {
        this.userService = userService;
        this.pollService = pollService;
    }

    @GetMapping
    public String view(@AuthenticationPrincipal UserDetails principal, Model model) {
        model.addAttribute("user", userService.getByUsername(principal.getUsername()));
        model.addAttribute("stats", pollService.dashboardStats(principal.getUsername()));
        return "profile/view";
    }

    @GetMapping("/edit")
    public String editForm(@AuthenticationPrincipal UserDetails principal, Model model) {
        UserResponse user = userService.getByUsername(principal.getUsername());
        ProfileForm form = new ProfileForm();
        form.setEmail(user.getEmail());
        model.addAttribute("profileForm", form);
        return "profile/form";
    }

    @PostMapping
    public String update(@Valid @ModelAttribute("profileForm") ProfileForm form,
                         BindingResult binding,
                         @AuthenticationPrincipal UserDetails principal,
                         RedirectAttributes flash) {
        if (StringUtils.hasText(form.getNewPassword()) && form.getNewPassword().length() < 8) {
            binding.rejectValue("newPassword", "size", "Password must be at least 8 characters");
        }
        if (binding.hasErrors()) {
            return "profile/form";
        }
        try {
            userService.updateProfile(principal.getUsername(), form.getEmail(), form.getNewPassword());
            flash.addFlashAttribute("message", "Profile updated");
            return "redirect:/profile";
        } catch (ConflictException ex) {
            binding.reject("conflict", ex.getMessage());
            return "profile/form";
        }
    }

    @PostMapping("/delete")
    public String delete(@AuthenticationPrincipal UserDetails principal,
                         HttpServletRequest request,
                         RedirectAttributes flash) throws ServletException {
        try {
            userService.deleteAccount(principal.getUsername());
        } catch (ConflictException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/profile";
        }
        request.logout(); // invalidate the session now that the account is gone
        return "redirect:/login?deleted";
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(NotFoundException ex, Model model) {
        model.addAttribute("message", ex.getMessage());
        return "error/not-found";
    }
}
