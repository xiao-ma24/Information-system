package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.EquipmentDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.service.EquipmentService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.EquipmentVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EquipmentServiceImpl implements EquipmentService {

    private static final Map<String, String> CATEGORY_CODE_TO_LABEL = Map.of(
            "optical", "光学仪器",
            "electronic", "电子设备",
            "chemical", "化学仪器",
            "mechanical", "机械设备",
            "computing", "计算设备",
            "other", "其他"
    );

    private static final Map<String, String> CATEGORY_LABEL_TO_CODE = CATEGORY_CODE_TO_LABEL.entrySet()
            .stream()
            .collect(Collectors.toMap(Map.Entry::getValue, Map.Entry::getKey));

    private final EquipmentMapper equipmentMapper;
    private final LabMapper labMapper;
    private final com.lab.reservation.mapper.ReservationMapper reservationMapper;
    private final com.lab.reservation.service.VenueService venues;
    private final com.lab.reservation.mapper.EquipmentConfigMapper configs;
    private final com.lab.reservation.mapper.EquipmentStateRecordMapper stateRecords;
    private final com.lab.reservation.mapper.RescheduleRequestMapper reschedules;

    @Override
    public PageResult<EquipmentVO> getEquipmentList(String keyword, String category,
                                                     Long labId, String status,
                                                     int page, int size) {
        Page<Equipment> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Equipment> wrapper = new LambdaQueryWrapper<>();

        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(Equipment::getName, keyword)
                    .or().like(Equipment::getSerialNumber, keyword)
                    .or().like(Equipment::getModel, keyword));
        }
        if (category != null && !category.isBlank()) {
            List<String> categoryAliases = resolveCategoryAliases(category);
            if (categoryAliases.size() == 1) {
                wrapper.eq(Equipment::getCategory, categoryAliases.get(0));
            } else {
                wrapper.in(Equipment::getCategory, categoryAliases);
            }
        }
        if (labId != null) {
            wrapper.eq(Equipment::getLabId, labId);
        }
        if (status != null && !status.isEmpty()) {
            wrapper.eq(Equipment::getStatus, status);
        }
        wrapper.orderByDesc(Equipment::getCreatedAt);

        Page<Equipment> result = equipmentMapper.selectPage(pageParam, wrapper);
        List<EquipmentVO> records = result.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    List<String> resolveCategoryAliases(String category) {
        String normalizedCategory = category.trim();
        LinkedHashSet<String> aliases = new LinkedHashSet<>();
        aliases.add(normalizedCategory);

        String categoryLabel = CATEGORY_CODE_TO_LABEL.get(normalizedCategory);
        if (categoryLabel != null) {
            aliases.add(categoryLabel);
        }

        String categoryCode = CATEGORY_LABEL_TO_CODE.get(normalizedCategory);
        if (categoryCode != null) {
            aliases.add(categoryCode);
        }
        return List.copyOf(aliases);
    }

    @Override
    public EquipmentVO getEquipmentDetail(Long id) {
        Equipment equipment = equipmentMapper.selectById(id);
        if (equipment == null) {
            throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        }
        return toVO(equipment);
    }

    @Override
    public EquipmentVO createEquipment(EquipmentDTO.CreateRequest request) {
        Equipment equipment = new Equipment();
        equipment.setName(request.getName());
        equipment.setModel(request.getModel());
        equipment.setSerialNumber(request.getSerialNumber());
        equipment.setCategory(request.getCategory());
        equipment.setDepartment(request.getDepartment());
        equipment.setLabId(request.getLabId());
        equipment.setDescription(request.getDescription());
        equipment.setManufacturer(request.getManufacturer());
        equipment.setVendorContact(request.getVendorContact());
        equipment.setVendorPhone(request.getVendorPhone());
        if (request.getPurchaseDate() != null && !request.getPurchaseDate().isEmpty()) {
            equipment.setPurchaseDate(LocalDate.parse(request.getPurchaseDate()));
        }
        equipment.setServiceLifeYears(request.getServiceLifeYears() != null && request.getServiceLifeYears() > 0
                ? request.getServiceLifeYears() : 10);
        equipment.setValue(request.getValue());
        equipment.setStatus("available");

        equipmentMapper.insert(equipment);
        return toVO(equipment);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public EquipmentVO updateEquipment(Long id, EquipmentDTO.CreateRequest request) {
        Equipment equipment = equipmentMapper.selectById(id);
        if (equipment == null) {
            throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        }

        venues.lockLabs(equipment.getLabId(),request.getLabId());
        if(!java.util.Objects.equals(equipment.getLabId(),request.getLabId()) && reservationMapper.selectCount(
                new LambdaQueryWrapper<com.lab.reservation.entity.Reservation>().eq(com.lab.reservation.entity.Reservation::getEquipmentId,id)
                .in(com.lab.reservation.entity.Reservation::getStatus,com.lab.reservation.common.ReservationRules.ACTIVE_STATUSES).last("FOR UPDATE"))>0)
            throw new BusinessException(ErrorCode.EQUIPMENT_RESERVED);
        equipment.setName(request.getName());
        equipment.setModel(request.getModel());
        equipment.setSerialNumber(request.getSerialNumber());
        equipment.setCategory(request.getCategory());
        equipment.setDepartment(request.getDepartment());
        equipment.setLabId(request.getLabId());
        equipment.setDescription(request.getDescription());
        equipment.setManufacturer(request.getManufacturer());
        equipment.setVendorContact(request.getVendorContact());
        equipment.setVendorPhone(request.getVendorPhone());
        if (request.getPurchaseDate() != null && !request.getPurchaseDate().isEmpty()) {
            equipment.setPurchaseDate(LocalDate.parse(request.getPurchaseDate()));
        }
        if (request.getServiceLifeYears() != null && request.getServiceLifeYears() > 0) {
            equipment.setServiceLifeYears(request.getServiceLifeYears());
        } else if (equipment.getServiceLifeYears() == null) {
            equipment.setServiceLifeYears(10);
        }
        equipment.setValue(request.getValue());

        equipmentMapper.update(null,new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Equipment>()
                .eq(Equipment::getId,id).set(Equipment::getName,equipment.getName()).set(Equipment::getModel,equipment.getModel())
                .set(Equipment::getSerialNumber,equipment.getSerialNumber()).set(Equipment::getCategory,equipment.getCategory())
                .set(Equipment::getDepartment,equipment.getDepartment())
                .set(Equipment::getLabId,equipment.getLabId()).set(Equipment::getDescription,equipment.getDescription())
                .set(Equipment::getManufacturer,equipment.getManufacturer())
                .set(Equipment::getVendorContact,equipment.getVendorContact())
                .set(Equipment::getVendorPhone,equipment.getVendorPhone())
                .set(Equipment::getPurchaseDate,equipment.getPurchaseDate())
                .set(Equipment::getServiceLifeYears,equipment.getServiceLifeYears())
                .set(Equipment::getValue,equipment.getValue()));
        return toVO(equipment);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void deleteEquipment(Long id) {
        Equipment e=equipmentMapper.selectById(id);if(e==null)throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        venues.lockLabs(e.getLabId());
        if(reservationMapper.selectCount(new LambdaQueryWrapper<com.lab.reservation.entity.Reservation>()
                .eq(com.lab.reservation.entity.Reservation::getEquipmentId,id))>0
            ||configs.selectCount(new LambdaQueryWrapper<com.lab.reservation.entity.EquipmentConfig>().eq(com.lab.reservation.entity.EquipmentConfig::getEquipmentId,id))>0
            ||stateRecords.selectCount(new LambdaQueryWrapper<com.lab.reservation.entity.EquipmentStateRecord>().eq(com.lab.reservation.entity.EquipmentStateRecord::getEquipmentId,id))>0
            ||reschedules.selectCount(new LambdaQueryWrapper<com.lab.reservation.entity.RescheduleRequest>().and(w->w
                .eq(com.lab.reservation.entity.RescheduleRequest::getEquipmentId,id).or().eq(com.lab.reservation.entity.RescheduleRequest::getOldEquipmentId,id)))>0)
            throw new BusinessException(ErrorCode.RESOURCE_REFERENCED);
        equipmentMapper.deleteById(id);
    }

    @Override
    public String uploadImage(Long id, String filePath) {
        Equipment equipment = equipmentMapper.selectById(id);
        if (equipment == null) {
            throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        }
        equipmentMapper.update(null,new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Equipment>()
                .eq(Equipment::getId,id).set(Equipment::getImage,filePath));
        return filePath;
    }

    @Override
    public List<EquipmentVO> getDueReplacements() {
        List<Equipment> list = equipmentMapper.selectList(
                new LambdaQueryWrapper<Equipment>()
                        .ne(Equipment::getStatus, "scrapped")
                        .isNotNull(Equipment::getPurchaseDate)
        );
        return list.stream()
                .map(this::toVO)
                .filter(vo -> Boolean.TRUE.equals(vo.getReplacementAlert()))
                .sorted(Comparator.comparingLong(vo -> vo.getDaysUntilReplacement() != null ? vo.getDaysUntilReplacement() : Long.MAX_VALUE))
                .collect(Collectors.toList());
    }

    private EquipmentVO toVO(Equipment equipment) {
        EquipmentVO vo = new EquipmentVO();
        vo.setId(equipment.getId());
        vo.setAssetId(equipment.getAssetId());
        vo.setName(equipment.getName());
        vo.setModel(equipment.getModel());
        vo.setSerialNumber(equipment.getSerialNumber());
        vo.setCategory(equipment.getCategory());
        vo.setLabId(equipment.getLabId());
        vo.setStatus(equipment.getStatus());
        vo.setDescription(equipment.getDescription());
        vo.setImage(equipment.getImage());
        vo.setManufacturer(equipment.getManufacturer());
        vo.setVendorContact(equipment.getVendorContact());
        vo.setVendorPhone(equipment.getVendorPhone());
        vo.setPurchaseDate(equipment.getPurchaseDate() != null
                ? equipment.getPurchaseDate().toString() : null);
        int lifeYears = equipment.getServiceLifeYears() != null && equipment.getServiceLifeYears() > 0
                ? equipment.getServiceLifeYears() : 10;
        vo.setServiceLifeYears(lifeYears);
        if (equipment.getPurchaseDate() != null && !"scrapped".equals(equipment.getStatus())) {
            LocalDate dueDate = equipment.getPurchaseDate().plusYears(lifeYears);
            int daysLeft = (int) ChronoUnit.DAYS.between(LocalDate.now(), dueDate);
            vo.setReplacementDueDate(dueDate.toString());
            vo.setDaysUntilReplacement(daysLeft);
            vo.setReplacementAlert(daysLeft <= 180);
        } else {
            vo.setReplacementAlert(false);
        }
        vo.setValue(equipment.getValue());
        vo.setManualUrl(equipment.getManualUrl());
        vo.setCreatedAt(ConvertUtil.formatDateTime(equipment.getCreatedAt()));

        // Enrich lab name & department
        String dept = equipment.getDepartment();
        if (equipment.getLabId() != null) {
            Lab lab = labMapper.selectById(equipment.getLabId());
            if (lab != null) {
                vo.setLabName(lab.getName());
                if (dept == null || dept.isBlank()) {
                    dept = lab.getDepartment();
                }
            }
        }
        vo.setDepartment(dept);

        return vo;
    }
}
