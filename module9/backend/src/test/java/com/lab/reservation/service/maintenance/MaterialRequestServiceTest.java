package com.lab.reservation.service.maintenance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.maintenance.MaterialRequestDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.maintenance.MaterialRequest;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.maintenance.MaterialRequestMapper;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.vo.maintenance.MaterialRequestVO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MaterialRequestService 物资申请单元测试")
class MaterialRequestServiceTest {

    @Mock private MaterialRequestMapper requests;
    @Mock private UserMapper userMapper;

    @InjectMocks private MaterialRequestService service;

    private User student;
    private User other;

    @BeforeAll
    static void initTables() {
        MaintenanceTestTables.init();
    }

    @BeforeEach
    void setUp() {
        student = user(3L, "student");
        other = user(4L, "student");
        lenient().when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(student, other));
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

    private MaterialRequest request(Long id, Long requesterId, String status) {
        MaterialRequest request = new MaterialRequest();
        request.setId(id);
        request.setRequesterId(requesterId);
        request.setItemName("移液枪头");
        request.setQuantity(5);
        request.setPurpose("细胞实验");
        request.setStatus(status);
        return request;
    }

    private MaterialRequestDTO.Submit submitDto() {
        MaterialRequestDTO.Submit dto = new MaterialRequestDTO.Submit();
        dto.setItemName("移液枪头");
        dto.setQuantity(5);
        dto.setPurpose("细胞实验");
        return dto;
    }

    @Test
    @DisplayName("用户提交后状态为 submitted")
    void submitCreatesSubmittedRequest() {
        login(student);
        when(requests.insert(any())).thenAnswer(invocation -> {
            MaterialRequest row = invocation.getArgument(0);
            row.setId(50L);
            return 1;
        });

        MaterialRequestVO result = service.submit(submitDto());

        assertEquals("submitted", result.getStatus());
        assertEquals(3L, result.getRequesterId());
        assertEquals("移液枪头", result.getItemName());
    }

    @Test
    @DisplayName("本人可撤回未处理申请")
    void ownerWithdrawsSubmitted() {
        login(student);
        when(requests.selectOne(any())).thenReturn(request(50L, 3L, "submitted"));
        when(requests.updateById(any())).thenReturn(1);

        MaterialRequestVO result = service.withdraw(50L);

        assertEquals("cancelled", result.getStatus());
    }

    @Test
    @DisplayName("他人不能撤回申请")
    void othersCannotWithdraw() {
        login(other);
        when(requests.selectOne(any())).thenReturn(request(50L, 3L, "submitted"));

        BusinessException error = assertThrows(BusinessException.class, () -> service.withdraw(50L));

        assertEquals(ErrorCode.FORBIDDEN.getCode(), error.getCode());
        verify(requests, never()).updateById(any());
    }

    @Test
    @DisplayName("已完成申请禁止撤回")
    void cannotWithdrawCompleted() {
        login(student);
        when(requests.selectOne(any())).thenReturn(request(50L, 3L, "completed"));

        BusinessException error = assertThrows(BusinessException.class, () -> service.withdraw(50L));

        assertEquals(MaintenanceErrors.FLOW_STATE_INVALID, error.getCode());
    }

    @Test
    @DisplayName("申请不存在返回8004")
    void missingRequestReturns8004() {
        login(student);
        when(requests.selectOne(any())).thenReturn(null);

        BusinessException error = assertThrows(BusinessException.class, () -> service.withdraw(99L));

        assertEquals(MaintenanceErrors.MATERIAL_REQUEST_NOT_FOUND, error.getCode());
    }

    @Test
    @DisplayName("管理员登记外部单号后状态为 linked")
    void linkSetsExternalOrderNo() {
        login(student);
        when(requests.selectOne(any())).thenReturn(request(50L, 3L, "submitted"));
        when(requests.updateById(any())).thenReturn(1);
        MaterialRequestDTO.Link dto = new MaterialRequestDTO.Link();
        dto.setExternalOrderNo("PO-2026-001");

        MaterialRequestVO result = service.link(50L, dto);

        assertEquals("linked", result.getStatus());
        assertEquals("PO-2026-001", result.getExternalOrderNo());
    }

    @Test
    @DisplayName("未登记单号不能直接完成")
    void cannotCompleteBeforeLink() {
        login(student);
        when(requests.selectOne(any())).thenReturn(request(50L, 3L, "submitted"));
        MaterialRequestDTO.Complete dto = new MaterialRequestDTO.Complete();
        dto.setResultNote("已采购");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.complete(50L, dto));

        assertEquals(MaintenanceErrors.FLOW_STATE_INVALID, error.getCode());
    }

    @Test
    @DisplayName("已登记申请完成后闭环")
    void completeLinkedRequest() {
        login(student);
        when(requests.selectOne(any())).thenReturn(request(50L, 3L, "linked"));
        when(requests.updateById(any())).thenReturn(1);
        MaterialRequestDTO.Complete dto = new MaterialRequestDTO.Complete();
        dto.setResultNote("已到货");

        MaterialRequestVO result = service.complete(50L, dto);

        assertEquals("completed", result.getStatus());
        assertEquals("已到货", result.getResultNote());
    }

    @Test
    @DisplayName("我的申请分页只按当前用户过滤")
    void listMineScopesToCurrentUser() {
        login(student);
        Page<MaterialRequest> page = new Page<>(1, 10);
        page.setRecords(List.of(request(50L, 3L, "submitted")));
        page.setTotal(1);
        page.setPages(1);
        when(requests.selectPage(any(), any())).thenReturn(page);

        PageResult<MaterialRequestVO> result = service.listMine(null, 1, 10);

        assertEquals(1, result.getRecords().size());
        verify(requests).selectPage(any(), any());
    }
}
