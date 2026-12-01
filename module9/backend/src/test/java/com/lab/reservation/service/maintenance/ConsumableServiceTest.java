package com.lab.reservation.service.maintenance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.maintenance.ConsumableDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.maintenance.ConsumableMovement;
import com.lab.reservation.entity.maintenance.ConsumableStock;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.maintenance.ConsumableMovementMapper;
import com.lab.reservation.mapper.maintenance.ConsumableStockMapper;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.vo.maintenance.ConsumableStockVO;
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
@DisplayName("ConsumableService 耗材库存单元测试")
class ConsumableServiceTest {

    @Mock private ConsumableStockMapper stocks;
    @Mock private ConsumableMovementMapper movements;
    @Mock private UserMapper userMapper;

    @InjectMocks private ConsumableService service;

    @BeforeAll
    static void initTables() {
        MaintenanceTestTables.init();
    }

    @BeforeEach
    void setUp() {
        User admin = new User();
        admin.setId(1L);
        admin.setRole("admin");
        admin.setRealName("管理员");
        admin.setStatus("active");
        LoginUser principal = new LoginUser(admin);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        lenient().when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(admin));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private ConsumableStock stock(long id, int quantity, int threshold) {
        ConsumableStock stock = new ConsumableStock();
        stock.setId(id);
        stock.setName("丁腈手套");
        stock.setUnit("盒");
        stock.setQuantity(quantity);
        stock.setWarningThreshold(threshold);
        return stock;
    }

    private ConsumableDTO.Create createDto(int quantity) {
        ConsumableDTO.Create dto = new ConsumableDTO.Create();
        dto.setName("丁腈手套");
        dto.setUnit("盒");
        dto.setQuantity(quantity);
        dto.setWarningThreshold(2);
        return dto;
    }

    private ConsumableDTO.StockChange changeDto(int quantity) {
        ConsumableDTO.StockChange dto = new ConsumableDTO.StockChange();
        dto.setQuantity(quantity);
        dto.setReason("测试");
        return dto;
    }

    @Test
    @DisplayName("初始库存大于0时写入入库流水")
    void createWithInitialQuantityWritesMovement() {
        when(stocks.insert(any())).thenAnswer(invocation -> {
            ConsumableStock row = invocation.getArgument(0);
            row.setId(7L);
            return 1;
        });
        when(movements.insert(any())).thenReturn(1);

        ConsumableStockVO result = service.create(createDto(10));

        assertEquals(10, result.getQuantity());
        verify(movements).insert(argThat(row -> row.getStockId() == 7L
                && row.getChangeQuantity() == 10));
    }

    @Test
    @DisplayName("初始库存为0时不写流水")
    void createWithZeroQuantityWritesNoMovement() {
        when(stocks.insert(any())).thenAnswer(invocation -> {
            ConsumableStock row = invocation.getArgument(0);
            row.setId(8L);
            return 1;
        });

        service.create(createDto(0));

        verify(movements, never()).insert(any());
    }

    @Test
    @DisplayName("同名同单位重复新增被拒绝")
    void duplicateCreateRejected() {
        when(stocks.insert(any())).thenThrow(new DuplicateKeyException("uk_consumable_name_unit"));

        BusinessException error = assertThrows(BusinessException.class, () -> service.create(createDto(1)));

        assertEquals(400, error.getCode());
    }

    @Test
    @DisplayName("出库成功扣减库存并写负流水")
    void stockOutSuccess() {
        ConsumableStock before = stock(5L, 10, 2);
        ConsumableStock after = stock(5L, 8, 2);
        when(stocks.selectById(5L)).thenReturn(before, after);
        when(stocks.update(isNull(), any())).thenReturn(1);
        when(movements.insert(any())).thenReturn(1);

        ConsumableStockVO result = service.stockOut(5L, changeDto(2));

        assertEquals(8, result.getQuantity());
        verify(movements).insert(argThat(row -> row.getChangeQuantity() == -2));
    }

    @Test
    @DisplayName("库存不足时不扣库存也不写成功流水")
    void stockOutInsufficient() {
        when(stocks.selectById(5L)).thenReturn(stock(5L, 1, 2));
        when(stocks.update(isNull(), any())).thenReturn(0);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.stockOut(5L, changeDto(2)));

        assertEquals(MaintenanceErrors.STOCK_INSUFFICIENT, error.getCode());
        verify(movements, never()).insert(any());
    }

    @Test
    @DisplayName("入库加锁读取并写正流水")
    void stockInSuccess() {
        ConsumableStock locked = stock(5L, 5, 2);
        when(stocks.selectOne(any())).thenReturn(locked);
        when(stocks.updateById(any())).thenReturn(1);
        when(movements.insert(any())).thenReturn(1);

        ConsumableStockVO result = service.stockIn(5L, changeDto(3));

        assertEquals(8, result.getQuantity());
        verify(movements).insert(argThat(row -> row.getChangeQuantity() == 3));
    }

    @Test
    @DisplayName("低库存列表标记 lowStock")
    void lowStockMarksRows() {
        when(stocks.selectList(any())).thenReturn(List.of(stock(5L, 1, 2), stock(6L, 9, 2)));

        List<ConsumableStockVO> rows = service.lowStock();

        assertTrue(rows.get(0).isLowStock());
        assertFalse(rows.get(1).isLowStock());
    }

    @Test
    @DisplayName("分页列表返回库存数据")
    void listReturnsPage() {
        Page<ConsumableStock> page = new Page<>(1, 10);
        page.setRecords(List.of(stock(5L, 1, 2)));
        page.setTotal(1);
        page.setPages(1);
        when(stocks.selectPage(any(), any())).thenReturn(page);

        PageResult<ConsumableStockVO> result = service.list("手套", true, 1, 10);

        assertEquals(1, result.getRecords().size());
    }

    @Test
    @DisplayName("流水查询附带耗材名称与操作人")
    void movementsEnrichNames() {
        when(stocks.selectById(5L)).thenReturn(stock(5L, 3, 2));
        lenient().when(stocks.selectBatchIds(anyCollection())).thenReturn(List.of(stock(5L, 3, 2)));
        ConsumableMovement movement = new ConsumableMovement();
        movement.setId(1L);
        movement.setStockId(5L);
        movement.setChangeQuantity(3);
        movement.setReason("入库");
        movement.setOperatorId(1L);
        when(movements.selectList(any())).thenReturn(List.of(movement));

        var rows = service.movements(5L);

        assertEquals("丁腈手套", rows.get(0).getStockName());
        assertEquals("管理员", rows.get(0).getOperatorName());
    }
}
