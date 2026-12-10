package com.dc.dc.common.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    @GetMapping({"/", "/index.html"})
    public String index() {
        return "index";
    }

    @GetMapping({"/signup", "/signup.html"})
    public String signup() {
        return "signup";
    }

    @GetMapping({"/login", "/login.html"})
    public String login() {
        return "login";
    }
}
