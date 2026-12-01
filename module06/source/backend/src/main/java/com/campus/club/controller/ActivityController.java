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
import com.campus.club.service.ActivityService;

@RestController
@RequestMapping("/api")
public class ActivityController {

    private final ActivityService activityService;

    public ActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping("/activities")
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(name = "activity_type", required = false) String activityType,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false, defaultValue = "0") int mine) {
        return ApiResponse.ok(activityService.list(activityType, status, keyword, mine == 1));
    }

    @PostMapping("/activities")
    public ApiResponse<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(activityService.create(body));
    }

    @PostMapping("/activities/{type}/{activityId}/registrations")
    public ApiResponse<Map<String, Object>> register(
            @PathVariable String type,
            @PathVariable long activityId) {
        return ApiResponse.ok(activityService.register(type, activityId));
    }

    @GetMapping("/activities/{type}/{activityId}/registrations")
    public ApiResponse<List<Map<String, Object>>> registrations(
            @PathVariable String type,
            @PathVariable long activityId) {
        return ApiResponse.ok(activityService.registrations(type, activityId));
    }

    @PostMapping("/registrations/{type}/{activityId}/cancel")
    public ApiResponse<Map<String, Object>> cancelRegistration(
            @PathVariable String type,
            @PathVariable long activityId) {
        return ApiResponse.ok(activityService.cancelRegistration(type, activityId));
    }

    @GetMapping("/registrations/mine")
    public ApiResponse<List<Map<String, Object>>> myRegistrations() {
        return ApiResponse.ok(activityService.myRegistrations());
    }

    @PostMapping("/activities/{type}/{activityId}/signins")
    public ApiResponse<Map<String, Object>> signIn(
            @PathVariable String type,
            @PathVariable long activityId,
            @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(activityService.signIn(type, activityId, body));
    }

    @PutMapping("/activities/{type}/{activityId}/summary")
    public ApiResponse<Map<String, Object>> saveSummary(
            @PathVariable String type,
            @PathVariable long activityId,
            @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(activityService.saveSummary(
                type, activityId, String.valueOf(body.getOrDefault("summary", ""))));
    }

    @PostMapping("/activities/{type}/{activityId}/finish")
    public ApiResponse<Map<String, Object>> finish(
            @PathVariable String type,
            @PathVariable long activityId,
            @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(activityService.finish(
                type, activityId, String.valueOf(body.getOrDefault("summary", ""))));
    }

    @GetMapping("/activities/volunteer/{activityId}/hours")
    public ApiResponse<List<Map<String, Object>>> activityHours(
            @PathVariable long activityId) {
        return ApiResponse.ok(activityService.activityHours(activityId));
    }

    @PutMapping("/activities/volunteer/{activityId}/hours/{hourId}")
    public ApiResponse<Map<String, Object>> reviewHour(
            @PathVariable long activityId,
            @PathVariable long hourId,
            @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(activityService.reviewHour(activityId, hourId, body));
    }

    @GetMapping("/activity-records/mine")
    public ApiResponse<List<Map<String, Object>>> myRecords() {
        return ApiResponse.ok(activityService.myRecords());
    }

    @GetMapping("/activities/sports/{activityId}/rating")
    public ApiResponse<Map<String, Object>> activityRating(
            @PathVariable long activityId) {
        return ApiResponse.ok(activityService.activityRating(activityId));
    }

    @PutMapping("/activities/sports/{activityId}/rating")
    public ApiResponse<Map<String, Object>> rateActivity(
            @PathVariable long activityId,
            @RequestBody Map<String, Object> body) {
        int score = Integer.parseInt(String.valueOf(body.getOrDefault("score", 0)));
        return ApiResponse.ok(activityService.rateActivity(activityId, score));
    }

    @GetMapping("/volunteer-hours/mine")
    public ApiResponse<Map<String, Object>> volunteerHours() {
        return ApiResponse.ok(activityService.volunteerHours());
    }

    @GetMapping("/volunteer-hours/ranking")
    public ApiResponse<List<Map<String, Object>>> volunteerHourRanking() {
        return ApiResponse.ok(activityService.volunteerHourRanking());
    }

    @PostMapping("/volunteer-hours/ranking/{studentId}/like")
    public ApiResponse<Map<String, Object>> toggleVolunteerHourLike(
            @PathVariable String studentId) {
        return ApiResponse.ok(activityService.toggleVolunteerHourLike(studentId));
    }
}
