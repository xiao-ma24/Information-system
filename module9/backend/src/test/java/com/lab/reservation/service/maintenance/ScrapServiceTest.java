package com.lab.reservation.service.maintenance;

import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.dto.maintenance.ScrapDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.EquipmentStateRecord;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.maintenance.EquipmentScrap;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.maintenance.EquipmentScrapMapper;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.EquipmentStateService;
import com.lab.reservation.vo.maintenance.EquipmentScrapVO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ScrapService 报废移交单元测试")
class ScrapServiceTest {

    @Mock private EquipmentScrapMapper scraps;
    @Mock private EquipmentMapper equipmentMapper;
    @Mock private LabMapper labMapper;
    @Mock private UserMapper userMapper;
    @Mock private EquipmentStateService states;

    @InjectMocks private ScrapService service;

    private Equipment equipment;
    private User admin;

    @BeforeAll
    static void initTables() {
        MaintenanceTestTables.init();
    }

    @BeforeEach
    void setUp() {
        equipment = new Equipment();
        equipment.setId(20L);
        equipment.setName("老旧示波器");
        equipment.setLabId(10L);
        equipment.setStatus("available");

        admin = new User();
        admin.setId(1L);
        admin.setRole("admin");
        admin.setRealName("管理员");
        admin.setStatus("active");

        lenient().when(equipmentMapper.selectById(20L)).thenReturn(equipment);
        lenient().when(equipmentMapper.selectBatchIds(anyCollection())).thenReturn(List.of(equipment));
        lenient().when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(admin));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void login(User user) {
        LoginUser principal = new LoginUser(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private ScrapDTO.Create dto(String handoverNo) {
        ScrapDTO.Create dto = new ScrapDTO.Create();
        dto.setHandoverNo(handoverNo);
        dto.setReason("设备老化无法维修");
        return dto;
    }

    private EquipmentStateRecord record() {
        EquipmentStateRecord record = new EquipmentStateRecord();
        record.setId(66L);
        record.setEquipmentId(20L);
        record.setToStatus("scrapped");
        return record;
    }

    @Test
    @DisplayName("报废成功时状态审计与移交记录同时写入")
    void scrapWritesStateAndScrapRecord() {
        login(admin);
        when(scraps.selectOne(any())).thenReturn(null);
        when(states.transition(20L, "scrapped", "设备老化无法维修")).thenReturn(record());
        when(scraps.insert(any())).thenAnswer(invocation -> {
            EquipmentScrap row = invocation.getArgument(0);
            row.setId(300L);
            return 1;
        });

        EquipmentScrapVO result = service.scrap(20L, dto("HY-001"));

        assertEquals(300L, result.getId());
        assertEquals("HY-001", result.getHandoverNo());
        assertEquals(66L, result.getStateRecordId());
        verify(scraps).insert(argThat(row -> "HY-001".equals(row.getHandoverNo())
                && Long.valueOf(66L).equals(row.getStateRecordId())));
    }

    @Test
    @DisplayName("重复报废被拒绝且不再调用状态服务")
    void duplicateScrapRejected() {
        login(admin);
        EquipmentScrap existing = new EquipmentScrap();
        existing.setEquipmentId(20L);
        when(scraps.selectOne(any())).thenReturn(existing);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.scrap(20L, dto("HY-002")));

        assertEquals(MaintenanceErrors.SCRAP_DUPLICATE, error.getCode());
        verify(states, never()).transition(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("设备不存在返回2001")
    void missingEquipmentRejected() {
        login(admin);
        when(equipmentMapper.selectById(99L)).thenReturn(null);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.scrap(99L, dto("HY-003")));

        assertEquals(ErrorCode.EQUIPMENT_NOT_FOUND.getCode(), error.getCode());
    }

    @Test
    @DisplayName("活跃预约拒绝结果原样传递且不写移交记录")
    void activeReservationRejectionPropagates() {
        login(admin);
        when(scraps.selectOne(any())).thenReturn(null);
        when(states.transition(anyLong(), anyString(), anyString()))
                .thenThrow(new BusinessException(ErrorCode.EQUIPMENT_RESERVED));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.scrap(20L, dto("HY-004")));

        assertEquals(ErrorCode.EQUIPMENT_RESERVED.getCode(), error.getCode());
        verify(scraps, never()).insert(any());
    }

    @Test
    @DisplayName("并发重复插入唯一键冲突转换为8005")
    void duplicateKeyMapsTo8005() {
        login(admin);
        when(scraps.selectOne(any())).thenReturn(null);
        when(states.transition(anyLong(), anyString(), anyString())).thenReturn(record());
        when(scraps.insert(any())).thenThrow(new DuplicateKeyException("uk_scrap_equipment"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.scrap(20L, dto("HY-005")));

        assertEquals(MaintenanceErrors.SCRAP_DUPLICATE, error.getCode());
    }

    @Test
    @DisplayName("普通用户报废由负责人权限校验拒绝")
    void ordinaryUserForbiddenByStateService() {
        User student = new User();
        student.setId(3L);
        student.setRole("student");
        student.setStatus("active");
        login(student);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.scrap(20L, dto("HY-006")));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), error.getCode());
        verify(states, never()).transition(anyLong(), anyString(), anyString());
        verify(scraps, never()).insert(any());
    }

    @Test
    @DisplayName("查询移交记录仅限管理范围")
    void detailForbiddenForStudent() {
        User student = new User();
        student.setId(3L);
        student.setRole("student");
        student.setStatus("active");
        login(student);

        BusinessException error = assertThrows(BusinessException.class, () -> service.detail(20L));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), error.getCode());
    }
}
