package com.lab.reservation.service.impl;

import com.lab.reservation.dto.NotificationSubscriptionDTO;
import com.lab.reservation.entity.NotificationSubscription;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.NotificationSubscriptionMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.vo.NotificationSubscriptionVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationSubscriptionServiceImpl unit tests")
class NotificationSubscriptionServiceImplTest {

    @Mock
    private NotificationSubscriptionMapper notificationSubscriptionMapper;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private NotificationSubscriptionServiceImpl notificationSubscriptionService;

    @Test
    @DisplayName("getSubscriptions - non-admin defaults to enabled when no explicit rows")
    void getSubscriptions_nonAdminDefaultEnabled() {
        User student = new User();
        student.setId(3L);
        student.setRole("student");

        when(userMapper.selectById(3L)).thenReturn(student);
        when(notificationSubscriptionMapper.selectList(any())).thenReturn(Collections.emptyList());

        List<NotificationSubscriptionVO> result = notificationSubscriptionService.getSubscriptions(3L);

        assertEquals(NotificationSubscriptionServiceImpl.SUPPORTED_EVENT_TYPES.size(), result.size());
        assertTrue(result.stream().allMatch(NotificationSubscriptionVO::isEnabled));
    }

    @Test
    @DisplayName("getSubscriptions - admin defaults to disabled when no explicit rows")
    void getSubscriptions_adminDefaultDisabled() {
        User admin = new User();
        admin.setId(1L);
        admin.setRole("admin");

        when(userMapper.selectById(1L)).thenReturn(admin);
        when(notificationSubscriptionMapper.selectList(any())).thenReturn(Collections.emptyList());

        List<NotificationSubscriptionVO> result = notificationSubscriptionService.getSubscriptions(1L);

        assertEquals(NotificationSubscriptionServiceImpl.SUPPORTED_EVENT_TYPES.size(), result.size());
        assertTrue(result.stream().noneMatch(NotificationSubscriptionVO::isEnabled));
    }

    @Test
    @DisplayName("updateSubscriptions - inserts new row and returns latest state")
    void updateSubscriptions_insertNew() {
        User student = new User();
        student.setId(3L);
        student.setRole("student");

        NotificationSubscriptionDTO.Item item = new NotificationSubscriptionDTO.Item();
        item.setEventType("approve");
        item.setEnabled(false);

        when(userMapper.selectById(3L)).thenReturn(student);
        when(notificationSubscriptionMapper.selectList(any()))
                .thenReturn(Collections.emptyList())
                .thenReturn(Collections.singletonList(buildSub(3L, "approve", false)));

        List<NotificationSubscriptionVO> result =
                notificationSubscriptionService.updateSubscriptions(3L, Collections.singletonList(item));

        verify(notificationSubscriptionMapper, times(1)).insert(any(NotificationSubscription.class));
        assertEquals(NotificationSubscriptionServiceImpl.SUPPORTED_EVENT_TYPES.size(), result.size());
        assertTrue(result.stream().anyMatch(vo -> "approve".equals(vo.getEventType()) && !vo.isEnabled()));
    }

    @Test
    @DisplayName("updateSubscriptions - falls back to update on concurrent insert (DuplicateKeyException)")
    void updateSubscriptions_duplicateKeyFallsBackToUpdate() {
        User student = new User();
        student.setId(3L);
        student.setRole("student");

        NotificationSubscriptionDTO.Item item = new NotificationSubscriptionDTO.Item();
        item.setEventType("submit");
        item.setEnabled(true);

        when(userMapper.selectById(3L)).thenReturn(student);
        // First selectList for update logic returns empty (no existing row)
        // Second selectList for getSubscriptions at the end
        when(notificationSubscriptionMapper.selectList(any()))
                .thenReturn(Collections.emptyList())
                .thenReturn(Collections.singletonList(buildSub(3L, "submit", true)));

        // Simulate concurrent insert race: insert throws DuplicateKeyException
        doThrow(new DuplicateKeyException("duplicate")).when(notificationSubscriptionMapper).insert(any(NotificationSubscription.class));
        when(notificationSubscriptionMapper.update(any(NotificationSubscription.class), any())).thenReturn(1);

        List<NotificationSubscriptionVO> result =
                notificationSubscriptionService.updateSubscriptions(3L, Collections.singletonList(item));

        // Verify insert was attempted, then fallback update was called
        verify(notificationSubscriptionMapper, times(1)).insert(any(NotificationSubscription.class));
        verify(notificationSubscriptionMapper, times(1)).update(any(NotificationSubscription.class), any());
        assertEquals(NotificationSubscriptionServiceImpl.SUPPORTED_EVENT_TYPES.size(), result.size());
    }

    private NotificationSubscription buildSub(Long userId, String eventType, boolean enabled) {
        NotificationSubscription sub = new NotificationSubscription();
        sub.setId(1L);
        sub.setUserId(userId);
        sub.setEventType(eventType);
        sub.setEnabled(enabled);
        return sub;
    }
}
