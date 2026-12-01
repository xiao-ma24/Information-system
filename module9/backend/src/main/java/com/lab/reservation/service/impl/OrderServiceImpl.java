package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessTime;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.AfterCommit;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.OrderEventVO;
import com.lab.reservation.vo.OrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final ReservationMapper reservationMapper;
    private final OrderEventMapper orderEventMapper;
    private final UserMapper userMapper;
    private final EquipmentMapper equipmentMapper;
    private final LabMapper labMapper;
    private final NotificationProjector notificationProjector;
    private final RescheduleRequestMapper reschedules;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.lab.reservation.mapper.rental.ExternalRentalMapper externalRentals;

    @Override
    public OrderVO getOrder(Long reservationId) {
        return buildOrderVO(reservationId);
    }

    @Override
    public OrderVO getOrderByReservation(Long reservationId) {
        return buildOrderVO(reservationId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void addEvent(Long reservationId, String action, String operator, String comment) {
        Reservation reservation = reservationMapper.selectById(reservationId);
        OrderEvent event = new OrderEvent();
        event.setReservationId(reservationId);
        event.setUserId(reservation.getUserId());
        event.setAction(action);
        event.setOperator(operator);
        event.setComment(comment);
        event.setTimestamp(BusinessTime.now());
        orderEventMapper.insert(event);
        if(java.util.Set.of("cancel","check-in","auto-check-in","check-out","auto-check-out").contains(action))
            reschedules.update(null,new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<RescheduleRequest>()
                .eq(RescheduleRequest::getReservationId,reservationId).eq(RescheduleRequest::getStatus,"pending")
                .set(RescheduleRequest::getStatus,"obsolete").set(RescheduleRequest::getReviewedAt,BusinessTime.now()));
        if(externalRentals!=null && java.util.Set.of("reject","cancel").contains(action))
            externalRentals.update(null,new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<com.lab.reservation.entity.rental.ExternalRental>()
                .eq(com.lab.reservation.entity.rental.ExternalRental::getReservationId,reservationId)
                .eq(com.lab.reservation.entity.rental.ExternalRental::getStatus,"submitted")
                .set(com.lab.reservation.entity.rental.ExternalRental::getStatus,"cancelled"));
        AfterCommit.run(() -> notificationProjector.project(event));
    }

    private OrderVO buildOrderVO(Long reservationId) {
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        if (!"admin".equals(SecurityUtil.getCurrentRole())
                && !reservation.getUserId().equals(SecurityUtil.getCurrentUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        OrderVO vo = new OrderVO();
        vo.setId(reservation.getId());
        vo.setReservationId(reservation.getId());
        vo.setUserId(reservation.getUserId());
        vo.setEquipmentId(reservation.getEquipmentId());
        vo.setLabId(reservation.getLabId());vo.setSourceType(reservation.getSourceType());
        Lab lab=reservation.getLabId()==null?null:labMapper.selectById(reservation.getLabId());if(lab!=null)vo.setLabName(lab.getName());
        vo.setStatus(reservation.getStatus());
        vo.setCreatedAt(ConvertUtil.formatDateTime(reservation.getCreatedAt()));

        // Enrich user name
        if (reservation.getUserId() != null) {
            User user = userMapper.selectById(reservation.getUserId());
            if (user != null) {
                vo.setUserName(user.getRealName());
            }
        }

        // Enrich equipment name
        if (reservation.getEquipmentId() != null) {
            Equipment equipment = equipmentMapper.selectById(reservation.getEquipmentId());
            if (equipment != null) {
                vo.setEquipmentName(equipment.getName());
            }
        }

        // Build timeline
        LambdaQueryWrapper<OrderEvent> eventWrapper = new LambdaQueryWrapper<>();
        eventWrapper.eq(OrderEvent::getReservationId, reservationId);
        eventWrapper.orderByAsc(OrderEvent::getTimestamp);
        List<OrderEvent> events = orderEventMapper.selectList(eventWrapper);

        List<OrderEventVO> timeline = events.stream().map(event -> {
            OrderEventVO evo = new OrderEventVO();
            evo.setAction(event.getAction());
            evo.setOperator(event.getOperator());
            evo.setComment(event.getComment());
            evo.setTimestamp(ConvertUtil.formatDateTime(event.getTimestamp()));
            return evo;
        }).collect(Collectors.toList());

        vo.setTimeline(timeline);
        return vo;
    }
}
