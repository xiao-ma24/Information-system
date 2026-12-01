package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.entity.LeaseEmployee;
import com.ustb.asset.module3_lease.entity.Lease;
import com.ustb.asset.module3_lease.entity.Space;
import com.ustb.asset.module3_lease.mapper.LeaseEmployeeMapper;
import com.ustb.asset.module3_lease.mapper.LeaseMapper;
import com.ustb.asset.module3_lease.mapper.SpaceMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SpaceService {

    private final SpaceMapper spaceMapper;
    private final LeaseMapper leaseMapper;
    private final LeaseEmployeeMapper employeeMapper;

    public SpaceService(SpaceMapper spaceMapper, LeaseMapper leaseMapper, LeaseEmployeeMapper employeeMapper) {
        this.spaceMapper = spaceMapper;
        this.leaseMapper = leaseMapper;
        this.employeeMapper = employeeMapper;
    }

    public List<Map<String, Object>> list(Integer status, String building, String keyword) {
        QueryWrapper<Space> wrapper = new QueryWrapper<>();
        if (status != null) {
            wrapper.eq("room_status", status);
        }
        if (StringUtils.hasText(building)) {
            wrapper.eq("building_id", building);
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like("room_id", kw).or().like("building_id", kw)
                    .or().like("room_number", kw));
        }
        wrapper.orderByAsc("building_id", "room_number");
        List<Space> spaces = spaceMapper.selectList(wrapper);

        List<Lease> activeLeases = leaseMapper.selectList(new QueryWrapper<Lease>().eq("lease_status", 1));
        Map<String, Lease> leaseBySpace = activeLeases.stream()
                .collect(Collectors.toMap(Lease::getSpaceId, l -> l, (a, b) -> a));
        Map<String, LeaseEmployee> empMap = employeeMapper.selectList(null).stream()
                .collect(Collectors.toMap(LeaseEmployee::getEmpId, e -> e));
        int year = LocalDate.now().getYear();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Space space : spaces) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("spaceId", space.getSpaceId());
            row.put("building", space.getBuilding());
            row.put("region", space.getRegion());
            row.put("roomNo", space.getRoomNo());
            row.put("floor", space.getFloor());
            row.put("area", space.getArea());
            row.put("spaceType", space.getSpaceType());
            row.put("status", space.getStatus());
            row.put("orientation", space.getOrientation());
            row.put("decoration", space.getDecoration());
            row.put("remark", space.getRemark());
            Lease lease = leaseBySpace.get(space.getSpaceId());
            if (lease != null) {
                LeaseEmployee emp = empMap.get(lease.getEmpId());
                row.put("leaseId", lease.getLeaseId());
                row.put("leaseNo", lease.getLeaseNo());
                row.put("empId", lease.getEmpId());
                row.put("tenantName", emp == null ? "-" : emp.getEmpName());
                row.put("checkInDate", lease.getCheckInDate());
                row.put("leaseYears", year - lease.getCheckInDate().getYear());
            }
            result.add(row);
        }
        return result;
    }

    public List<Space> vacant() {
        return spaceMapper.selectList(new QueryWrapper<Space>()
                .eq("room_status", "01").eq("room_type", "03")
                .orderByAsc("building_id", "room_number"));
    }

    public List<String> buildings() {
        return spaceMapper.selectList(new QueryWrapper<Space>().select("DISTINCT building_id").orderByAsc("building_id"))
                .stream().map(Space::getBuilding).collect(Collectors.toList());
    }

    public Space create(Space space) {
        validate(space, true);
        if (spaceMapper.selectById(space.getSpaceId()) != null) {
            throw new BusinessException("房源编号已存在：" + space.getSpaceId());
        }
        if (space.getStatus() != null && space.getStatus() == 1) {
            throw new BusinessException("新增房源不能直接设为已租，请通过“住房分配”办理");
        }
        if (space.getStatus() == null) {
            space.setStatus(0);
        }
        if (space.getSpaceType() == null) {
            space.setSpaceType(3);
        }
        if (space.getCreateTime() == null) {
            space.setCreateTime(LocalDateTime.now());
        }
        spaceMapper.insert(space);
        return space;
    }

    public Space update(String spaceId, Space payload) {
        Space old = spaceMapper.selectById(spaceId);
        if (old == null) {
            throw new BusinessException("房源不存在：" + spaceId);
        }
        payload.setSpaceId(spaceId);
        validate(payload, false);
        Long active = leaseMapper.selectCount(new QueryWrapper<Lease>()
                .eq("room_id", spaceId).eq("lease_status", "1"));
        if (active > 0 && payload.getStatus() != null && payload.getStatus() != 1) {
            throw new BusinessException("该房源存在在租租约，不能改为空闲或维修状态，请先办理退租");
        }
        spaceMapper.updateById(payload);
        return spaceMapper.selectById(spaceId);
    }

    private void validate(Space space, boolean requireId) {
        if (requireId && !StringUtils.hasText(space.getSpaceId())) {
            throw new BusinessException("请填写房源编号");
        }
        if (!StringUtils.hasText(space.getBuilding()) || !StringUtils.hasText(space.getRoomNo())) {
            throw new BusinessException("请填写楼座与房号");
        }
        if (!StringUtils.hasText(space.getRegion())) {
            throw new BusinessException("请选择所属片区（用于匹配市场指导价）");
        }
        if (space.getArea() == null || space.getArea().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("建筑面积必须大于 0");
        }
        if (space.getFloor() == null) {
            space.setFloor(1);
        }
    }
}
