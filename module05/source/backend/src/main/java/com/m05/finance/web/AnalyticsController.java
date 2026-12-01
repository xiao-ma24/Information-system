package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.service.AnalyticsService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AuthSupport auth;
    private final AnalyticsService analytics;

    public AnalyticsController(AuthSupport auth, AnalyticsService analytics) {
        this.auth = auth;
        this.analytics = analytics;
    }

    @GetMapping("/budget")
    public Map<String, Object> budget(@RequestParam(required = false) Integer year) {
        auth.requireAny("ledger.read", "review.finance");
        return analytics.budget(year == null ? 0 : year);
    }
}
