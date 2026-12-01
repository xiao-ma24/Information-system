package com.ustb.research.controller;

import com.ustb.research.state.ResearchStateService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@Profile("standalone")
@RequestMapping("/api/bootstrap")
public class StateController {

    private final ResearchStateService stateService;

    public StateController(ResearchStateService stateService) {
        this.stateService = stateService;
    }

    @GetMapping
    public Map<String, List<Map<String, Object>>> load() {
        return stateService.load();
    }

    @PostMapping
    public Map<String, Object> save(@RequestBody Map<String, List<Map<String, Object>>> state) {
        stateService.save(state);
        return Map.of("ok", true, "saved", true);
    }
}
