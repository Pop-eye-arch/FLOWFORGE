package com.flowforge.flowforge;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    // Landing page: both "/" and "/home" show home.html
    @GetMapping({"/", "/home"})
    public String home() {
        return "home";
    }

    // Login page (Log-In.html)
    @GetMapping("/login")
    public String login() {
        return "Log-In";
    }

    // Repo-Dashboard.html
    @GetMapping("/dashboard")
    public String dashboard() {
        return "Repo-Dashboard";
    }

    // Repo-Management.html
    @GetMapping("/repos")
    public String repos() {
        return "Repo-Management";
    }

    // Branch-Management.html
    @GetMapping("/branches")
    public String branches() {
        return "Branch-Management";
    }

    // Pull-RequestAndMergeSupport.html
    @GetMapping("/pulls")
    public String pulls() {
        return "Pull-RequestAndMergeSupport";
    }
}