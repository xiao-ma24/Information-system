package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessTime;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.entity.Notification;
import com.lab.reservation.mapper.NotificationMapper;
import com.lab.reservation.service.NotificationService;
import com.lab.reservation.vo.NotificationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final Set<String> ALLOWED_NOTIFICATION_TYPES = Set.of("reservation", "review", "usage", "system");

    private final NotificationMapper notificationMapper;

    @Override
    public PageResult<NotificationVO> getNotifications(Long userId, int page, int size, String type, Boolean read) {
        LambdaQueryWrapper<Notification> queryWrapper = new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .orderByDesc(Notification::getCreatedAt)
                .orderByDesc(Notification::getId);

        if (type != null && !type.trim().isEmpty()) {
            String normalizedType = type.trim().toLowerCase(Locale.ROOT);
            if (ALLOWED_NOTIFICATION_TYPES.contains(normalizedType)) {
                queryWrapper.eq(Notification::getType, normalizedType);
            }
        }
        if (read != null) {
            if (read) {
                queryWrapper.isNotNull(Notification::getReadAt);
            } else {
                queryWrapper.isNull(Notification::getReadAt);
            }
        }

        Page<Notification> notificationPage = notificationMapper.selectPage(
                new Page<>(page, size), queryWrapper);

        List<NotificationVO> items = notificationPage.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());

        return new PageResult<>(items, notificationPage.getTotal(),
                notificationPage.getCurrent(), notificationPage.getSize(), notificationPage.getPages());
    }

    @Override
    public long getUnreadCount(Long userId) {
        LambdaQueryWrapper<Notification> queryWrapper = new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt);
        Long count = notificationMapper.selectCount(queryWrapper);
        return count != null ? count : 0;
    }

    @Override
    public void markAsRead(Long userId, Long notificationId) {
        LambdaUpdateWrapper<Notification> updateWrapper = new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getId, notificationId)
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, BusinessTime.now());
        notificationMapper.update(null, updateWrapper);
    }

    @Override
    public void markAllAsRead(Long userId) {
        LambdaUpdateWrapper<Notification> updateWrapper = new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, BusinessTime.now());
        notificationMapper.update(null, updateWrapper);
    }

    private NotificationVO toVO(Notification notification) {
        NotificationVO vo = new NotificationVO();
        vo.setId(notification.getId());
        vo.setTitle(notification.getTitle());
        vo.setContent(notification.getContent());
        vo.setType(notification.getType());
        vo.setRead(notification.getReadAt() != null);
        vo.setReservationId(notification.getReservationId());
        vo.setCreatedAt(notification.getCreatedAt());
        return vo;
    }
}
