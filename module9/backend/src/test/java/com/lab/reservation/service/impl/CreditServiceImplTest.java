package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.entity.CreditRecord;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.CreditRecordMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.vo.CreditRecordVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreditServiceImpl unit tests")
class CreditServiceImplTest {

    @Mock
    private CreditRecordMapper creditRecordMapper;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private CreditServiceImpl creditService;

    private User testUser;
    private CreditRecord testRecord;

    @BeforeEach
    void setUp() {
        com.lab.reservation.TestTables.init();
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setCreditScore(100);

        testRecord = new CreditRecord();
        testRecord.setId(1L);
        testRecord.setUserId(1L);
        testRecord.setChange(-10);
        testRecord.setReason("late return");
        testRecord.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
    }

    // ---- getCreditRecords ----

    @Test
    @DisplayName("getCreditRecords - returns paginated results")
    void getCreditRecords_success() {
        Page<CreditRecord> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(testRecord));
        page.setTotal(1);
        page.setPages(1);

        when(creditRecordMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<CreditRecordVO> result = creditService.getCreditRecords(1L, 1, 10);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        assertEquals(-10, result.getRecords().get(0).getChange());
        assertEquals("late return", result.getRecords().get(0).getReason());
    }

    // ---- adjustCredit ----

    @Test
    @DisplayName("adjustCredit - success with positive change")
    void adjustCredit_positiveChange() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(creditRecordMapper.insert(any(CreditRecord.class))).thenReturn(1);
        when(userMapper.update(isNull(), any())).thenReturn(1);

        assertDoesNotThrow(() -> creditService.adjustCredit(1L, 10, "bonus"));

        verify(creditRecordMapper).insert(argThat(record ->
                record.getUserId().equals(1L) &&
                record.getChange() == 10 &&
                "bonus".equals(record.getReason())
        ));
        verify(userMapper).update(isNull(), any());
    }

    @Test
    @DisplayName("adjustCredit - success with negative change")
    void adjustCredit_negativeChange() {
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(creditRecordMapper.insert(any(CreditRecord.class))).thenReturn(1);
        when(userMapper.update(isNull(), any())).thenReturn(1);

        assertDoesNotThrow(() -> creditService.adjustCredit(1L, -20, "penalty"));

        verify(userMapper).update(isNull(), any());
    }

    @Test
    @DisplayName("adjustCredit - user not found throws NOT_FOUND")
    void adjustCredit_userNotFound() {
        when(userMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> creditService.adjustCredit(999L, 10, "bonus"));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }
}
