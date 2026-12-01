package com.campus.club.controller;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campus.club.common.ApiResponse;
import com.campus.club.service.ActivityDiscussionService;

@RestController
@RequestMapping("/api/activity-plaza")
public class ActivityDiscussionController {

    private final ActivityDiscussionService discussionService;

    public ActivityDiscussionController(ActivityDiscussionService discussionService) {
        this.discussionService = discussionService;
    }

    @GetMapping("/posts")
    public ApiResponse<List<Map<String, Object>>> posts() {
        return ApiResponse.ok(discussionService.listPosts());
    }

    @PostMapping("/posts")
    public ApiResponse<Map<String, Object>> createPost(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(discussionService.createPost(body));
    }

    @PostMapping("/posts/{postId}/likes")
    public ApiResponse<Map<String, Object>> toggleLike(@PathVariable long postId) {
        return ApiResponse.ok(discussionService.toggleLike(postId));
    }

    @PostMapping("/posts/{postId}/replies")
    public ApiResponse<Map<String, Object>> createReply(
            @PathVariable long postId,
            @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(discussionService.createReply(postId, body));
    }

    @DeleteMapping("/posts/{postId}")
    public ApiResponse<Map<String, Object>> deletePost(@PathVariable long postId) {
        return ApiResponse.ok(discussionService.deletePost(postId));
    }

    @DeleteMapping("/posts/{postId}/replies/{replyId}")
    public ApiResponse<Map<String, Object>> deleteReply(
            @PathVariable long postId,
            @PathVariable long replyId) {
        return ApiResponse.ok(discussionService.deleteReply(postId, replyId));
    }

    @GetMapping("/images/{imageId}")
    public ResponseEntity<byte[]> image(@PathVariable long imageId) {
        ActivityDiscussionService.PostImage image = discussionService.image(imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(image.data());
    }
}
