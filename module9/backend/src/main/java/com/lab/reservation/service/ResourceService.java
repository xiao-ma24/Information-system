package com.lab.reservation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.ResourceDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.vo.LabVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;

@Service @RequiredArgsConstructor
public class ResourceService {
    private final LabMapper labs;
    private final EquipmentMapper equipment;
    private final EquipmentConfigMapper configs;
    private final LabService labDetails;
    private final EquipmentStateService states;

    public PageResult<LabVO> search(ResourceDTO.Query query) {
        LambdaQueryWrapper<Lab> filter=new LambdaQueryWrapper<>();
        if(query.getLabType()!=null)filter.eq(Lab::getLabType,query.getLabType());
        if(query.getCapacityMin()!=null)filter.ge(Lab::getCapacity,query.getCapacityMin());
        if(query.getStatus()!=null)filter.eq(Lab::getStatus,query.getStatus());
        if(query.getKeyword()!=null&&!query.getKeyword().isBlank())filter.and(w->w.like(Lab::getName,query.getKeyword()).or().like(Lab::getLocation,query.getKeyword()));
        if(query.getConfigKeyword()!=null&&!query.getConfigKeyword().isBlank()) {
            List<Long> ids=configs.selectList(new LambdaQueryWrapper<EquipmentConfig>().and(w->w.like(EquipmentConfig::getOs,query.getConfigKeyword())
                    .or().like(EquipmentConfig::getSoftware,query.getConfigKeyword()).or().like(EquipmentConfig::getSpec,query.getConfigKeyword())))
                    .stream().map(EquipmentConfig::getEquipmentId).collect(Collectors.toList());
            if(ids.isEmpty())return new PageResult<>(List.of(),0,query.getPage(),query.getSize(),0);
            List<Long> labIds=equipment.selectList(new LambdaQueryWrapper<Equipment>().in(Equipment::getId,ids)
                    .ne(Equipment::getStatus,"scrapped")).stream().map(Equipment::getLabId).distinct().collect(Collectors.toList());
            if(labIds.isEmpty())return new PageResult<>(List.of(),0,query.getPage(),query.getSize(),0);
            filter.in(Lab::getId,labIds);
        }
        Page<Lab> page=labs.selectPage(new Page<>(query.getPage(),query.getSize()),filter.orderByDesc(Lab::getCreatedAt));
        List<LabVO> rows=page.getRecords().stream().map(l->labDetails.getLabDetail(l.getId())).collect(Collectors.toList());
        return new PageResult<>(rows,page.getTotal(),page.getCurrent(),page.getSize(),page.getPages());
    }
    public EquipmentConfig get(Long equipmentId) {
        if(equipment.selectById(equipmentId)==null)throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        return configs.selectOne(new LambdaQueryWrapper<EquipmentConfig>().eq(EquipmentConfig::getEquipmentId,equipmentId));
    }
    @Transactional public EquipmentConfig configure(Long id,ResourceDTO.Config dto) {
        Equipment e=states.lockManaged(id);if("scrapped".equals(e.getStatus()))throw new BusinessException(ErrorCode.EQUIPMENT_STATE_INVALID);
        EquipmentConfig c=configs.selectOne(new LambdaQueryWrapper<EquipmentConfig>().eq(EquipmentConfig::getEquipmentId,id).last("FOR UPDATE"));
        boolean insert=c==null;if(insert){c=new EquipmentConfig();c.setEquipmentId(id);}
        c.setOs(dto.getOs());c.setSoftware(dto.getSoftware());c.setSpec(dto.getSpec());c.setRemark(dto.getRemark());c.setUpdatedBy(SecurityUtil.getCurrentUserId());
        if(insert)configs.insert(c);
        else configs.update(null,new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<EquipmentConfig>()
                .eq(EquipmentConfig::getId,c.getId()).set(EquipmentConfig::getOs,c.getOs()).set(EquipmentConfig::getSoftware,c.getSoftware())
                .set(EquipmentConfig::getSpec,c.getSpec()).set(EquipmentConfig::getRemark,c.getRemark())
                .set(EquipmentConfig::getUpdatedBy,c.getUpdatedBy()).set(EquipmentConfig::getUpdatedAt,BusinessTime.now()));
        return c;
    }
    @Transactional public void deleteConfig(Long id) {
        states.lockManaged(id);configs.delete(new LambdaQueryWrapper<EquipmentConfig>().eq(EquipmentConfig::getEquipmentId,id));
    }
}
