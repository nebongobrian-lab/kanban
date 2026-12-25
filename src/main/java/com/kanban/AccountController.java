package com.kanban;

import java.security.Principal;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Login page, registration and profile. */
@Controller
public class AccountController {
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final Access access;

    public AccountController(JdbcClient db, PasswordEncoder encoder, Access access) {
        this.db = db;
        this.encoder = encoder;
        this.access = access;
    }

    @GetMapping("/login")
    String login() { return "login"; }

    @GetMapping("/register")
    String registerForm() { return "register"; }

    @PostMapping("/register")
    String register(String username, String password, String fullName, String email, RedirectAttributes flash) {
        String name = Errors.required(username, "Username", 50);
        if (!name.matches("[A-Za-z0-9_]{3,50}"))
            throw new Errors.RuleException("Username: 3-50 letters, digits or _.");
        if (password == null || password.length() < 8 || password.length() > 64)
            throw new Errors.RuleException("Password must be 8-64 characters.");
        try {
            // Self-registration always creates a STUDENT. Faculty accounts come from the SQL script.
            db.sql("INSERT INTO users (username, password_hash, full_name, email) VALUES (?, ?, ?, ?)")
              .params(name, encoder.encode(password), Errors.required(fullName, "Full name", 100), blankToNull(email))
              .update();
        } catch (DuplicateKeyException e) {
            throw new Errors.RuleException("That username or email is already registered.");
        }
        flash.addFlashAttribute("message", "Account created. Please log in.");
        return "redirect:/login";
    }

    @GetMapping("/profile")
    String profile(Principal principal, Model model) {
        model.addAttribute("me", access.user(principal));
        return "profile";
    }

    @PostMapping("/profile")
    String update(Principal principal, String fullName, String email, RedirectAttributes flash) {
        try {
            db.sql("UPDATE users SET full_name = ?, email = ? WHERE id = ?")
              .params(Errors.required(fullName, "Full name", 100), blankToNull(email), access.user(principal).id())
              .update();
        } catch (DuplicateKeyException e) {
            throw new Errors.RuleException("That email is already in use.");
        }
        flash.addFlashAttribute("message", "Profile saved.");
        return "redirect:/profile";
    }

    private static String blankToNull(String s) {
        if (s == null || s.isBlank()) return null;
        return Errors.required(s, "Email", 100);
    }
}
