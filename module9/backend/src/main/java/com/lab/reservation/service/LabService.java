package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.LabDTO;
import com.lab.reservation.vo.LabVO;

public interface LabService {
    PageResult<LabVO> getLabList(int page, int size);
    LabVO getLabDetail(Long id);
    LabVO createLab(LabDTO.CreateRequest request);
    LabVO updateLab(Long id, LabDTO.CreateRequest request);
    void deleteLab(Long id);
}
