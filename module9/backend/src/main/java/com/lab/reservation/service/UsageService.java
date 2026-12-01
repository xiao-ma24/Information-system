package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.UsageDTO;
import com.lab.reservation.vo.RealtimeStatusVO;
import com.lab.reservation.vo.UsageVO;

import java.util.List;

public interface UsageService {
    PageResult<UsageVO> getUsageRecords(int page, int size, Long equipmentId);
    void submitAction(Long userId, UsageDTO.ActionRequest request);
    List<RealtimeStatusVO> getRealtimeStatus(Long labId);
}
