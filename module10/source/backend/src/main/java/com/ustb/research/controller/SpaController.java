package com.ustb.research.controller;

import org.springframework.stereotype.Controller;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {
    private final boolean standalone;

    public SpaController(Environment environment) {
        this.standalone = environment.acceptsProfiles(Profiles.of("standalone"));
    }

    @GetMapping({"/", "/login"})
    public String index() {
        return standalone ? "forward:/standalone.html" : "forward:/index.html";
    }
}
