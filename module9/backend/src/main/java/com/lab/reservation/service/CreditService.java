package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.vo.CreditRecordVO;

public interface CreditService {
    PageResult<CreditRecordVO> getCreditRecords(Long userId, int page, int size);
    void adjustCredit(Long userId, int change, String reason);
}
