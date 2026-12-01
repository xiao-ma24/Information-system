package com.ustb.exchange.config;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Return the role assigned for this module without changing the central account. */
@RestController
public class ModuleIdentityController {
    @GetMapping("/api/v1/me")
    public Map<String, String> me(HttpServletRequest request) {
        JsonNode identity = (JsonNode) request.getAttribute("campus.identity");
        return Map.of(
                "user_id", identity.path("user_id").asText(),
                "name", identity.path("name").asText(),
                "role", identity.path("role").asText(),
                "business_id", identity.path("business_id").asText());
    }
}
