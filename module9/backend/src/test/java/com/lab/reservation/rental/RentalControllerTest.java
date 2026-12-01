package com.lab.reservation.rental;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.controller.rental.RentalController;
import com.lab.reservation.dto.rental.RentalDTO;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.service.rental.RentalService;
import com.lab.reservation.vo.rental.RentalVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RentalController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("RentalController integration tests")
class RentalControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockBean private RentalService rentalService;
    @MockBean private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    @DisplayName("POST /rentals returns created rental")
    void createReturnsRental() throws Exception {
        RentalVO vo = new RentalVO();
        vo.setId(10L);
        vo.setReservationId(55L);
        vo.setStatus("submitted");
        vo.setPaymentStatus("unpaid");
        when(rentalService.create(any())).thenReturn(vo);

        mockMvc.perform(post("/rentals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.status").value("submitted"));
    }

    @Test
    @DisplayName("POST /rentals rejects missing contract with 400")
    void createRejectsInvalidBody() throws Exception {
        String body = "{\"externalOrg\":\"Acme\",\"contactName\":\"张三\",\"contactPhone\":\"13800000000\","
                + "\"labId\":2,\"date\":\"2030-01-01\",\"startTime\":\"09:00\",\"endTime\":\"11:00\","
                + "\"purpose\":\"合作实验\",\"participants\":2,\"amount\":10}";
        mockMvc.perform(post("/rentals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("GET /rentals passes filters and returns page")
    void listPassesFilters() throws Exception {
        when(rentalService.list(any())).thenReturn(new PageResult<>(List.of(), 0, 1, 10, 0));

        mockMvc.perform(get("/rentals")
                        .param("date", "2030-01-01")
                        .param("keyword", "Acme")
                        .param("paymentStatus", "paid")
                        .param("status", "submitted")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        verify(rentalService).list(any(RentalDTO.Query.class));
    }

    @Test
    @DisplayName("PUT /rentals/{id}/payment accepts paid target")
    void paymentAcceptsPaid() throws Exception {
        RentalVO vo = new RentalVO();
        vo.setId(10L);
        vo.setPaymentStatus("paid");
        when(rentalService.updatePayment(any(), any())).thenReturn(vo);

        mockMvc.perform(put("/rentals/10/payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentStatus\":\"paid\",\"remark\":\"已转账\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("paid"));
    }

    @Test
    @DisplayName("PUT /rentals/{id}/payment rejects unsupported target")
    void paymentRejectsUnsupportedTarget() throws Exception {
        mockMvc.perform(put("/rentals/10/payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentStatus\":\"unpaid\"}"))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("POST /rentals/{id}/handover requires handover number")
    void handoverRequiresNumber() throws Exception {
        mockMvc.perform(post("/rentals/10/handover")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"handoverNo\":\" \"}"))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("GET /rentals/{id} returns detail")
    void detailReturnsRental() throws Exception {
        RentalVO vo = new RentalVO();
        vo.setId(10L);
        vo.setContractNo("HT-2030-001");
        when(rentalService.detail(10L)).thenReturn(vo);

        mockMvc.perform(get("/rentals/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contractNo").value("HT-2030-001"));
    }

    @Test
    @DisplayName("POST /rentals/{id}/return requires return number")
    void returnRequiresNumber() throws Exception {
        mockMvc.perform(post("/rentals/10/return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(jsonPath("$.code").value(400));
    }

    private String createJson() {
        RentalDTO.Create dto = new RentalDTO.Create();
        dto.setExternalOrg("Acme Lab");
        dto.setContactName("张三");
        dto.setContactPhone("13800000000");
        dto.setContractNo("HT-2030-001");
        dto.setAmount(new BigDecimal("1200.00"));
        dto.setLabId(2L);
        dto.setDate("2030-01-01");
        dto.setStartTime("09:00");
        dto.setEndTime("11:00");
        dto.setPurpose("校外合作实验");
        dto.setParticipants(2);
        try {
            return objectMapper.writeValueAsString(dto);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
