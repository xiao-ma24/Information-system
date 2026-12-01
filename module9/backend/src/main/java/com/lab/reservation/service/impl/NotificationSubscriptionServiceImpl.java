package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.reservation.dto.NotificationSubscriptionDTO;
import com.lab.reservation.entity.NotificationSubscription;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.NotificationSubscriptionMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.service.NotificationSubscriptionService;
import com.lab.reservation.vo.NotificationSubscriptionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationSubscriptionServiceImpl implements NotificationSubscriptionService {

    public static final List<String> SUPPORTED_EVENT_TYPES = Collections.unmodifiableList(Arrays.asList(
            "submit", "approve", "reject", "modify", "cancel", "check-in", "check-out", "lock", "unlock",
            "reschedule-request", "reschedule-approve", "reschedule-reject", "reschedule-withdraw"
    ));

    private final NotificationSubscriptionMapper notificationSubscriptionMapper;
    private final UserMapper userMapper;

    @Override
    public List<NotificationSubscriptionVO> getSubscriptions(Long userId) {
        User user = userMapper.selectById(userId);
        boolean defaultEnabled = user != null && !"admin".equals(user.getRole());

        LambdaQueryWrapper<NotificationSubscription> queryWrapper = new LambdaQueryWrapper<NotificationSubscription>()
                .eq(NotificationSubscription::getUserId, userId);
        List<NotificationSubscription> subscriptions = notificationSubscriptionMapper.selectList(queryWrapper);

        Map<String, Boolean> enabledByType = subscriptions.stream()
                .collect(Collectors.toMap(
                        NotificationSubscription::getEventType,
                        sub -> Boolean.TRUE.equals(sub.getEnabled()),
                        (left, right) -> right
                ));

        List<NotificationSubscriptionVO> result = new ArrayList<>();
        for (String eventType : SUPPORTED_EVENT_TYPES) {
            NotificationSubscriptionVO vo = new NotificationSubscriptionVO();
            vo.setEventType(eventType);
            vo.setEnabled(enabledByType.containsKey(eventType)
                    ? Boolean.TRUE.equals(enabledByType.get(eventType))
                    : defaultEnabled);
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional
    public List<NotificationSubscriptionVO> updateSubscriptions(Long userId, List<NotificationSubscriptionDTO.Item> items) {
        if (items == null || items.isEmpty()) {
            return getSubscriptions(userId);
        }

        Map<String, Boolean> updates = new LinkedHashMap<>();
        for (NotificationSubscriptionDTO.Item item : items) {
            if (item == null || item.getEventType() == null) {
                continue;
            }
            String normalizedType = item.getEventType().trim();
            if (!SUPPORTED_EVENT_TYPES.contains(normalizedType)) {
                continue;
            }
            updates.put(normalizedType, Boolean.TRUE.equals(item.getEnabled()));
        }
        if (updates.isEmpty()) {
            return getSubscriptions(userId);
        }

        LambdaQueryWrapper<NotificationSubscription> queryWrapper = new LambdaQueryWrapper<NotificationSubscription>()
                .eq(NotificationSubscription::getUserId, userId);
        Map<String, NotificationSubscription> existingByType = notificationSubscriptionMapper.selectList(queryWrapper)
                .stream()
                .collect(Collectors.toMap(NotificationSubscription::getEventType, row -> row, (left, right) -> right));

        for (Map.Entry<String, Boolean> entry : updates.entrySet()) {
            NotificationSubscription existing = existingByType.get(entry.getKey());
            if (existing == null) {
                NotificationSubscription created = new NotificationSubscription();
                created.setUserId(userId);
                created.setEventType(entry.getKey());
                created.setEnabled(entry.getValue());
                try {
                    notificationSubscriptionMapper.insert(created);
                } catch (DuplicateKeyException e) {
                    // Concurrent insert won the race; fall back to update
                    LambdaQueryWrapper<NotificationSubscription> fallback = new LambdaQueryWrapper<NotificationSubscription>()
                            .eq(NotificationSubscription::getUserId, userId)
                            .eq(NotificationSubscription::getEventType, entry.getKey());
                    NotificationSubscription patch = new NotificationSubscription();
                    patch.setEnabled(entry.getValue());
                    notificationSubscriptionMapper.update(patch, fallback);
                }
                continue;
            }

            if (!Objects.equals(existing.getEnabled(), entry.getValue())) {
                NotificationSubscription patch = new NotificationSubscription();
                patch.setId(existing.getId());
                patch.setEnabled(entry.getValue());
                notificationSubscriptionMapper.updateById(patch);
            }
        }

        return getSubscriptions(userId);
    }
}
