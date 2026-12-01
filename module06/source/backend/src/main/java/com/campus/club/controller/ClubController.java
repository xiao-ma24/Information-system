package com.campus.club.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campus.club.common.ApiResponse;
import com.campus.club.service.ClubService;

@RestController
@RequestMapping("/api")
public class ClubController {

    private final ClubService clubService;

    public ClubController(ClubService clubService) {
        this.clubService = clubService;
    }

    @GetMapping("/clubs")
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(clubService.list(keyword, category, status));
    }

    @GetMapping("/clubs/{clubId}")
    public ApiResponse<Map<String, Object>> get(@PathVariable long clubId) {
        return ApiResponse.ok(clubService.get(clubId));
    }

    @PostMapping("/clubs/register")
    public ApiResponse<Map<String, Object>> register(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(clubService.register(body));
    }

    @PutMapping("/clubs/{clubId}")
    public ApiResponse<Map<String, Object>> update(
            @PathVariable long clubId,
            @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(clubService.update(clubId, body));
    }

    @PostMapping("/clubs/{clubId}/cancel")
    public ApiResponse<Map<String, Object>> cancel(
            @PathVariable long clubId,
            @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(clubService.cancel(clubId, body == null ? Map.of() : body));
    }

    @GetMapping("/clubs/{clubId}/members")
    public ApiResponse<List<Map<String, Object>>> members(
            @PathVariable long clubId,
            @RequestParam(required = false) Integer join_status) {
        return ApiResponse.ok(clubService.members(clubId, join_status));
    }

    @GetMapping("/clubs/{clubId}/assessments")
    public ApiResponse<List<Map<String, Object>>> assessments(
            @PathVariable long clubId) {
        return ApiResponse.ok(clubService.assessments(clubId));
    }

    @GetMapping("/clubs/{clubId}/completed-activities")
    public ApiResponse<List<Map<String, Object>>> completedActivities(
            @PathVariable long clubId) {
        return ApiResponse.ok(clubService.completedActivities(clubId));
    }

    @PutMapping("/clubs/{clubId}/members/{memberId}")
    public ApiResponse<Map<String, Object>> reviewMember(
            @PathVariable long clubId,
            @PathVariable long memberId,
            @RequestBody Map<String, Object> body) {
        int status = Integer.parseInt(String.valueOf(body.getOrDefault("join_status", 1)));
        String opinion = String.valueOf(body.getOrDefault("review_opinion", ""));
        return ApiResponse.ok(
                clubService.reviewMember(clubId, memberId, status, opinion));
    }

    @PostMapping("/clubs/{clubId}/join")
    public ApiResponse<Map<String, Object>> join(
            @PathVariable long clubId,
            @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(clubService.join(clubId, body == null ? Map.of() : body));
    }

    @PostMapping("/clubs/{clubId}/exit")
    public ApiResponse<Map<String, Object>> exit(@PathVariable long clubId) {
        return ApiResponse.ok(clubService.exit(clubId));
    }

    @GetMapping("/memberships/mine")
    public ApiResponse<List<Map<String, Object>>> myMemberships() {
        return ApiResponse.ok(clubService.myMemberships());
    }

    @GetMapping("/club-applications/mine")
    public ApiResponse<List<Map<String, Object>>> myApplications() {
        return ApiResponse.ok(clubService.myApplications());
    }
}
