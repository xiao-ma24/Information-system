package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.EquipmentDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.EquipmentService;
import com.lab.reservation.vo.EquipmentVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EquipmentController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("EquipmentController tests")
class EquipmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private EquipmentService equipmentService;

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
    @DisplayName("GET /equipment - 200 with pagination")
    void getEquipmentList_success() throws Exception {
        EquipmentVO vo = new EquipmentVO();
        vo.setId(1L);
        vo.setName("Oscilloscope");
        PageResult<EquipmentVO> pageResult = new PageResult<>(Collections.singletonList(vo), 1, 1, 10, 1);

        when(equipmentService.getEquipmentList(null, null, null, null, 1, 10)).thenReturn(pageResult);

        mockMvc.perform(get("/equipment")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].name").value("Oscilloscope"));
    }

    @Test
    @DisplayName("GET /equipment - with filters")
    void getEquipmentList_withFilters() throws Exception {
        PageResult<EquipmentVO> pageResult = new PageResult<>(Collections.emptyList(), 0, 1, 10, 0);
        when(equipmentService.getEquipmentList("scope", "measurement", 1L, "available", 1, 10))
                .thenReturn(pageResult);

        mockMvc.perform(get("/equipment")
                        .param("keyword", "scope")
                        .param("category", "measurement")
                        .param("labId", "1")
                        .param("status", "available"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("GET /equipment/{id} - 200")
    void getEquipmentDetail_success() throws Exception {
        EquipmentVO vo = new EquipmentVO();
        vo.setId(1L);
        vo.setName("Oscilloscope");
        when(equipmentService.getEquipmentDetail(1L)).thenReturn(vo);

        mockMvc.perform(get("/equipment/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Oscilloscope"));
    }

    @Test
    @DisplayName("POST /equipment - 200")
    void createEquipment_success() throws Exception {
        EquipmentDTO.CreateRequest request = new EquipmentDTO.CreateRequest();
        request.setName("New Device");
        request.setModel("M100");
        request.setSerialNumber("SN001");
        request.setCategory("test");
        request.setLabId(1L);

        EquipmentVO result = new EquipmentVO();
        result.setId(1L);
        result.setName("New Device");
        when(equipmentService.createEquipment(any(EquipmentDTO.CreateRequest.class))).thenReturn(result);

        mockMvc.perform(post("/equipment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("New Device"));
    }

    @Test
    @DisplayName("PUT /equipment/{id} - 200")
    void updateEquipment_success() throws Exception {
        EquipmentDTO.CreateRequest request = new EquipmentDTO.CreateRequest();
        request.setName("Updated Device");
        request.setModel("M200");
        request.setSerialNumber("SN001");
        request.setCategory("test");
        request.setLabId(1L);

        EquipmentVO result = new EquipmentVO();
        result.setId(1L);
        result.setName("Updated Device");
        when(equipmentService.updateEquipment(eq(1L), any(EquipmentDTO.CreateRequest.class))).thenReturn(result);

        mockMvc.perform(put("/equipment/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Updated Device"));
    }

    @Test
    @DisplayName("DELETE /equipment/{id} - 200")
    void deleteEquipment_success() throws Exception {
        mockMvc.perform(delete("/equipment/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(equipmentService).deleteEquipment(1L);
    }

    @Test
    @DisplayName("POST /equipment/{id}/image - 200")
    void uploadImage_success() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "test.png", "image/png", "image content".getBytes());

        when(equipmentService.uploadImage(eq(1L), anyString())).thenReturn("/uploads/test.png");

        mockMvc.perform(multipart("/equipment/1/image")
                        .file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.url").exists());
    }

    @Test
    @DisplayName("POST /equipment/{id}/image - empty file returns 400")
    void uploadImage_emptyFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.png", "image/png", new byte[0]);

        mockMvc.perform(multipart("/equipment/1/image")
                        .file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }
}
