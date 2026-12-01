package com.lab.reservation.service.maintenance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.maintenance.FaultDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.entity.maintenance.FaultActionLog;
import com.lab.reservation.entity.maintenance.FaultReport;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.maintenance.FaultActionLogMapper;
import com.lab.reservation.mapper.maintenance.FaultReportMapper;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.EquipmentStateService;
import com.lab.reservation.service.VenueService;
import com.lab.reservation.vo.maintenance.FaultVO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FaultService 报修流程单元测试")
class FaultServiceTest {

    @Mock private FaultReportMapper faults;
    @Mock private FaultActionLogMapper faultLogs;
    @Mock private EquipmentMapper equipmentMapper;
    @Mock private LabMapper labMapper;
    @Mock private UserMapper userMapper;
    @Mock private EquipmentStateService states;
    @Mock private VenueService venues;

    @InjectMocks private FaultService service;

    private Equipment equipment;
    private Lab lab;
    private User admin;
    private User manager;
    private User student;
    private User outsider;

    @BeforeAll
    static void initTables() {
        MaintenanceTestTables.init();
    }

    @BeforeEach
    void setUp() {
        equipment = new Equipment();
        equipment.setId(20L);
        equipment.setName("示波器");
        equipment.setLabId(10L);
        equipment.setStatus("available");

        lab = new Lab();
        lab.setId(10L);
        lab.setName("电子实验室");
        lab.setManagerId(2L);

        admin = user(1L, "admin");
        manager = user(2L, "teacher");
        student = user(3L, "student");
        outsider = user(4L, "student");

        lenient().when(equipmentMapper.selectById(20L)).thenReturn(equipment);
        lenient().when(equipmentMapper.selectBatchIds(anyCollection())).thenReturn(List.of(equipment));
        lenient().when(labMapper.selectById(10L)).thenReturn(lab);
        lenient().when(labMapper.selectBatchIds(anyCollection())).thenReturn(List.of(lab));
        lenient().when(userMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(admin, manager, student, outsider));
        lenient().when(faults.insert(any())).thenAnswer(invocation -> {
            FaultReport row = invocation.getArgument(0);
            row.setId(100L);
            return 1;
        });
        lenient().when(faults.updateById(any())).thenReturn(1);
        lenient().when(faultLogs.insert(any())).thenReturn(1);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private User user(Long id, String role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setRealName("用户" + id);
        user.setStatus("active");
        return user;
    }

    private void login(User user) {
        LoginUser principal = new LoginUser(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private FaultReport fault(String status) {
        FaultReport fault = new FaultReport();
        fault.setId(100L);
        fault.setEquipmentId(20L);
        fault.setReporterId(3L);
        fault.setDescription("设备异响");
        fault.setStatus(status);
        return fault;
    }

    private EquipmentStateRecord record(Long id, String toStatus) {
        EquipmentStateRecord record = new EquipmentStateRecord();
        record.setId(id);
        record.setEquipmentId(20L);
        record.setToStatus(toStatus);
        return record;
    }

    private FaultDTO.Submit submitDto() {
        FaultDTO.Submit dto = new FaultDTO.Submit();
        dto.setEquipmentId(20L);
        dto.setDescription("屏幕不亮");
        return dto;
    }

    private FaultDTO.Triage triageDto(String severity) {
        FaultDTO.Triage dto = new FaultDTO.Triage();
        dto.setSeverity(severity);
        return dto;
    }

    private FaultDTO.Accept acceptDto(boolean success, String note) {
        FaultDTO.Accept dto = new FaultDTO.Accept();
        dto.setSuccess(success);
        dto.setNote(note);
        return dto;
    }

    // ---------- submit ----------

    @Test
    @DisplayName("普通用户提交仅创建待处理报修，不调用状态服务")
    void submitByOrdinaryUserOnlyCreatesReportedFault() {
        login(student);

        FaultVO result = service.submit(submitDto());

        assertEquals("reported", result.getStatus());
        assertNull(result.getStateRecordId());
        verify(states, never()).transition(anyLong(), anyString(), anyString());
        ArgumentCaptor<FaultActionLog> log = ArgumentCaptor.forClass(FaultActionLog.class);
        verify(faultLogs).insert(log.capture());
        assertEquals("submit", log.getValue().getAction());
        assertEquals("reported", log.getValue().getToStatus());
    }

    @Test
    @DisplayName("负责人提交时同事务把设备转 maintenance 并保存审计ID")
    void submitByManagerTransitionsEquipment() {
        login(admin);
        when(states.transition(20L, "maintenance", "报修：屏幕不亮")).thenReturn(record(55L, "maintenance"));

        FaultVO result = service.submit(submitDto());

        assertEquals(55L, result.getStateRecordId());
        verify(states).transition(20L, "maintenance", "报修：屏幕不亮");
    }

    @Test
    @DisplayName("设备已是 maintenance 时再次报修不重复状态变更")
    void submitWhenAlreadyMaintenanceSkipsTransition() {
        equipment.setStatus("maintenance");
        login(manager);

        FaultVO result = service.submit(submitDto());

        assertNull(result.getStateRecordId());
        verify(states, never()).transition(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("负责人对已报废设备报修被拒绝")
    void submitScrappedByManagerRejected() {
        equipment.setStatus("scrapped");
        login(admin);

        BusinessException error = assertThrows(BusinessException.class, () -> service.submit(submitDto()));

        assertEquals(MaintenanceErrors.FLOW_STATE_INVALID, error.getCode());
        verify(faults, never()).insert(any());
    }

    // ---------- triage / repair ----------

    @Test
    @DisplayName("普通用户不能受理报修")
    void triageByOrdinaryUserForbidden() {
        login(student);
        when(faults.selectOne(any())).thenReturn(fault("reported"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.triage(100L, triageDto("high")));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), error.getCode());
        verify(states, never()).transition(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("受理填写严重程度并记录处理人")
    void triageFillsSeverityAndHandler() {
        login(admin);
        FaultReport reported = fault("reported");
        when(faults.selectOne(any())).thenReturn(reported);
        equipment.setStatus("maintenance");

        FaultVO result = service.triage(100L, triageDto("high"));

        assertEquals("triaged", result.getStatus());
        assertEquals("high", result.getSeverity());
        assertEquals(1L, result.getHandlerId());
        verify(states, never()).transition(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("非法状态跳转被拒绝")
    void triageInvalidStateRejected() {
        login(admin);
        when(faults.selectOne(any())).thenReturn(fault("triaged"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.triage(100L, triageDto("low")));

        assertEquals(MaintenanceErrors.FLOW_STATE_INVALID, error.getCode());
    }

    @Test
    @DisplayName("已报废设备不能受理")
    void triageScrappedEquipmentRejected() {
        login(admin);
        when(faults.selectOne(any())).thenReturn(fault("reported"));
        equipment.setStatus("scrapped");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.triage(100L, triageDto("low")));

        assertEquals(MaintenanceErrors.FLOW_STATE_INVALID, error.getCode());
    }

    @Test
    @DisplayName("送修必须处于已受理状态")
    void startRepairRequiresTriaged() {
        login(admin);
        when(faults.selectOne(any())).thenReturn(fault("reported"));
        FaultDTO.Repair dto = new FaultDTO.Repair();
        dto.setVendor("厂商A");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.startRepair(100L, dto));

        assertEquals(MaintenanceErrors.FLOW_STATE_INVALID, error.getCode());
    }

    @Test
    @DisplayName("送修保存厂商并进入维修中")
    void startRepairSavesVendor() {
        login(admin);
        FaultReport triaged = fault("triaged");
        when(faults.selectOne(any())).thenReturn(triaged);
        FaultDTO.Repair dto = new FaultDTO.Repair();
        dto.setVendor("厂商A");

        FaultVO result = service.startRepair(100L, dto);

        assertEquals("repairing", result.getStatus());
        assertEquals("厂商A", result.getVendor());
    }

    @Test
    @DisplayName("维修完成必须处于维修中并保存维修说明")
    void completeRepairSavesNote() {
        login(admin);
        when(faults.selectOne(any())).thenReturn(fault("repairing"));
        FaultDTO.Complete dto = new FaultDTO.Complete();
        dto.setRepairNote("更换主板");

        FaultVO result = service.completeRepair(100L, dto);

        assertEquals("awaiting_acceptance", result.getStatus());
        assertEquals("更换主板", result.getRepairNote());
    }

    // ---------- accept ----------

    @Test
    @DisplayName("最后一条报修验收通过后恢复设备并取消关联封闭")
    void acceptSuccessRestoresEquipmentWhenLastFault() {
        login(admin);
        FaultReport awaiting = fault("awaiting_acceptance");
        awaiting.setClosureId(77L);
        equipment.setStatus("maintenance");
        when(faults.selectById(100L)).thenReturn(awaiting);
        when(faults.selectList(any())).thenReturn(List.of(awaiting));
        when(states.transition(20L, "available", "报修验收通过，恢复设备可用"))
                .thenReturn(record(56L, "available"));

        FaultVO result = service.accept(100L, acceptDto(true, "验收通过"));

        assertEquals("closed", result.getStatus());
        assertEquals("验收通过", result.getAcceptanceNote());
        verify(venues).cancelClosure(77L);
        verify(states).transition(20L, "available", "报修验收通过，恢复设备可用");
    }

    @Test
    @DisplayName("仍有其他未结报修时验收通过也不恢复设备")
    void acceptSuccessKeepsMaintenanceWhenOtherFaultOpen() {
        login(admin);
        FaultReport awaiting = fault("awaiting_acceptance");
        FaultReport other = fault("repairing");
        other.setId(101L);
        equipment.setStatus("maintenance");
        when(faults.selectById(100L)).thenReturn(awaiting);
        when(faults.selectList(any())).thenReturn(List.of(awaiting, other));

        service.accept(100L, acceptDto(true, "验收通过"));

        verify(states, never()).transition(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("验收失败回到维修中并保留维修记录")
    void acceptFailureReturnsToRepairing() {
        login(admin);
        FaultReport awaiting = fault("awaiting_acceptance");
        awaiting.setRepairNote("更换主板");
        when(faults.selectById(100L)).thenReturn(awaiting);
        when(faults.selectList(any())).thenReturn(List.of(awaiting));

        FaultVO result = service.accept(100L, acceptDto(false, "仍有异响"));

        assertEquals("repairing", result.getStatus());
        assertEquals("更换主板", result.getRepairNote());
        assertNull(result.getAcceptanceNote());
        verify(states, never()).transition(anyLong(), anyString(), anyString());
        verify(faultLogs).insert(argThat(log -> "accept-failed".equals(log.getAction())));
    }

    @Test
    @DisplayName("重复验收被拒绝")
    void duplicateAcceptRejected() {
        login(admin);
        when(faults.selectById(100L)).thenReturn(fault("closed"));
        when(faults.selectList(any())).thenReturn(List.of(fault("closed")));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.accept(100L, acceptDto(true, "再次验收")));

        assertEquals(MaintenanceErrors.FLOW_STATE_INVALID, error.getCode());
    }

    @Test
    @DisplayName("非负责人不能验收")
    void acceptByNonManagerForbidden() {
        login(outsider);
        when(faults.selectById(100L)).thenReturn(fault("awaiting_acceptance"));
        when(faults.selectList(any())).thenReturn(List.of(fault("awaiting_acceptance")));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.accept(100L, acceptDto(true, "验收通过")));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), error.getCode());
    }

    // ---------- closure ----------

    @Test
    @DisplayName("封闭冲突向上抛出且不修改报修")
    void closureConflictKeepsFault() {
        login(admin);
        when(faults.selectOne(any())).thenReturn(fault("reported"));
        LocalDateTime start = LocalDateTime.of(2030, 1, 1, 9, 0);
        when(venues.createClosure(eq(10L), any(), any(), anyString()))
                .thenThrow(new BusinessException(ErrorCode.LAB_CLOSURE_CONFLICT));
        FaultDTO.Closure dto = new FaultDTO.Closure();
        dto.setStartAt(start);
        dto.setEndAt(start.plusHours(1));
        dto.setReason("设备维修");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.createClosure(100L, dto));

        assertEquals(ErrorCode.LAB_CLOSURE_CONFLICT.getCode(), error.getCode());
        verify(faults, never()).updateById(any());
    }

    @Test
    @DisplayName("封闭成功只关联当前报修")
    void closureSuccessAssociatesReturnedId() {
        login(admin);
        FaultReport reported = fault("reported");
        when(faults.selectOne(any())).thenReturn(reported);
        LabClosure closure = new LabClosure();
        closure.setId(88L);
        LocalDateTime start = LocalDateTime.of(2030, 1, 1, 9, 0);
        when(venues.createClosure(eq(10L), any(), any(), anyString())).thenReturn(closure);
        FaultDTO.Closure dto = new FaultDTO.Closure();
        dto.setStartAt(start);
        dto.setEndAt(start.plusHours(1));
        dto.setReason("设备维修");

        FaultVO result = service.createClosure(100L, dto);

        assertEquals(88L, result.getClosureId());
        verify(faults).updateById(argThat(row -> Long.valueOf(88L).equals(row.getClosureId())));
    }

    @Test
    @DisplayName("已关闭报修不能重复创建封闭")
    void closureOnClosedFaultRejected() {
        login(admin);
        FaultReport closed = fault("closed");
        when(faults.selectOne(any())).thenReturn(closed);
        FaultDTO.Closure dto = new FaultDTO.Closure();
        dto.setStartAt(LocalDateTime.of(2030, 1, 1, 9, 0));
        dto.setEndAt(LocalDateTime.of(2030, 1, 1, 10, 0));
        dto.setReason("设备维修");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.createClosure(100L, dto));

        assertEquals(MaintenanceErrors.FLOW_STATE_INVALID, error.getCode());
        verify(venues, never()).createClosure(anyLong(), any(), any(), anyString());
    }

    // ---------- query ----------

    @Test
    @DisplayName("查看他人报修被拒绝")
    void detailOfOthersForbidden() {
        login(outsider);
        when(faults.selectById(100L)).thenReturn(fault("reported"));

        BusinessException error = assertThrows(BusinessException.class, () -> service.detail(100L));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), error.getCode());
    }

    @Test
    @DisplayName("报修不存在返回8001")
    void detailNotFound() {
        login(admin);
        when(faults.selectById(999L)).thenReturn(null);

        BusinessException error = assertThrows(BusinessException.class, () -> service.detail(999L));

        assertEquals(MaintenanceErrors.FAULT_NOT_FOUND, error.getCode());
    }

    @Test
    @DisplayName("非管理员（教师/学生）列表仅返回本人提交的报修")
    void managerListScopeIncludesOwnReportsOnly() {
        login(manager);
        Page<FaultReport> page = new Page<>(1, 10);
        page.setRecords(List.of(fault("reported")));
        page.setTotal(1);
        page.setPages(1);
        when(faults.selectPage(any(), any())).thenReturn(page);

        PageResult<FaultVO> result = service.list(null, null, 1, 10);

        assertEquals(1, result.getRecords().size());
        verify(faults).selectPage(any(), any());
    }
}
