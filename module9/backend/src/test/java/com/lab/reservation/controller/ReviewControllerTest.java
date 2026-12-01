package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.ReviewDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.ReviewService;
import com.lab.reservation.vo.ReservationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReviewController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("ReviewController tests")
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ReviewService reviewService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setUsername("admin");
        user.setRole("admin");
        user.setStatus("active");
        LoginUser loginUser = new LoginUser(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    // ---- GET /reviews/pending ----

    @Test
    @DisplayName("GET /reviews/pending - 200 with pagination")
    void getPendingReviews_success() throws Exception {
        ReservationVO vo = new ReservationVO();
        vo.setId(1L);
        vo.setStatus("PENDING");
        vo.setUserName("Zhang San");
        vo.setEquipmentName("Spectrometer");
        PageResult<ReservationVO> pageResult = new PageResult<>(
                Collections.singletonList(vo), 1, 1, 10, 1);

        when(reviewService.getPendingReviews(1, 10)).thenReturn(pageResult);

        mockMvc.perform(get("/reviews/pending")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.records[0].userName").value("Zhang San"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("GET /reviews/pending - custom pagination")
    void getPendingReviews_customPage() throws Exception {
        PageResult<ReservationVO> pageResult = new PageResult<>(
                Collections.emptyList(), 0, 2, 5, 0);

        when(reviewService.getPendingReviews(2, 5)).thenReturn(pageResult);

        mockMvc.perform(get("/reviews/pending")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.size").value(5));
    }

    // ---- GET /reviews/completed ----

    @Test
    @DisplayName("GET /reviews/completed - 200 with pagination")
    void getReviewedList_success() throws Exception {
        ReservationVO vo = new ReservationVO();
        vo.setId(2L);
        vo.setStatus("APPROVED");
        vo.setReviewerName("Admin");
        vo.setReviewComment("Approved");
        PageResult<ReservationVO> pageResult = new PageResult<>(
                Collections.singletonList(vo), 1, 1, 10, 1);

        when(reviewService.getReviewedList(1, 10)).thenReturn(pageResult);

        mockMvc.perform(get("/reviews/completed")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].status").value("APPROVED"))
                .andExpect(jsonPath("$.data.records[0].reviewerName").value("Admin"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    // ---- POST /reviews ----

    @Test
    @DisplayName("POST /reviews - approve reservation")
    void submitReview_approve() throws Exception {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("approve");
        request.setComment("Approved for use");

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));

        verify(reviewService).submitReview(eq(1L), any(ReviewDTO.ReviewRequest.class));
    }

    @Test
    @DisplayName("POST /reviews - reject reservation")
    void submitReview_reject() throws Exception {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(2L);
        request.setAction("reject");
        request.setComment("Equipment under maintenance");

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));

        verify(reviewService).submitReview(eq(1L), any(ReviewDTO.ReviewRequest.class));
    }
}
