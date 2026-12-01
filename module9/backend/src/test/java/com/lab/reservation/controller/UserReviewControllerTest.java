package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.UserReviewDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.UserReviewService;
import com.lab.reservation.vo.UserVO;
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

@WebMvcTest(UserReviewController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("UserReviewController tests")
class UserReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserReviewService userReviewService;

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

    @Test
    @DisplayName("GET /user-reviews/pending - returns paginated pending users")
    void getPendingUsers_success() throws Exception {
        UserVO vo = new UserVO();
        vo.setId(2L);
        vo.setUsername("pending_user");
        vo.setStatus("pending");
        PageResult<UserVO> pageResult = new PageResult<>(Collections.singletonList(vo), 1, 1, 10, 1);

        when(userReviewService.getPendingUsers(1, 10, "pending", "student")).thenReturn(pageResult);

        mockMvc.perform(get("/user-reviews/pending")
                        .param("page", "1")
                        .param("size", "10")
                        .param("keyword", "pending")
                        .param("role", "student"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].username").value("pending_user"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("POST /user-reviews - submit review action")
    void submitReview_success() throws Exception {
        UserReviewDTO.ReviewRequest request = new UserReviewDTO.ReviewRequest();
        request.setUserId(2L);
        request.setAction("approve");
        request.setComment("ok");

        mockMvc.perform(post("/user-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(userReviewService).submitReview(eq(1L), any(UserReviewDTO.ReviewRequest.class));
    }
}
