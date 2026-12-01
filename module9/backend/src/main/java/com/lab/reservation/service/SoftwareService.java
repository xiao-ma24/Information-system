package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.SoftwareDTO;
import com.lab.reservation.vo.SoftwareVO;

import java.util.List;

public interface SoftwareService {
    PageResult<SoftwareVO> getSoftwareList(String keyword, String category, Boolean dueOnly, int page, int size);
    SoftwareVO getSoftwareDetail(Long id);
    List<SoftwareVO> getDueUpdates();
    SoftwareVO createSoftware(SoftwareDTO.CreateRequest request);
    SoftwareVO updateSoftware(Long id, SoftwareDTO.CreateRequest request);
    SoftwareVO completeUpdate(Long id, SoftwareDTO.CompleteUpdateRequest request);
    void deleteSoftware(Long id);
}
