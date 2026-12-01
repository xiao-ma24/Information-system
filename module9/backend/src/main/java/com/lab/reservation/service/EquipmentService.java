package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.EquipmentDTO;
import com.lab.reservation.vo.EquipmentVO;

import java.util.List;

public interface EquipmentService {
    PageResult<EquipmentVO> getEquipmentList(String keyword, String category, Long labId,
                                              String status, int page, int size);
    List<EquipmentVO> getDueReplacements();
    EquipmentVO getEquipmentDetail(Long id);
    EquipmentVO createEquipment(EquipmentDTO.CreateRequest request);
    EquipmentVO updateEquipment(Long id, EquipmentDTO.CreateRequest request);
    void deleteEquipment(Long id);
    String uploadImage(Long id, String filePath);
}
