package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.LabDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.LabService;
import com.lab.reservation.vo.LabVO;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LabController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("LabController integration tests")
class LabControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private LabService labService;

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

    private LabVO createSampleLabVO() {
        LabVO vo = new LabVO();
        vo.setId(1L);
        vo.setName("Physics Lab A");
        vo.setLocation("Science Building 3F 301");
        vo.setBuilding("Science Building");
        vo.setFloor(3);
        vo.setRoomNumber("301");
        vo.setManager("Prof. Li");
        vo.setManagerId(10L);
        vo.setCapacity(30);
        vo.setOpenTime("08:00");
        vo.setCloseTime("22:00");
        vo.setStatus("ACTIVE");
        vo.setEquipmentCount(15);
        return vo;
    }

    private LabDTO.CreateRequest createSampleLabRequest() {
        LabDTO.CreateRequest request = new LabDTO.CreateRequest();
        request.setName("Physics Lab A");
        request.setLocation("Science Building 3F 301");
        request.setBuilding("Science Building");
        request.setFloor(3);
        request.setRoomNumber("301");
        request.setManagerId(10L);
        request.setCapacity(30);
        request.setOpenTime("08:00");
        request.setCloseTime("22:00");
        return request;
    }

    // ---- GET /labs ----

    @Test
    @DisplayName("GET /labs - returns paginated lab list")
    void getLabList_success() throws Exception {
        LabVO labVO = createSampleLabVO();
        PageResult<LabVO> pageResult = new PageResult<>(
                Collections.singletonList(labVO), 1L, 1L, 10L, 1L);

        when(labService.getLabList(1, 10)).thenReturn(pageResult);

        mockMvc.perform(get("/labs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].name").value("Physics Lab A"))
                .andExpect(jsonPath("$.data.records[0].capacity").value(30))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("GET /labs - custom pagination")
    void getLabList_customPage() throws Exception {
        PageResult<LabVO> pageResult = new PageResult<>(
                Collections.emptyList(), 0L, 2L, 5L, 0L);

        when(labService.getLabList(2, 5)).thenReturn(pageResult);

        mockMvc.perform(get("/labs")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.size").value(5));
    }

    // ---- GET /labs/{id} ----

    @Test
    @DisplayName("GET /labs/{id} - returns lab detail")
    void getLabDetail_success() throws Exception {
        LabVO labVO = createSampleLabVO();
        when(labService.getLabDetail(1L)).thenReturn(labVO);

        mockMvc.perform(get("/labs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.name").value("Physics Lab A"))
                .andExpect(jsonPath("$.data.building").value("Science Building"))
                .andExpect(jsonPath("$.data.equipmentCount").value(15));
    }

    // ---- POST /labs ----

    @Test
    @DisplayName("POST /labs - creates new lab")
    void createLab_success() throws Exception {
        LabDTO.CreateRequest request = createSampleLabRequest();
        LabVO labVO = createSampleLabVO();

        when(labService.createLab(any(LabDTO.CreateRequest.class))).thenReturn(labVO);

        mockMvc.perform(post("/labs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("Physics Lab A"))
                .andExpect(jsonPath("$.data.capacity").value(30));
    }

    // ---- PUT /labs/{id} ----

    @Test
    @DisplayName("PUT /labs/{id} - updates existing lab")
    void updateLab_success() throws Exception {
        LabDTO.CreateRequest request = createSampleLabRequest();
        request.setName("Physics Lab B");

        LabVO updatedVO = createSampleLabVO();
        updatedVO.setName("Physics Lab B");

        when(labService.updateLab(eq(1L), any(LabDTO.CreateRequest.class))).thenReturn(updatedVO);

        mockMvc.perform(put("/labs/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("Physics Lab B"));
    }

    // ---- DELETE /labs/{id} ----

    @Test
    @DisplayName("DELETE /labs/{id} - deletes lab")
    void deleteLab_success() throws Exception {
        mockMvc.perform(delete("/labs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));

        verify(labService).deleteLab(1L);
    }
}
