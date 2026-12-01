package com.lab.reservation.service;

import com.lab.reservation.vo.OrderVO;

public interface OrderService {
    OrderVO getOrder(Long reservationId);
    OrderVO getOrderByReservation(Long reservationId);
    void addEvent(Long reservationId, String action, String operator, String comment);
}
