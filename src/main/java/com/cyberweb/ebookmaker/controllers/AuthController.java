package com.cyberweb.ebookmaker.controllers;

import com.cyberweb.ebookmaker.models.User;
import com.cyberweb.ebookmaker.repositories.UserRepository;

import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {

    @Autowired
    private UserRepository userRepo;

    // Show signup form
    @GetMapping("/signup")
    public String showSignupForm(Model model) {
        model.addAttribute("user", new User());
        return "signup";
    }

    // Handle signup
    @PostMapping("/signup")
    public String processSignup(@ModelAttribute User user, Model model) {
        if (userRepo.findByEmail(user.getEmail()) != null) {
            model.addAttribute("error", "Email already exists!");
            return "signup";
        }
        userRepo.save(user);
        model.addAttribute("message", "Registration successful. Please login.");
        return "signin";
    }

    // Show signin form
    @GetMapping("/signin")
    public String showSigninForm(Model model) {
        model.addAttribute("user", new User());
        return "signin";
    }

    // Handle login
    @PostMapping("/signin")
    public String processSignin(@ModelAttribute User formUser, Model model, HttpSession session) {
        User user = userRepo.findByEmail(formUser.getEmail());
        if (user == null || !user.getPassword().equals(formUser.getPassword())) {
            model.addAttribute("error", "Invalid email or password.");
            return "signin";
        }
        session.setAttribute("loggedInUser", user);
        return "redirect:/dashboard";
    }

    // Logout
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/signin";
    }
}
