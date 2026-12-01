package com.lab.reservation.service;

import com.lab.reservation.dto.NotificationSubscriptionDTO;
import com.lab.reservation.vo.NotificationSubscriptionVO;

import java.util.List;

public interface NotificationSubscriptionService {

    List<NotificationSubscriptionVO> getSubscriptions(Long userId);

    List<NotificationSubscriptionVO> updateSubscriptions(Long userId, List<NotificationSubscriptionDTO.Item> items);
}
