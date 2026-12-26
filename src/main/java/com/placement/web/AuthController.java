package com.placement.web;

import com.placement.exception.AppException;
import com.placement.service.AuthService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Handles login and enumeration-safe signup views.
 */
@Controller
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/login")
    public String loginPage(
            @RequestParam(required = false) String error,
            @RequestParam(required = false) String logout,
            @RequestParam(required = false) String signup,
            Model model
    ) {
        if (error != null) {
            model.addAttribute("errorMessage", "Invalid email or password.");
        }
        if (logout != null) {
            model.addAttribute("successMessage", "You have been signed out.");
        }
        if ("submitted".equals(signup)) {
            model.addAttribute(
                    "successMessage",
                    "If the account can be created, you may now sign in with your credentials. "
                            + "If you already have an account, please sign in."
            );
        }
        return "login";
    }

    @GetMapping("/signup")
    public String signupPage() {
        return "signup";
    }

    @PostMapping("/signup")
    public String handleSignup(
            @RequestParam(defaultValue = "") String fullName,
            @RequestParam(defaultValue = "") String email,
            @RequestParam(defaultValue = "") String password,
            Model model
    ) {
        try {
            authService.register(fullName, email, password);
            return "redirect:/login?signup=submitted";
        } catch (AppException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("fullName", fullName.trim());
            model.addAttribute("email", email.trim());
            return "signup";
        }
    }
}
