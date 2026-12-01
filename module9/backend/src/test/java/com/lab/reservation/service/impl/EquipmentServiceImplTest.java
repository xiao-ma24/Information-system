package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.EquipmentDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.vo.EquipmentVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("EquipmentServiceImpl unit tests")
class EquipmentServiceImplTest {

    private static final String OPTICAL_LABEL_CN = "\u5149\u5B66\u4EEA\u5668";

    @Mock
    private EquipmentMapper equipmentMapper;

    @Mock
    private LabMapper labMapper;

    @Mock private com.lab.reservation.mapper.ReservationMapper reservationMapper;
    @Mock private com.lab.reservation.service.VenueService venues;

    @Mock private com.lab.reservation.mapper.EquipmentConfigMapper configs;
    @Mock private com.lab.reservation.mapper.EquipmentStateRecordMapper stateRecords;
    @Mock private com.lab.reservation.mapper.RescheduleRequestMapper reschedules;

    @InjectMocks
    private EquipmentServiceImpl equipmentService;

    private Equipment testEquipment;
    private Lab testLab;

    @BeforeEach
    void setUp() {
        testEquipment = new Equipment();
        testEquipment.setId(1L);
        testEquipment.setName("Oscilloscope");
        testEquipment.setModel("DSO-X2024A");
        testEquipment.setSerialNumber("SN001");
        testEquipment.setCategory("measurement");
        testEquipment.setLabId(1L);
        testEquipment.setStatus("available");
        testEquipment.setDescription("Digital oscilloscope");
        testEquipment.setManufacturer("Keysight");
        testEquipment.setPurchaseDate(LocalDate.of(2024, 1, 15));
        testEquipment.setValue(new BigDecimal("50000"));

        testLab = new Lab();
        testLab.setId(1L);
        testLab.setName("Electronics Lab");
    }

    // ---- getEquipmentList ----

    @Test
    @DisplayName("getEquipmentList - returns paginated results")
    void getEquipmentList_success() {
        Page<Equipment> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(testEquipment));
        page.setTotal(1);
        page.setPages(1);

        when(equipmentMapper.selectPage(any(Page.class), any())).thenReturn(page);
        when(labMapper.selectById(1L)).thenReturn(testLab);

        PageResult<EquipmentVO> result = equipmentService.getEquipmentList(null, null, null, null, 1, 10);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        assertEquals("Oscilloscope", result.getRecords().get(0).getName());
        assertEquals("Electronics Lab", result.getRecords().get(0).getLabName());
    }

    @Test
    @DisplayName("getEquipmentList - with all filters")
    void getEquipmentList_withFilters() {
        Page<Equipment> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(testEquipment));
        page.setTotal(1);
        page.setPages(1);

        when(equipmentMapper.selectPage(any(Page.class), any())).thenReturn(page);
        when(labMapper.selectById(1L)).thenReturn(testLab);

        PageResult<EquipmentVO> result = equipmentService.getEquipmentList(
                "Oscillo", "measurement", 1L, "available", 1, 10);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
    }

    @Test
    @DisplayName("resolveCategoryAliases - category code includes Chinese alias")
    void resolveCategoryAliases_categoryCodeIncludesChineseAlias() {
        assertEquals(
                java.util.Set.of("optical", OPTICAL_LABEL_CN),
                java.util.Set.copyOf(equipmentService.resolveCategoryAliases("optical"))
        );
    }

    @Test
    @DisplayName("resolveCategoryAliases - Chinese category includes code alias")
    void resolveCategoryAliases_chineseCategoryIncludesCodeAlias() {
        assertEquals(
                java.util.Set.of(OPTICAL_LABEL_CN, "optical"),
                java.util.Set.copyOf(equipmentService.resolveCategoryAliases(OPTICAL_LABEL_CN))
        );
    }

    // ---- getEquipmentDetail ----

    @Test
    @DisplayName("getEquipmentDetail - success")
    void getEquipmentDetail_success() {
        when(equipmentMapper.selectById(1L)).thenReturn(testEquipment);
        when(labMapper.selectById(1L)).thenReturn(testLab);

        EquipmentVO result = equipmentService.getEquipmentDetail(1L);

        assertNotNull(result);
        assertEquals("Oscilloscope", result.getName());
        assertEquals("Electronics Lab", result.getLabName());
    }

    @Test
    @DisplayName("getEquipmentDetail - not found throws EQUIPMENT_NOT_FOUND")
    void getEquipmentDetail_notFound() {
        when(equipmentMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> equipmentService.getEquipmentDetail(999L));
        assertEquals(ErrorCode.EQUIPMENT_NOT_FOUND.getCode(), ex.getCode());
    }

    // ---- createEquipment ----

    @Test
    @DisplayName("createEquipment - success")
    void createEquipment_success() {
        EquipmentDTO.CreateRequest request = new EquipmentDTO.CreateRequest();
        request.setName("New Device");
        request.setModel("M100");
        request.setSerialNumber("SN002");
        request.setCategory("test");
        request.setLabId(1L);
        request.setDescription("Test device");
        request.setManufacturer("Vendor A");
        request.setPurchaseDate("2025-06-01");
        request.setValue(new BigDecimal("10000"));

        when(equipmentMapper.insert(any(Equipment.class))).thenReturn(1);
        when(labMapper.selectById(1L)).thenReturn(testLab);

        EquipmentVO result = equipmentService.createEquipment(request);

        assertNotNull(result);
        assertEquals("New Device", result.getName());
        verify(equipmentMapper).insert(argThat(eq -> "available".equals(eq.getStatus())));
    }

    @Test
    @DisplayName("createEquipment - null purchase date is handled")
    void createEquipment_nullPurchaseDate() {
        EquipmentDTO.CreateRequest request = new EquipmentDTO.CreateRequest();
        request.setName("No Date Device");
        request.setModel("M200");
        request.setSerialNumber("SN003");
        request.setCategory("test");
        request.setLabId(1L);
        request.setPurchaseDate(null);

        when(equipmentMapper.insert(any(Equipment.class))).thenReturn(1);
        when(labMapper.selectById(1L)).thenReturn(testLab);

        EquipmentVO result = equipmentService.createEquipment(request);

        assertNotNull(result);
        assertNull(result.getPurchaseDate());
    }

    // ---- updateEquipment ----

    @Test
    @DisplayName("updateEquipment - success")
    void updateEquipment_success() {
        EquipmentDTO.CreateRequest request = new EquipmentDTO.CreateRequest();
        request.setName("Updated Device");
        request.setModel("M100-v2");
        request.setSerialNumber("SN001");
        request.setCategory("measurement");
        request.setLabId(1L);
        request.setPurchaseDate("2025-01-01");
        request.setValue(new BigDecimal("60000"));

        when(equipmentMapper.selectById(1L)).thenReturn(testEquipment);
        when(equipmentMapper.update(isNull(), any())).thenReturn(1);
        when(labMapper.selectById(1L)).thenReturn(testLab);

        EquipmentVO result = equipmentService.updateEquipment(1L, request);

        assertNotNull(result);
        assertEquals("Updated Device", result.getName());
        verify(equipmentMapper).update(isNull(),argThat(w -> {
            String sql=((com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Equipment>)w).getSqlSet();
            return sql.contains("name")&&!sql.contains("status");
        }));
    }

    @Test
    @DisplayName("updateEquipment - not found throws EQUIPMENT_NOT_FOUND")
    void updateEquipment_notFound() {
        when(equipmentMapper.selectById(999L)).thenReturn(null);

        EquipmentDTO.CreateRequest request = new EquipmentDTO.CreateRequest();
        request.setName("X");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> equipmentService.updateEquipment(999L, request));
        assertEquals(ErrorCode.EQUIPMENT_NOT_FOUND.getCode(), ex.getCode());
    }

    // ---- deleteEquipment ----

    @Test
    @DisplayName("deleteEquipment - success")
    void deleteEquipment_success() {
        when(equipmentMapper.selectById(1L)).thenReturn(testEquipment);
        when(equipmentMapper.deleteById(1L)).thenReturn(1);

        assertDoesNotThrow(() -> equipmentService.deleteEquipment(1L));
        verify(equipmentMapper).deleteById(1L);
    }

    // ---- uploadImage ----

    @Test
    @DisplayName("uploadImage - success")
    void uploadImage_success() {
        when(equipmentMapper.selectById(1L)).thenReturn(testEquipment);
        when(equipmentMapper.update(isNull(), any())).thenReturn(1);

        String result = equipmentService.uploadImage(1L, "/uploads/img.png");

        assertEquals("/uploads/img.png", result);
        verify(equipmentMapper).update(isNull(),argThat(w -> {
            String sql=((com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Equipment>)w).getSqlSet();
            return sql.contains("image")&&!sql.contains("status");
        }));
    }

    @Test
    @DisplayName("uploadImage - equipment not found throws EQUIPMENT_NOT_FOUND")
    void uploadImage_notFound() {
        when(equipmentMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> equipmentService.uploadImage(999L, "/uploads/img.png"));
        assertEquals(ErrorCode.EQUIPMENT_NOT_FOUND.getCode(), ex.getCode());
    }
}
