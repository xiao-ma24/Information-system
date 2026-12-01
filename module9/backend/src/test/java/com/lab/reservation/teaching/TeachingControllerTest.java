package com.lab.reservation.teaching;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.controller.teaching.TeachingController;
import com.lab.reservation.dto.teaching.TeachingDTO;
import com.lab.reservation.entity.RescheduleRequest;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.service.teaching.TeachingErrors;
import com.lab.reservation.service.teaching.TeachingService;
import com.lab.reservation.vo.teaching.TeachingCourseVO;
import com.lab.reservation.vo.teaching.TeachingSessionVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeachingController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("TeachingController tests")
class TeachingControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockBean private TeachingService teachingService;
    @MockBean private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    @DisplayName("POST /teaching/courses 创建课程返回 200")
    void createCourseReturnsCreatedCourse() throws Exception {
        TeachingCourseVO vo = new TeachingCourseVO();
        vo.setId(12L);
        vo.setCourseCode("CS301");
        vo.setCourseName("数据库系统实验");
        vo.setStatus("active");
        when(teachingService.createCourse(any())).thenReturn(vo);

        TeachingDTO.CourseCreate req = new TeachingDTO.CourseCreate();
        req.setCourseCode("CS301");
        req.setCourseName("数据库系统实验");
        req.setSemester("2026-2027-1");

        mockMvc.perform(post("/teaching/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(12))
                .andExpect(jsonPath("$.data.courseCode").value("CS301"));
    }

    @Test
    @DisplayName("POST /teaching/courses 缺少必填参数返回 400")
    void createCourseRejectsBlankCode() throws Exception {
        mockMvc.perform(post("/teaching/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseCode\":\" \",\"courseName\":\"数据库\",\"semester\":\"2026-2027-1\"}"))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("POST /teaching/courses/{id}/session-batches 返回排课列表")
    void createBatchReturnsSessionList() throws Exception {
        TeachingSessionVO s1 = new TeachingSessionVO();
        s1.setId(1L);
        s1.setWeekNo(1);
        s1.setReservationId(101L);
        when(teachingService.createSessionBatch(eq(12L), any())).thenReturn(List.of(s1));

        String json = "{\"sessions\":[{\"labId\":1,\"date\":\"2030-03-05\",\"startTime\":\"08:00\",\"endTime\":\"10:00\",\"weekNo\":1}]}";
        mockMvc.perform(post("/teaching/courses/12/session-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].reservationId").value(101));
    }

    @Test
    @DisplayName("POST /teaching/courses/{id}/session-batches 异常透传私有错误码 6003")
    void createBatchPropagates6003() throws Exception {
        when(teachingService.createSessionBatch(eq(12L), any()))
                .thenThrow(TeachingErrors.batchInvalid("批量排课课次数量必须在1到16之间"));

        mockMvc.perform(post("/teaching/courses/12/session-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessions\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(6003));
    }

    @Test
    @DisplayName("GET /teaching/sessions 支持多条件筛选分页")
    void listSessionsPassesQueryFilters() throws Exception {
        when(teachingService.listSessions(any())).thenReturn(new PageResult<>(List.of(), 0, 1, 10, 0));

        mockMvc.perform(get("/teaching/sessions")
                        .param("courseId", "12")
                        .param("semester", "2026-2027-1")
                        .param("weekNo", "2")
                        .param("dateFrom", "2030-03-01")
                        .param("dateTo", "2030-03-31")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(0));

        verify(teachingService).listSessions(any(TeachingDTO.SessionQuery.class));
    }

    @Test
    @DisplayName("POST /teaching/sessions/{id}/reschedules 提交调课改期申请")
    void submitRescheduleReturnsRequest() throws Exception {
        RescheduleRequest rr = new RescheduleRequest();
        rr.setId(77L);
        rr.setReservationId(101L);
        rr.setStatus("pending");
        when(teachingService.submitReschedule(eq(1L), any())).thenReturn(rr);

        String body = "{\"labId\":2,\"date\":\"2030-03-06\",\"startTime\":\"10:00\",\"endTime\":\"12:00\",\"reason\":\"教学冲突调课\"}";
        mockMvc.perform(post("/teaching/sessions/1/reschedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(77))
                .andExpect(jsonPath("$.data.status").value("pending"));
    }
}
