package com.ustb.research.controller;

import com.ustb.research.auth.CurrentUserService;
import com.ustb.research.state.PortalResearchService;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.DateTimeException;
import java.util.List;
import java.util.Map;

@RestController
@Profile("!standalone")
@RequestMapping("/api")
public class PortalResearchController {
    private final CurrentUserService users;
    private final PortalResearchService research;

    public PortalResearchController(CurrentUserService users, PortalResearchService research) {
        this.users = users;
        this.research = research;
    }

    @GetMapping("/bootstrap")
    public ResponseEntity<Map<String, List<Map<String, Object>>>> read() {
        var view = research.read(users.current());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).eTag(view.etag()).body(view.state());
    }

    @PostMapping(value = "/bootstrap", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> save(
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String version,
            @RequestBody Map<String, List<Map<String, Object>>> state) {
        try {
            String next = research.save(users.current(), version, state);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).eTag(next)
                    .body(Map.of("ok", true, "saved", true));
        } catch (DuplicateKeyException conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "业务编号已存在，请刷新后重试", conflict);
        } catch (IllegalArgumentException | DateTimeException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "日期、金额或记录格式不正确", invalid);
        }
    }

    @GetMapping("/projects")
    public List<Map<String, Object>> projects(@RequestParam(defaultValue = "100") int limit) {
        return list("projects", limit);
    }

    @GetMapping("/achievements")
    public List<Map<String, Object>> achievements(@RequestParam(defaultValue = "100") int limit) {
        return list("achievements", limit);
    }

    @GetMapping("/funds")
    public List<Map<String, Object>> funds(@RequestParam(defaultValue = "100") int limit) {
        return list("arrivals", limit);
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        var user = users.current();
        var visible = research.read(user).state();
        return Map.of("user", user, "projects", visible.get("projects").size(),
                "achievements", visible.get("achievements").size(),
                "funds", visible.get("arrivals").size(),
                "members", visible.get("projects").stream()
                    .filter(project -> project.get("members") instanceof List<?>)
                    .mapToInt(project -> ((List<?>) project.get("members")).size()).sum());
    }

    private List<Map<String, Object>> list(String key, int limit) {
        return research.read(users.current()).state().get(key).stream()
                .limit(Math.max(1, Math.min(limit, 500))).toList();
    }
}
