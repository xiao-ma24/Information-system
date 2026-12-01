package com.ustb.asset.module1_job.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.common.service.OperationLogService;
import com.ustb.asset.module1_job.service.JobService;
import com.ustb.asset.module2_office.entity.SpaceUsage;
import com.ustb.asset.module2_office.mapper.SpaceAreaMapper;
import com.ustb.asset.module2_office.mapper.SpaceUsageMapper;
import com.ustb.asset.module4_venue.entity.Building;
import com.ustb.asset.module4_venue.entity.Room;
import com.ustb.asset.module4_venue.mapper.BuildingMapper;
import com.ustb.asset.module4_venue.mapper.RoomMapper;
import com.ustb.asset.module_person.entity.Employee;
import com.ustb.asset.module_person.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.*;

/**
 * 办公工位服务实现（成员 1）
 * <p>
 * 核心规则（对应设计报告 4.1 / 4.2 / 4.3）：
 * 1. 空间类型必须是工位（room_type = 02）
 * 2. 一个工位同一时刻只能有一条未结束的占用
 * 3. 一个教职工可以占用多个工位（与用房不同）
 * 4. 人员调动时，其名下所有工位自动释放
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobServiceImpl implements JobService {

    /** 工位类型码 */
    private static final String TYPE_WORKSTATION = "02";

    private final RoomMapper roomMapper;
    private final com.ustb.asset.common.org.service.OrgService orgService;
    private final BuildingMapper buildingMapper;
    private final SpaceUsageMapper usageMapper;
    private final EmployeeMapper employeeMapper;
    private final SpaceAreaMapper spaceAreaMapper;
    private final OperationLogService opLog;

    // ========================================================================
    //  查询
    // ========================================================================

    @Override
    public Map<String, Object> pageJobs(String buildingId, String keyword, String status, String orgId,
                                        Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        // 按二级单位过滤：含该学院及其下所有子部门的房间
        if (orgId != null && !orgId.isEmpty()) {
            java.util.List<String> ids = orgService.allOrgIdsUnder(orgId);
            if (!ids.isEmpty()) {
                w.in(Room::getOrgId, ids);
            }
        }
        w.eq(Room::getRoomType, TYPE_WORKSTATION)
         .eq(StringUtils.hasText(buildingId), Room::getBuildingId, buildingId)
         .eq(StringUtils.hasText(status), Room::getRoomStatus, status);
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(Room::getRoomName, keyword)
                        .or().like(Room::getRoomCode, keyword));
        }
        w.orderByAsc(Room::getBuildingId).orderByAsc(Room::getRoomId);

        Page<Room> page = new Page<>(pageNum == null ? 1 : pageNum,
                                     pageSize == null ? 20 : pageSize);
        Page<Room> res = roomMapper.selectPage(page, w);

        Map<String, String> bmap = new HashMap<>();
        for (Building b : buildingMapper.selectList(null)) {
            bmap.put(b.getBuildingId(), b.getBuildingName());
        }

        // 当前占用
        Map<String, Map<String, Object>> occ = new HashMap<>();
        List<String> ids = new ArrayList<>();
        for (Room r : res.getRecords()) {
            ids.add(r.getRoomId());
        }
        if (!ids.isEmpty()) {
            LambdaQueryWrapper<SpaceUsage> uw = new LambdaQueryWrapper<>();
            uw.in(SpaceUsage::getRoomId, ids).isNull(SpaceUsage::getEndDate);
            for (SpaceUsage u : usageMapper.selectList(uw)) {
                Employee e = employeeMapper.selectById(u.getEmpId());
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("usageId", u.getUsageId());
                m.put("empId", u.getEmpId());
                m.put("empName", e != null ? e.getEmpName() : u.getEmpId());
                m.put("empTitle", e != null ? e.getEmployeeTitle() : "-");
                m.put("startDate", u.getStartDate());
                occ.put(u.getRoomId(), m);
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Room r : res.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("roomId", r.getRoomId());
            m.put("roomCode", r.getRoomCode());
            m.put("roomName", r.getRoomName());
            m.put("buildingId", r.getBuildingId());
            m.put("buildingName", bmap.getOrDefault(r.getBuildingId(), r.getBuildingId()));
            m.put("floor", r.getFloor());
            m.put("roomStatus", r.getRoomStatus());

            // 所属办公室（工位专属）
            m.put("parentRoomId", r.getParentRoomId());
            if (StringUtils.hasText(r.getParentRoomId())) {
                Room office = roomMapper.selectById(r.getParentRoomId());
                if (office != null) {
                    m.put("parentRoomName", office.getRoomName());
                    m.put("officeCapacity", office.getCapacity());
                }
            }

            Map<String, Object> o = occ.get(r.getRoomId());
            m.put("occupied", o != null);
            if (o != null) {
                m.putAll(o);
            }
            rows.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", res.getTotal());
        out.put("pageNum", res.getCurrent());
        out.put("pageSize", res.getSize());
        out.put("pages", res.getPages());
        out.put("records", rows);
        return out;
    }

    @Override
    public List<Map<String, Object>> listBuildings() {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.eq(Room::getRoomType, TYPE_WORKSTATION);
        List<Room> all = roomMapper.selectList(w);

        // 已用统计
        LambdaQueryWrapper<SpaceUsage> uw = new LambdaQueryWrapper<>();
        uw.eq(SpaceUsage::getUsageType, 2).isNull(SpaceUsage::getEndDate);
        Set<String> usedIds = new HashSet<>();
        for (SpaceUsage u : usageMapper.selectList(uw)) {
            usedIds.add(u.getRoomId());
        }

        Map<String, int[]> agg = new HashMap<>();   // [总数, 已用]
        for (Room r : all) {
            int[] v = agg.computeIfAbsent(r.getBuildingId(), k -> new int[]{0, 0});
            v[0]++;
            if (usedIds.contains(r.getRoomId())) {
                v[1]++;
            }
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (Building b : buildingMapper.selectList(null)) {
            int[] v = agg.get(b.getBuildingId());
            if (v == null) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("buildingId", b.getBuildingId());
            m.put("buildingName", b.getBuildingName());
            m.put("total", v[0]);
            m.put("used", v[1]);
            m.put("free", v[0] - v[1]);
            out.add(m);
        }
        out.sort((a, b) -> Integer.compare((Integer) b.get("total"), (Integer) a.get("total")));
        return out;
    }

    @Override
    public Map<String, Object> stat() {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.eq(Room::getRoomType, TYPE_WORKSTATION);
        long total = roomMapper.selectCount(w);

        LambdaQueryWrapper<SpaceUsage> uw = new LambdaQueryWrapper<>();
        uw.eq(SpaceUsage::getUsageType, 2).isNull(SpaceUsage::getEndDate);
        List<SpaceUsage> usages = usageMapper.selectList(uw);

        Set<String> usedRooms = new HashSet<>();
        Set<String> people = new HashSet<>();
        for (SpaceUsage u : usages) {
            usedRooms.add(u.getRoomId());
            people.add(u.getEmpId());
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("used", usedRooms.size());
        out.put("free", total - usedRooms.size());
        out.put("usageRate", total == 0 ? 0
                : Math.round(usedRooms.size() * 1000.0 / total) / 10.0);
        out.put("people", people.size());
        out.put("avgPerPerson", people.isEmpty() ? 0
                : Math.round(usedRooms.size() * 10.0 / people.size()) / 10.0);
        return out;
    }

    @Override
    public Map<String, Object> pageUsage(String keyword, String buildingId,
                                         Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
        w.eq(SpaceUsage::getUsageType, 2).isNull(SpaceUsage::getEndDate);
        w.orderByDesc(SpaceUsage::getUsageId);

        Page<SpaceUsage> page = new Page<>(pageNum == null ? 1 : pageNum,
                                           pageSize == null ? 20 : pageSize);
        Page<SpaceUsage> res = usageMapper.selectPage(page, w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (SpaceUsage u : res.getRecords()) {
            Room r = roomMapper.selectById(u.getRoomId());
            Employee e = employeeMapper.selectById(u.getEmpId());

            if (StringUtils.hasText(buildingId)
                    && (r == null || !buildingId.equals(r.getBuildingId()))) {
                continue;
            }
            if (StringUtils.hasText(keyword)) {
                String kw = keyword.trim();
                boolean hit = (r != null && r.getRoomName().contains(kw))
                        || (e != null && e.getEmpName().contains(kw));
                if (!hit) {
                    continue;
                }
            }

            Building b = r != null ? buildingMapper.selectById(r.getBuildingId()) : null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("usageId", u.getUsageId());
            m.put("roomId", u.getRoomId());
            m.put("roomName", r != null ? r.getRoomName() : u.getRoomId());
            m.put("buildingName", b != null ? b.getBuildingName() : "-");
            m.put("empId", u.getEmpId());
            m.put("empName", e != null ? e.getEmpName() : u.getEmpId());
            m.put("empTitle", e != null ? e.getEmployeeTitle() : "-");
            m.put("startDate", u.getStartDate());
            rows.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", res.getTotal());
        out.put("pageNum", res.getCurrent());
        out.put("pageSize", res.getSize());
        out.put("records", rows);
        return out;
    }

    @Override
    public List<Map<String, Object>> listByEmployee(String empId) {
        Employee e = employeeMapper.selectById(empId);
        if (e == null) {
            throw new BusinessException("人员不存在：" + empId);
        }

        LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
        w.eq(SpaceUsage::getEmpId, empId)
         .eq(SpaceUsage::getUsageType, 2)
         .isNull(SpaceUsage::getEndDate);
        List<SpaceUsage> list = usageMapper.selectList(w);

        List<Map<String, Object>> out = new ArrayList<>();
        for (SpaceUsage u : list) {
            Room r = roomMapper.selectById(u.getRoomId());
            Building b = r != null ? buildingMapper.selectById(r.getBuildingId()) : null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("usageId", u.getUsageId());
            m.put("roomId", u.getRoomId());
            m.put("roomName", r != null ? r.getRoomName() : u.getRoomId());
            m.put("buildingName", b != null ? b.getBuildingName() : "-");
            m.put("floor", r != null ? r.getFloor() : null);
            m.put("startDate", u.getStartDate());
            out.add(m);
        }
        return out;
    }

    // ========================================================================
    //  分配与释放
    // ========================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SpaceUsage assign(String roomId, String empId, String startDate) {
        // 1. 校验工位
        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException("工位不存在：" + roomId);
        }
        if (!TYPE_WORKSTATION.equals(room.getRoomType())) {
            throw new BusinessException("该空间不是办公工位，无法分配");
        }

        // 2. 校验人员
        Employee emp = employeeMapper.selectById(empId);
        if (emp == null) {
            throw new BusinessException("人员不存在：" + empId);
        }
        if (!"1".equals(emp.getEmployeeStatus())) {
            throw new BusinessException("该人员已离职或调出，无法分配");
        }

        // 3. 校验部门归属：房间必须属于该人员所在的二级单位
        String orgError = orgService.checkRoomOrg(room.getOrgId(), emp.getOrgId());
        if (orgError != null) {
            throw new BusinessException(orgError);
        }

        // 3. 校验工位是否已被占用
        LambdaQueryWrapper<SpaceUsage> uw = new LambdaQueryWrapper<>();
        uw.eq(SpaceUsage::getRoomId, roomId).isNull(SpaceUsage::getEndDate);
        if (usageMapper.selectCount(uw) > 0) {
            throw new BusinessException("该工位当前已被占用，请先释放");
        }

        // 4. 校验所属办公室的座位容量
        checkOfficeCapacity(room);

        // 4. 写入登记（注意：工位不限制一人多个）
        SpaceUsage u = new SpaceUsage();
        u.setRoomId(roomId);
        u.setEmpId(empId);
        u.setUsageType(2);
        u.setStartDate(LocalDate.parse(startDate));
        u.setEndDate(null);
        u.setUsageStatus("1");
        u.setOperatorId("2026000003");
        usageMapper.insert(u);

        // 5. 更新工位状态
        room.setRoomStatus("02");
        roomMapper.updateById(room);

        opLog.log("2026000003", OperationLogService.OP_ASSIGN, "ast_space_usage",
                u.getUsageId(), "工位分配：" + room.getRoomName() + " -> " + emp.getEmpName());
        log.info("工位分配成功 usageId={} room={} emp={}", u.getUsageId(), roomId, empId);
        return u;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchAssign(List<String> roomIds, String empId, String startDate) {
        if (roomIds == null || roomIds.isEmpty()) {
            throw new BusinessException("请至少选择一个工位");
        }

        int ok = 0;
        List<String> failures = new ArrayList<>();
        for (String rid : roomIds) {
            try {
                assign(rid, empId, startDate);
                ok++;
            } catch (BusinessException e) {
                failures.add(rid + "：" + e.getMessage());
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requested", roomIds.size());
        out.put("success", ok);
        out.put("failed", failures.size());
        out.put("errors", failures);
        log.info("批量工位分配 请求={} 成功={} 失败={}", roomIds.size(), ok, failures.size());
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(Long usageId, String endDate) {
        SpaceUsage u = usageMapper.selectById(usageId);
        if (u == null) {
            throw new BusinessException("占用记录不存在：" + usageId);
        }
        if (u.getEndDate() != null) {
            throw new BusinessException("该工位已释放，无需重复操作");
        }

        u.setEndDate(LocalDate.parse(endDate));
        u.setUsageStatus("2");
        usageMapper.updateById(u);

        // 工位释放后状态回到空闲
        Room r = roomMapper.selectById(u.getRoomId());
        if (r != null) {
            r.setRoomStatus("01");
            roomMapper.updateById(r);
        }
        opLog.log("2026000003", OperationLogService.OP_RELEASE, "ast_space_usage",
                usageId, "工位释放：" + (r != null ? r.getRoomName() : u.getRoomId()));
        log.info("工位释放成功 usageId={} room={}", usageId, u.getRoomId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transfer(Long usageId, String newRoomId, String changeDate) {
        SpaceUsage old = usageMapper.selectById(usageId);
        if (old == null) {
            throw new BusinessException("原工位占用记录不存在：" + usageId);
        }
        if (old.getEndDate() != null) {
            throw new BusinessException("原工位已释放，无法变更");
        }
        if (newRoomId == null || newRoomId.equals(old.getRoomId())) {
            throw new BusinessException("新工位不能与原工位相同");
        }

        Room oldRoom = roomMapper.selectById(old.getRoomId());

        // 1. 先释放原工位
        release(usageId, changeDate);

        // 2. 再占用新工位；失败则整体回滚，原工位保持不变
        SpaceUsage created;
        try {
            created = assign(newRoomId, old.getEmpId(), changeDate);
        } catch (BusinessException e) {
            log.warn("工位变更失败，事务回滚 usageId={} newRoom={}", usageId, newRoomId);
            throw new BusinessException("新工位分配失败，原工位保持不变：" + e.getMessage());
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("empId", old.getEmpId());
        out.put("oldUsageId", usageId);
        out.put("oldRoomId", old.getRoomId());
        out.put("oldRoomName", oldRoom != null ? oldRoom.getRoomName() : old.getRoomId());
        out.put("newUsageId", created.getUsageId());
        out.put("newRoomId", newRoomId);
        out.put("changeDate", changeDate);
        log.info("工位变更成功 emp={} {} -> {}", old.getEmpId(), old.getRoomId(), newRoomId);
        return out;
    }


    /**
     * 校验工位所属办公室的座位容量。
     * <p>
     * 规则：一间办公室的工位数不能超过 capacity（座位上限）。
     * 工位未关联办公室时跳过校验（历史数据兼容）。
     */
    private void checkOfficeCapacity(Room station) {
        String parentId = station.getParentRoomId();
        if (!StringUtils.hasText(parentId)) {
            return;
        }
        Room office = roomMapper.selectById(parentId);
        if (office == null) {
            return;
        }
        Integer cap = office.getCapacity();
        if (cap == null || cap <= 0) {
            return;
        }

        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.eq(Room::getParentRoomId, parentId).eq(Room::getRoomType, TYPE_WORKSTATION);
        long stationCount = roomMapper.selectCount(w);

        if (stationCount > cap) {
            throw new BusinessException(String.format(
                    "办公室「%s」座位上限 %d 个，当前已配置 %d 个工位，无法继续增加",
                    office.getRoomName(), cap, stationCount));
        }
        log.debug("容量校验通过 工位={} 所属办公室={} 上限={} 当前={}",
                station.getRoomName(), office.getRoomName(), cap, stationCount);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> releaseByEmployee(String empId, String changeDate) {
        Employee e = employeeMapper.selectById(empId);
        if (e == null) {
            throw new BusinessException("人员不存在：" + empId);
        }

        LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
        w.eq(SpaceUsage::getEmpId, empId)
         .eq(SpaceUsage::getUsageType, 2)
         .isNull(SpaceUsage::getEndDate);
        List<SpaceUsage> list = usageMapper.selectList(w);

        LocalDate d = LocalDate.parse(changeDate);
        List<String> released = new ArrayList<>();
        for (SpaceUsage u : list) {
            u.setEndDate(d);
            u.setUsageStatus("2");
            usageMapper.updateById(u);

            Room r = roomMapper.selectById(u.getRoomId());
            if (r != null) {
                r.setRoomStatus("01");
                roomMapper.updateById(r);
            }
            if (r != null) {
                released.add(r.getRoomName());
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("empId", empId);
        out.put("empName", e.getEmpName());
        out.put("count", released.size());
        out.put("releasedRooms", released);
        out.put("changeDate", changeDate);
        opLog.log(empId, OperationLogService.OP_RELEASE, "ast_space_usage", null,
                "人员调动自动释放工位 " + released.size() + " 个：" + String.join("、", released));
        log.info("人员调动释放工位 emp={} 释放={} 个", empId, released.size());
        return out;
    }
}