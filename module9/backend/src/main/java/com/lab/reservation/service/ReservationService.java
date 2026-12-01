package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.vo.ReservationVO;
import com.lab.reservation.vo.TimeSlotVO;

import java.util.List;

public interface ReservationService {
    PageResult<ReservationVO> getReservationList(ReservationDTO.QueryRequest query);
    ReservationVO getReservation(Long id);
    ReservationVO createReservation(Long userId, ReservationDTO.CreateRequest request);
    ReservationVO updateReservation(Long id, ReservationDTO.CreateRequest request);
    void cancelReservation(Long id, Long userId);
    void cancelReservation(Long id, Long userId, String reason);
    List<TimeSlotVO> getTimeSlots(Long equipmentId, String date);
}
