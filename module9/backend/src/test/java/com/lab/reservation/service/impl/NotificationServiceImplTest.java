package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.entity.Notification;
import com.lab.reservation.mapper.NotificationMapper;
import com.lab.reservation.vo.NotificationVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationServiceImpl unit tests")
class NotificationServiceImplTest {

    @Mock
    private NotificationMapper notificationMapper;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    @BeforeAll
    static void initMybatisPlusLambdaCache() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Notification.class);
    }

    @Test
    @DisplayName("getNotifications - returns mapped notifications from notification table")
    void getNotifications_success() {
        Notification unread = new Notification();
        unread.setId(10L);
        unread.setUserId(1L);
        unread.setReservationId(100L);
        unread.setType("review");
        unread.setTitle("预约已通过");
        unread.setContent("通过");
        unread.setCreatedAt(LocalDateTime.of(2026, 2, 25, 10, 0));
        unread.setReadAt(null);

        Notification read = new Notification();
        read.setId(11L);
        read.setUserId(1L);
        read.setReservationId(101L);
        read.setType("reservation");
        read.setTitle("预约已提交");
        read.setContent("提交");
        read.setCreatedAt(LocalDateTime.of(2026, 2, 24, 10, 0));
        read.setReadAt(LocalDateTime.of(2026, 2, 24, 11, 0));

        Page<Notification> notificationPage = new Page<>(1, 10);
        notificationPage.setRecords(Arrays.asList(unread, read));
        notificationPage.setTotal(2);
        notificationPage.setPages(1);
        when(notificationMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(notificationPage);

        PageResult<NotificationVO> result = notificationService.getNotifications(1L, 1, 10, null, null);

        assertEquals(2, result.getTotal());
        assertEquals(2, result.getRecords().size());
        assertEquals(10L, result.getRecords().get(0).getId());
        assertFalse(result.getRecords().get(0).isRead());
        assertEquals("review", result.getRecords().get(0).getType());
        assertEquals(11L, result.getRecords().get(1).getId());
        assertTrue(result.getRecords().get(1).isRead());
    }

    @Test
    @DisplayName("getNotifications - applies optional type/read filters")
    void getNotifications_withFilters() {
        Page<Notification> notificationPage = new Page<>(1, 5);
        notificationPage.setRecords(Collections.emptyList());
        notificationPage.setTotal(0);
        notificationPage.setPages(0);
        when(notificationMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(notificationPage);

        notificationService.getNotifications(1L, 1, 5, "review", false);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Notification>> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(notificationMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sql = wrapperCaptor.getValue().getCustomSqlSegment();
        assertTrue(sql.contains("user_id"), "query must filter by user_id");
        assertTrue(sql.contains("type"), "query must filter by type");
        assertTrue(sql.contains("read_at"), "query must filter by read_at");
    }

    @Test
    @DisplayName("getNotifications - invalid type parameter is ignored (no type filter applied)")
    void getNotifications_invalidTypeIgnored() {
        Page<Notification> notificationPage = new Page<>(1, 10);
        notificationPage.setRecords(Collections.emptyList());
        notificationPage.setTotal(0);
        notificationPage.setPages(0);
        when(notificationMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(notificationPage);

        notificationService.getNotifications(1L, 1, 10, "malicious_injection", null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Notification>> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(notificationMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sql = wrapperCaptor.getValue().getCustomSqlSegment();
        assertTrue(sql.contains("user_id"), "query must filter by user_id");
        assertFalse(sql.contains("type"), "invalid type must not be applied as filter");
    }

    @Test
    @DisplayName("getNotifications - valid type 'system' is applied as filter")
    void getNotifications_validSystemType() {
        Page<Notification> notificationPage = new Page<>(1, 10);
        notificationPage.setRecords(Collections.emptyList());
        notificationPage.setTotal(0);
        notificationPage.setPages(0);
        when(notificationMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(notificationPage);

        notificationService.getNotifications(1L, 1, 10, "system", null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Notification>> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(notificationMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sql = wrapperCaptor.getValue().getCustomSqlSegment();
        assertTrue(sql.contains("type"), "valid type 'system' must be applied as filter");
    }

    @Test
    @DisplayName("getUnreadCount - counts unread notifications by user")
    void getUnreadCount_success() {
        when(notificationMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(3L);

        long count = notificationService.getUnreadCount(1L);

        assertEquals(3L, count);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Notification>> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(notificationMapper).selectCount(wrapperCaptor.capture());
        String sql = wrapperCaptor.getValue().getCustomSqlSegment();
        assertTrue(sql.contains("user_id"));
        assertTrue(sql.contains("read_at"));
    }

    @Test
    @DisplayName("markAsRead - updates unread notification owned by user")
    void markAsRead_success() {
        when(notificationMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        notificationService.markAsRead(1L, 10L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<Notification>> wrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(notificationMapper).update(isNull(), wrapperCaptor.capture());
        String sql = wrapperCaptor.getValue().getCustomSqlSegment();
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("user_id"));
        assertTrue(sql.contains("read_at"));
    }

    @Test
    @DisplayName("markAllAsRead - updates all unread notifications owned by user")
    void markAllAsRead_success() {
        when(notificationMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(4);

        notificationService.markAllAsRead(1L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<Notification>> wrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(notificationMapper).update(isNull(), wrapperCaptor.capture());
        String sql = wrapperCaptor.getValue().getCustomSqlSegment();
        assertTrue(sql.contains("user_id"));
        assertTrue(sql.contains("read_at"));
    }

    @Test
    @DisplayName("getNotifications - query conditions are isolated across different users")
    void getNotifications_userIsolation() {
        Page<Notification> emptyPage = new Page<>(1, 10);
        emptyPage.setRecords(Collections.emptyList());
        emptyPage.setTotal(0);
        emptyPage.setPages(0);
        when(notificationMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(emptyPage, emptyPage);

        notificationService.getNotifications(1L, 1, 10, null, null);
        notificationService.getNotifications(2L, 1, 10, null, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Notification>> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(notificationMapper, times(2)).selectPage(any(Page.class), wrapperCaptor.capture());

        List<LambdaQueryWrapper<Notification>> wrappers = wrapperCaptor.getAllValues();
        wrappers.get(0).getSqlSegment();
        wrappers.get(1).getSqlSegment();
        Map<String, Object> firstParams = wrappers.get(0).getParamNameValuePairs();
        Map<String, Object> secondParams = wrappers.get(1).getParamNameValuePairs();
        assertTrue(firstParams.containsValue(1L), "first query should bind userId=1");
        assertFalse(firstParams.containsValue(2L), "first query must not bind userId=2");
        assertTrue(secondParams.containsValue(2L), "second query should bind userId=2");
        assertFalse(secondParams.containsValue(1L), "second query must not bind userId=1");
    }

    @Test
    @DisplayName("markAllAsRead - updates are isolated across different users")
    void markAllAsRead_userIsolation() {
        when(notificationMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        notificationService.markAllAsRead(1L);
        notificationService.markAllAsRead(2L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<Notification>> wrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(notificationMapper, times(2)).update(isNull(), wrapperCaptor.capture());

        List<LambdaUpdateWrapper<Notification>> wrappers = wrapperCaptor.getAllValues();
        wrappers.get(0).getSqlSegment();
        wrappers.get(1).getSqlSegment();
        Map<String, Object> firstParams = wrappers.get(0).getParamNameValuePairs();
        Map<String, Object> secondParams = wrappers.get(1).getParamNameValuePairs();
        assertTrue(firstParams.containsValue(1L), "first update should bind userId=1");
        assertFalse(firstParams.containsValue(2L), "first update must not bind userId=2");
        assertTrue(secondParams.containsValue(2L), "second update should bind userId=2");
        assertFalse(secondParams.containsValue(1L), "second update must not bind userId=1");
    }
}
