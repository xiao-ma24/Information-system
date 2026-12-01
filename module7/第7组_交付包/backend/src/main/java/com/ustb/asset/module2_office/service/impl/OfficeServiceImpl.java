package com.ustb.asset.module2_office.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.common.service.OperationLogService;
import com.ustb.asset.module2_office.entity.AreaStandard;
import com.ustb.asset.module2_office.entity.OverAreaFee;
import com.ustb.asset.module2_office.entity.SpaceUsage;
import com.ustb.asset.module2_office.mapper.AreaStandardMapper;
import com.ustb.asset.module2_office.mapper.OverAreaFeeMapper;
import com.ustb.asset.module2_office.mapper.SpaceAreaMapper;
import com.ustb.asset.module2_office.mapper.SpaceUsageMapper;
import com.ustb.asset.module2_office.service.OfficeService;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 办公场地服务实现（成员 2）
 * <p>
 * 核心规则对应设计报告 5.1 / 5.2 的 PDL：
 * 1. 用房 room_type='01'，工位 room_type='02'
 * 2. 一个空间同一时刻只能有一条未结束的占用记录
 * 3. 同一人可占用多个工位，但用房原则上只分配一间（本系统不强制，只提示）
 * 4. 超标面积 = max(实际面积 - 应配面积, 0)
 * 5. 应缴金额 = 超标面积 × 单价
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OfficeServiceImpl implements OfficeService {

    /** 用房 */
    private static final String TYPE_ROOM = "01";
    /** 工位 */
    private static final String TYPE_WORKSTATION = "02";

    /** 超标单价：元/平米·年 */
    private static final BigDecimal UNIT_PRICE = new BigDecimal("120.00");

    private final RoomMapper roomMapper;
    private final com.ustb.asset.common.org.service.OrgService orgService;
    private final BuildingMapper buildingMapper;
    private final SpaceUsageMapper usageMapper;
    private final AreaStandardMapper standardMapper;
    private final OverAreaFeeMapper feeMapper;
    private final EmployeeMapper employeeMapper;
    private final SpaceAreaMapper spaceAreaMapper;
    private final OperationLogService opLog;

    // ========================================================================
    //  空间查询
    // ========================================================================

    @Override
    public Map<String, Object> pageSpaces(String roomType, String buildingId, String keyword, String status,
                                          String orgId, Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        // 按二级单位过滤：含该学院及其下所有子部门的房间
        if (orgId != null && !orgId.isEmpty()) {
            java.util.List<String> ids = orgService.allOrgIdsUnder(orgId);
            if (!ids.isEmpty()) {
                w.in(Room::getOrgId, ids);
            }
        }
        if (StringUtils.hasText(roomType)) {
            w.eq(Room::getRoomType, roomType);
        } else {
            w.in(Room::getRoomType, List.of(TYPE_ROOM, TYPE_WORKSTATION));
        }
        w.eq(StringUtils.hasText(buildingId), Room::getBuildingId, buildingId)
         .eq(StringUtils.hasText(status), Room::getRoomStatus, status);
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(Room::getRoomName, keyword)
                        .or().like(Room::getRoomCode, keyword));
        }
        w.orderByAsc(Room::getBuildingId).orderByAsc(Room::getRoomId);

        Page<Room> page = new Page<>(pageNum == null ? 1 : pageNum,
                                     pageSize == null ? 20 : pageSize);
        Page<Room> res = roomMapper.selectPage(page, w);

        // 楼栋名
        Map<String, String> bmap = new HashMap<>();
        for (Building b : buildingMapper.selectList(null)) {
            bmap.put(b.getBuildingId(), b.getBuildingName());
        }

        // 当前占用情况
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
            m.put("roomType", r.getRoomType());
            m.put("typeName", TYPE_ROOM.equals(r.getRoomType()) ? "办公用房" : "办公工位");
            m.put("roomStatus", r.getRoomStatus());
            m.put("statusText", "01".equals(r.getRoomStatus()) ? "空闲" : "占用");

            // 面积从 ast_space 取
            m.put("area", null);
            Map<String, Object> o = occ.get(r.getRoomId());
            m.put("occupied", o != null);
            if (o != null) {
                m.putAll(o);
            }
            rows.add(m);
        }

        // 补面积
        fillArea(rows);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", res.getTotal());
        out.put("pageNum", res.getCurrent());
        out.put("pageSize", res.getSize());
        out.put("pages", res.getPages());
        out.put("records", rows);
        return out;
    }

    /** 从 ast_space 补面积字段 */
    private void fillArea(List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return;
        }
        List<String> ids = new ArrayList<>();
        for (Map<String, Object> m : rows) {
            ids.add((String) m.get("roomId"));
        }
        // 用 Room 查不到面积（面积在 ast_space），这里借助一个轻量查询
        // 为避免新增 Mapper，直接按 roomId 逐条查空间表（数据量小，可接受）
        Map<String, BigDecimal> areaMap = queryAreas(ids);
        for (Map<String, Object> m : rows) {
            m.put("area", areaMap.get(m.get("roomId")));
        }
    }

    private Map<String, BigDecimal> queryAreas(List<String> roomIds) {
        Map<String, BigDecimal> out = new HashMap<>();
        // 通过 ast_space 表查询（复用 RoadMapper 不合适，使用原生 SQL）
        for (String id : roomIds) {
            BigDecimal a = spaceAreaMapper.selectAreaByRoomId(id);
            if (a != null) {
                out.put(id, a);
            }
        }
        return out;
    }

    @Override
    public List<Map<String, Object>> listBuildings() {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.in(Room::getRoomType, List.of(TYPE_ROOM, TYPE_WORKSTATION));
        List<Room> all = roomMapper.selectList(w);

        Map<String, int[]> cnt = new HashMap<>();   // [用房, 工位]
        for (Room r : all) {
            int[] v = cnt.computeIfAbsent(r.getBuildingId(), k -> new int[]{0, 0});
            if (TYPE_ROOM.equals(r.getRoomType())) {
                v[0]++;
            } else {
                v[1]++;
            }
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (Building b : buildingMapper.selectList(null)) {
            int[] v = cnt.get(b.getBuildingId());
            if (v == null) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("buildingId", b.getBuildingId());
            m.put("buildingName", b.getBuildingName());
            m.put("roomCount", v[0]);
            m.put("workstationCount", v[1]);
            out.add(m);
        }
        out.sort((a, b) -> Integer.compare(
                (Integer) b.get("roomCount"), (Integer) a.get("roomCount")));
        return out;
    }

    @Override
    public List<Map<String, Object>> statByType() {
        // 统计基数：aca_room 里的用房与工位
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.in(Room::getRoomType, List.of(TYPE_ROOM, TYPE_WORKSTATION));
        List<Room> all = roomMapper.selectList(w);

        // 占用情况以 ast_space_usage 中「未结束」的记录为准
        Map<String, Integer> typeOfRoom = new HashMap<>();
        for (Room r : all) {
            typeOfRoom.put(r.getRoomId(), TYPE_ROOM.equals(r.getRoomType()) ? 1 : 2);
        }

        LambdaQueryWrapper<SpaceUsage> uw = new LambdaQueryWrapper<>();
        uw.isNull(SpaceUsage::getEndDate)
          .in(SpaceUsage::getUsageType, List.of(1, 2));
        List<SpaceUsage> usages = usageMapper.selectList(uw);

        int rooms = 0, roomUsed = 0, ws = 0, wsUsed = 0;
        for (Room r : all) {
            if (TYPE_ROOM.equals(r.getRoomType())) {
                rooms++;
            } else {
                ws++;
            }
        }
        Set<String> usedRoomIds = new HashSet<>();
        for (SpaceUsage u : usages) {
            if (usedRoomIds.contains(u.getRoomId())) {
                continue;   // 同一空间只算一次
            }
            usedRoomIds.add(u.getRoomId());
            Integer t = typeOfRoom.get(u.getRoomId());
            if (t == null) {
                continue;
            }
            if (t == 1) {
                roomUsed++;
            } else {
                wsUsed++;
            }
        }

        List<Map<String, Object>> out = new ArrayList<>();
        out.add(statItem("办公用房", TYPE_ROOM, rooms, roomUsed));
        out.add(statItem("办公工位", TYPE_WORKSTATION, ws, wsUsed));
        return out;
    }

    private Map<String, Object> statItem(String name, String type, int total, int used) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("typeName", name);
        m.put("total", total);
        m.put("used", used);
        m.put("free", total - used);
        m.put("usageRate", total == 0 ? 0 : Math.round(used * 1000.0 / total) / 10.0);
        return m;
    }

    // ========================================================================
    //  分配管理
    // ========================================================================

    @Override
    public Map<String, Object> pageUsage(Integer usageType, String keyword,
                                         Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
        w.isNull(SpaceUsage::getEndDate);
        if (usageType != null) {
            w.eq(SpaceUsage::getUsageType, usageType);
        }
        w.orderByDesc(SpaceUsage::getUsageId);

        Page<SpaceUsage> page = new Page<>(pageNum == null ? 1 : pageNum,
                                           pageSize == null ? 20 : pageSize);
        Page<SpaceUsage> res = usageMapper.selectPage(page, w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (SpaceUsage u : res.getRecords()) {
            Room r = roomMapper.selectById(u.getRoomId());
            Employee e = employeeMapper.selectById(u.getEmpId());
            if (StringUtils.hasText(keyword)) {
                String kw = keyword.trim();
                boolean hit = (r != null && r.getRoomName().contains(kw))
                        || (e != null && e.getEmpName().contains(kw));
                if (!hit) {
                    continue;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("usageId", u.getUsageId());
            m.put("roomId", u.getRoomId());
            m.put("roomName", r != null ? r.getRoomName() : u.getRoomId());
            m.put("empId", u.getEmpId());
            m.put("empName", e != null ? e.getEmpName() : u.getEmpId());
            m.put("empTitle", e != null ? e.getEmployeeTitle() : "-");
            m.put("usageType", u.getUsageType());
            m.put("usageTypeName", u.getUsageType() == 1 ? "用房分配" : "工位分配");
            m.put("startDate", u.getStartDate());
            m.put("operatorId", u.getOperatorId());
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
    @Transactional(rollbackFor = Exception.class)
    public SpaceUsage assign(String roomId, String empId, Integer usageType, String startDate) {
        // 1. 校验空间
        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException("空间不存在：" + roomId);
        }
        String expectType = usageType == 1 ? TYPE_ROOM : TYPE_WORKSTATION;
        if (!expectType.equals(room.getRoomType())) {
            throw new BusinessException(
                    usageType == 1 ? "该空间不是办公用房" : "该空间不是办公工位");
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

        // 3. 校验空间是否已被占用
        LambdaQueryWrapper<SpaceUsage> uw = new LambdaQueryWrapper<>();
        uw.eq(SpaceUsage::getRoomId, roomId).isNull(SpaceUsage::getEndDate);
        if (usageMapper.selectCount(uw) > 0) {
            throw new BusinessException("该空间当前已被占用，请先释放");
        }

        // 3.1 用房：同一人只能有一间办公室
        if (usageType == 1) {
            LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
            w.eq(SpaceUsage::getEmpId, empId)
             .eq(SpaceUsage::getUsageType, 1)
             .isNull(SpaceUsage::getEndDate);
            SpaceUsage exist = usageMapper.selectOne(w);
            if (exist != null) {
                Room old = roomMapper.selectById(exist.getRoomId());
                throw new BusinessException(String.format(
                        "该人员已占用办公用房「%s」，请先释放或使用变更",
                        old != null ? old.getRoomName() : exist.getRoomId()));
            }
        }

        // 4. 写入登记
        SpaceUsage u = new SpaceUsage();
        u.setRoomId(roomId);
        u.setEmpId(empId);
        u.setUsageType(usageType);
        u.setStartDate(LocalDate.parse(startDate));
        u.setEndDate(null);
        u.setUsageStatus("1");
        u.setOperatorId("2026000003");
        usageMapper.insert(u);

        // 5. 更新空间状态
        room.setRoomStatus("02");
        roomMapper.updateById(room);

        opLog.log("2026000003", OperationLogService.OP_ASSIGN, "ast_space_usage",
                u.getUsageId(), "用房分配：" + room.getRoomName() + " -> " + emp.getEmpName());
        log.info("分配成功 usageId={} room={} emp={} type={}",
                u.getUsageId(), roomId, empId, usageType);
        return u;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(Long usageId, String endDate) {
        SpaceUsage u = usageMapper.selectById(usageId);
        if (u == null) {
            throw new BusinessException("占用记录不存在：" + usageId);
        }
        if (u.getEndDate() != null) {
            throw new BusinessException("该记录已释放，无需重复操作");
        }

        u.setEndDate(LocalDate.parse(endDate));
        u.setUsageStatus("2");
        usageMapper.updateById(u);

        // 若该空间再无有效占用，状态回到空闲
        LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
        w.eq(SpaceUsage::getRoomId, u.getRoomId()).isNull(SpaceUsage::getEndDate);
        if (usageMapper.selectCount(w) == 0) {
            Room r = roomMapper.selectById(u.getRoomId());
            if (r != null) {
                r.setRoomStatus("01");
                roomMapper.updateById(r);
            }
        }
        log.info("释放成功 usageId={} room={}", usageId, u.getRoomId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transfer(Long usageId, String newRoomId, String changeDate) {
        SpaceUsage old = usageMapper.selectById(usageId);
        if (old == null) {
            throw new BusinessException("原占用记录不存在：" + usageId);
        }
        if (old.getEndDate() != null) {
            throw new BusinessException("原记录已释放，无法变更");
        }

        // 先释放原空间
        release(usageId, changeDate);

        // 再占用新空间（失败则整体回滚）
        SpaceUsage created = assign(newRoomId, old.getEmpId(), old.getUsageType(), changeDate);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("oldUsageId", usageId);
        out.put("newUsageId", created.getUsageId());
        out.put("empId", old.getEmpId());
        out.put("newRoomId", newRoomId);
        out.put("changeDate", changeDate);
        return out;
    }

    // ========================================================================
    //  面积标准
    // ========================================================================

    @Override
    public List<AreaStandard> listStandards() {
        LambdaQueryWrapper<AreaStandard> w = new LambdaQueryWrapper<>();
        w.orderByDesc(AreaStandard::getRequiredArea);
        return standardMapper.selectList(w);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveStandard(String title, BigDecimal requiredArea, String validFrom, String remark) {
        if (!StringUtils.hasText(title)) {
            throw new BusinessException("职称不能为空");
        }
        if (requiredArea == null || requiredArea.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("应配面积必须大于 0");
        }

        LambdaQueryWrapper<AreaStandard> w = new LambdaQueryWrapper<>();
        w.eq(AreaStandard::getStandardTitle, title);
        AreaStandard exist = standardMapper.selectOne(w);

        if (exist != null) {
            exist.setRequiredArea(requiredArea);
            exist.setValidFrom(LocalDate.parse(validFrom));
            exist.setRemark(remark);
            standardMapper.updateById(exist);
        } else {
            AreaStandard s = new AreaStandard();
            s.setStandardTitle(title);
            s.setRequiredArea(requiredArea);
            s.setValidFrom(LocalDate.parse(validFrom));
            s.setRemark(remark);
            standardMapper.insert(s);
        }
        log.info("面积标准已保存 title={} area={}", title, requiredArea);
    }

    // ========================================================================
    //  超标计费
    // ========================================================================

    @Override
    public Map<String, Object> pageFees(String keyword, String payStatus, Integer feeYear,
                                        Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<OverAreaFee> w = new LambdaQueryWrapper<>();
        w.eq(StringUtils.hasText(payStatus), OverAreaFee::getPayStatus, payStatus)
         .eq(feeYear != null, OverAreaFee::getFeeYear, feeYear)
         .orderByDesc(OverAreaFee::getAmount);

        Page<OverAreaFee> page = new Page<>(pageNum == null ? 1 : pageNum,
                                            pageSize == null ? 20 : pageSize);
        Page<OverAreaFee> res = feeMapper.selectPage(page, w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (OverAreaFee f : res.getRecords()) {
            Employee e = employeeMapper.selectById(f.getEmpId());
            SpaceUsage u = usageMapper.selectById(f.getUsageId());
            Room r = u != null ? roomMapper.selectById(u.getRoomId()) : null;

            if (StringUtils.hasText(keyword)) {
                String kw = keyword.trim();
                boolean hit = (e != null && e.getEmpName().contains(kw))
                        || (r != null && r.getRoomName().contains(kw));
                if (!hit) {
                    continue;
                }
            }

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("feeId", f.getFeeId());
            m.put("usageId", f.getUsageId());
            m.put("empId", f.getEmpId());
            m.put("empName", e != null ? e.getEmpName() : f.getEmpId());
            m.put("roomName", r != null ? r.getRoomName() : "-");
            m.put("titleAtTime", f.getTitleAtTime());
            m.put("actualArea", f.getActualArea());
            m.put("requiredArea", f.getRequiredArea());
            m.put("excessArea", f.getExcessArea());
            m.put("unitPrice", f.getUnitPrice());
            m.put("amount", f.getAmount());
            m.put("feeYear", f.getFeeYear());
            m.put("payStatus", f.getPayStatus());
            m.put("payStatusText", "1".equals(f.getPayStatus()) ? "已缴" : "未缴");
            m.put("locked", f.getLocked());
            m.put("lockedText", "1".equals(f.getLocked()) ? "已锁定" : "可重算");
            m.put("payTime", f.getPayTime());
            m.put("standardId", f.getStandardId());

            // 标准版本生效日期，便于审计追溯
            if (f.getStandardId() != null) {
                AreaStandard std = standardMapper.selectById(f.getStandardId());
                if (std != null) {
                    m.put("standardValidFrom", std.getValidFrom());
                    m.put("standardVersion", std.getValidFrom().getYear() + " 版");
                }
            }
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
    @Transactional(rollbackFor = Exception.class)
    public OverAreaFee calcFee(Long usageId, Integer year) {
        SpaceUsage u = usageMapper.selectById(usageId);
        if (u == null) {
            throw new BusinessException("占用记录不存在：" + usageId);
        }
        if (u.getUsageType() != 1) {
            throw new BusinessException("只有办公用房才计算超标面积");
        }
        if (u.getEndDate() != null) {
            throw new BusinessException("该占用已结束，不参与计费");
        }

        Room room = roomMapper.selectById(u.getRoomId());
        Employee emp = employeeMapper.selectById(u.getEmpId());
        if (room == null || emp == null) {
            throw new BusinessException("空间或人员数据缺失");
        }

        BigDecimal actual = spaceAreaMapper.selectAreaByRoomId(room.getRoomId());
        if (actual == null) {
            throw new BusinessException("该空间未登记建筑面积，无法计费");
        }

        // ---- 按「该年度」匹配面积标准版本 ----
        // 取 valid_from <= 该年度12月31日 的最新一版：
        // 2025 年度用 2023 版标准，2026 年度用 2026 版标准，
        // 政策调整不会倒推修改历史账单。
        LocalDate yearEnd = LocalDate.of(year, 12, 31);
        LambdaQueryWrapper<AreaStandard> sw = new LambdaQueryWrapper<>();
        sw.eq(AreaStandard::getStandardTitle, emp.getEmployeeTitle())
          .le(AreaStandard::getValidFrom, yearEnd)
          .orderByDesc(AreaStandard::getValidFrom)
          .last("LIMIT 1");
        AreaStandard std = standardMapper.selectOne(sw);
        if (std == null) {
            throw new BusinessException(String.format(
                    "职称「%s」在 %d 年度没有适用的面积标准，请联系管理员",
                    emp.getEmployeeTitle(), year));
        }

        BigDecimal required = std.getRequiredArea();
        BigDecimal excess = actual.subtract(required);
        if (excess.compareTo(BigDecimal.ZERO) < 0) {
            excess = BigDecimal.ZERO;
        }

        // 已存在则更新
        LambdaQueryWrapper<OverAreaFee> fw = new LambdaQueryWrapper<>();
        fw.eq(OverAreaFee::getUsageId, usageId).eq(OverAreaFee::getFeeYear, year);
        OverAreaFee exist = feeMapper.selectOne(fw);

        // 已缴账单锁定，不允许重算（财务红线）
        if (exist != null && "1".equals(exist.getLocked())) {
            throw new BusinessException(String.format(
                    "%d 年度账单已缴清并锁定，不能重新计算。如确需调整请走财务冲正流程", year));
        }

        OverAreaFee f = exist != null ? exist : new OverAreaFee();
        f.setUsageId(usageId);
        f.setEmpId(u.getEmpId());
        f.setTitleAtTime(emp.getEmployeeTitle());
        f.setStandardId(std.getStdId());
        f.setActualArea(actual);
        f.setRequiredArea(required);
        f.setExcessArea(excess);
        f.setUnitPrice(UNIT_PRICE);
        f.setAmount(excess.multiply(UNIT_PRICE).setScale(2, RoundingMode.HALF_UP));
        f.setFeeYear(year);
        if (exist == null) {
            f.setPayStatus("0");
            f.setLocked("0");
            feeMapper.insert(f);
        } else {
            feeMapper.updateById(f);
        }
        log.info("计费完成 usageId={} year={} 标准版本={}({}起{}) 超标={} 金额={}",
                usageId, year, std.getStdId(), std.getValidFrom(),
                required, excess, f.getAmount());
        return f;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchCalcFee(Integer year) {
        LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
        w.eq(SpaceUsage::getUsageType, 1).isNull(SpaceUsage::getEndDate);
        List<SpaceUsage> list = usageMapper.selectList(w);

        int ok = 0, exempt = 0, locked = 0, failed = 0;
        List<String> errors = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (SpaceUsage u : list) {
            // 先跳过已锁定的账单（已缴，不能改）
            LambdaQueryWrapper<OverAreaFee> lw = new LambdaQueryWrapper<>();
            lw.eq(OverAreaFee::getUsageId, u.getUsageId())
              .eq(OverAreaFee::getFeeYear, year)
              .eq(OverAreaFee::getLocked, "1");
            if (feeMapper.selectCount(lw) > 0) {
                locked++;
                continue;
            }

            try {
                OverAreaFee f = calcFee(u.getUsageId(), year);
                if (f.getExcessArea().compareTo(BigDecimal.ZERO) > 0) {
                    ok++;
                    total = total.add(f.getAmount());
                } else {
                    exempt++;   // 未超标
                }
            } catch (BusinessException e) {
                failed++;
                if (errors.size() < 5) {
                    errors.add(e.getMessage());
                }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("year", year);
        out.put("total", list.size());
        out.put("generated", ok);
        out.put("exempt", exempt);
        out.put("lockedSkipped", locked);
        out.put("failed", failed);
        out.put("totalAmount", total);
        out.put("errors", errors);
        log.info("批量计费完成 year={} 生成={} 未超标={} 已锁定跳过={} 失败={}",
                year, ok, exempt, locked, failed);
        return out;
    }

    @Override
    public void payFee(Long feeId) {
        OverAreaFee f = feeMapper.selectById(feeId);
        if (f == null) {
            throw new BusinessException("计费单不存在：" + feeId);
        }
        if ("1".equals(f.getPayStatus())) {
            throw new BusinessException("该计费单已缴清，无需重复登记");
        }
        f.setPayStatus("1");
        f.setLocked("1");                       // 缴清即锁定，后续不允许重算
        f.setPayTime(LocalDateTime.now());
        feeMapper.updateById(f);
        opLog.log("2026000003", OperationLogService.OP_PAY, "ast_over_area_fee",
                feeId, "缴费登记：" + f.getAmount() + " 元，账单已锁定");
        log.info("缴费登记成功 feeId={} amount={} 已锁定", feeId, f.getAmount());
    }

    @Override
    public List<Map<String, Object>> statFee() {
        List<OverAreaFee> all = feeMapper.selectList(null);
        Map<String, Object[]> agg = new LinkedHashMap<>();   // title -> [count, amount, area]
        for (OverAreaFee f : all) {
            Object[] v = agg.computeIfAbsent(f.getTitleAtTime(),
                    k -> new Object[]{0, BigDecimal.ZERO, BigDecimal.ZERO});
            v[0] = (Integer) v[0] + 1;
            v[1] = ((BigDecimal) v[1]).add(f.getAmount());
            v[2] = ((BigDecimal) v[2]).add(f.getExcessArea());
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, Object[]> e : agg.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("title", e.getKey());
            m.put("count", e.getValue()[0]);
            m.put("excessArea", e.getValue()[2]);
            m.put("amount", e.getValue()[1]);
            out.add(m);
        }
        out.sort((a, b) -> ((BigDecimal) b.get("amount")).compareTo((BigDecimal) a.get("amount")));
        return out;
    }

    @Override
    public BigDecimal getUnitPrice() {
        return UNIT_PRICE;
    }
}