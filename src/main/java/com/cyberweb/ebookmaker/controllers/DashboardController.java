package com.cyberweb.ebookmaker.controllers;

import com.cyberweb.ebookmaker.models.Ebook;
import com.cyberweb.ebookmaker.models.User;
import com.cyberweb.ebookmaker.repositories.EbookRepository;

import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
public class DashboardController {

    @Autowired
    private EbookRepository ebookRepo;

    @GetMapping("/dashboard")
    public String showDashboard(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/signin";

        List<Ebook> ebooks = ebookRepo.findByUser(user);
        model.addAttribute("ebooks", ebooks);
        model.addAttribute("user", user);
        return "dashboard";
    }
}
