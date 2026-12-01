package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.LabDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.vo.LabVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("LabServiceImpl unit tests")
class LabServiceImplTest {

    @Mock
    private LabMapper labMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private EquipmentMapper equipmentMapper;

    @Mock private com.lab.reservation.mapper.ReservationMapper reservations;
    @Mock private com.lab.reservation.mapper.LabClosureMapper closures;
    @Mock private com.lab.reservation.mapper.RescheduleRequestMapper reschedules;
    @Mock private com.lab.reservation.service.VenueService venues;

    @InjectMocks
    private LabServiceImpl labService;

    private Lab testLab;
    private User manager;

    @BeforeEach
    void setUp() {
        com.lab.reservation.TestTables.init();
        testLab = new Lab();
        testLab.setId(1L);
        testLab.setName("Physics Lab");
        testLab.setLocation("Building A");
        testLab.setBuilding("A");
        testLab.setFloor(3);
        testLab.setRoomNumber("301");
        testLab.setManagerId(10L);
        testLab.setCapacity(30);
        testLab.setOpenTime("08:00");
        testLab.setCloseTime("22:00");
        testLab.setDescription("Physics laboratory");
        testLab.setStatus("open");

        manager = new User();
        manager.setId(10L);
        manager.setRealName("Manager Zhang");
    }

    // ---- getLabList ----

    @Test
    @DisplayName("getLabList - returns paginated results with enriched data")
    void getLabList_success() {
        Page<Lab> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(testLab));
        page.setTotal(1);
        page.setPages(1);

        when(labMapper.selectPage(any(Page.class), any())).thenReturn(page);
        when(userMapper.selectById(10L)).thenReturn(manager);
        when(equipmentMapper.selectCount(any())).thenReturn(5L);

        PageResult<LabVO> result = labService.getLabList(1, 10);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        LabVO vo = result.getRecords().get(0);
        assertEquals("Physics Lab", vo.getName());
        assertEquals("Manager Zhang", vo.getManager());
        assertEquals(5, vo.getEquipmentCount());
    }

    // ---- getLabDetail ----

    @Test
    @DisplayName("getLabDetail - success")
    void getLabDetail_success() {
        when(labMapper.selectById(1L)).thenReturn(testLab);
        when(userMapper.selectById(10L)).thenReturn(manager);
        when(equipmentMapper.selectCount(any())).thenReturn(3L);

        LabVO result = labService.getLabDetail(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("Physics Lab", result.getName());
        assertEquals("Manager Zhang", result.getManager());
        assertEquals(3, result.getEquipmentCount());
    }

    @Test
    @DisplayName("getLabDetail - not found throws LAB_NOT_FOUND")
    void getLabDetail_notFound() {
        when(labMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> labService.getLabDetail(999L));
        assertEquals(ErrorCode.LAB_NOT_FOUND.getCode(), ex.getCode());
    }

    // ---- createLab ----

    @Test
    @DisplayName("createLab - success")
    void createLab_success() {
        LabDTO.CreateRequest request = new LabDTO.CreateRequest();
        request.setName("New Lab");
        request.setLocation("Building B");
        request.setBuilding("B");
        request.setFloor(2);
        request.setRoomNumber("201");
        request.setManagerId(10L);
        request.setCapacity(20);
        request.setOpenTime("09:00");
        request.setCloseTime("21:00");
        request.setDescription("New lab desc");

        when(labMapper.insert(any(Lab.class))).thenReturn(1);
        when(userMapper.selectById(10L)).thenReturn(manager);
        when(equipmentMapper.selectCount(any())).thenReturn(0L);

        LabVO result = labService.createLab(request);

        assertNotNull(result);
        assertEquals("New Lab", result.getName());
        assertEquals("open", result.getStatus());
        verify(labMapper).insert(argThat(lab -> "open".equals(lab.getStatus())));
    }

    // ---- updateLab ----

    @Test
    @DisplayName("updateLab - success")
    void updateLab_success() {
        LabDTO.CreateRequest request = new LabDTO.CreateRequest();
        request.setName("Updated Lab");
        request.setLocation("Building C");
        request.setBuilding("C");
        request.setFloor(1);
        request.setRoomNumber("101");
        request.setManagerId(10L);
        request.setCapacity(50);
        request.setOpenTime("07:00");
        request.setCloseTime("23:00");
        request.setDescription("Updated description");

        when(labMapper.selectById(1L)).thenReturn(testLab);
        when(labMapper.updateById(any(Lab.class))).thenReturn(1);
        when(userMapper.selectById(10L)).thenReturn(manager);
        when(equipmentMapper.selectCount(any())).thenReturn(0L);

        LabVO result = labService.updateLab(1L, request);

        assertNotNull(result);
        assertEquals("Updated Lab", result.getName());
        assertEquals(50, result.getCapacity());
        verify(labMapper).updateById(any(Lab.class));
    }

    @Test
    @DisplayName("updateLab - not found throws LAB_NOT_FOUND")
    void updateLab_notFound() {
        when(labMapper.selectById(999L)).thenReturn(null);

        LabDTO.CreateRequest request = new LabDTO.CreateRequest();
        request.setName("X");

        BusinessException ex = assertThrows(BusinessException.class, () -> labService.updateLab(999L, request));
        assertEquals(ErrorCode.LAB_NOT_FOUND.getCode(), ex.getCode());
    }

    // ---- deleteLab ----

    @Test
    @DisplayName("deleteLab - success")
    void deleteLab_success() {
        when(labMapper.deleteById(1L)).thenReturn(1);

        assertDoesNotThrow(() -> labService.deleteLab(1L));
        verify(labMapper).deleteById(1L);
    }
}
