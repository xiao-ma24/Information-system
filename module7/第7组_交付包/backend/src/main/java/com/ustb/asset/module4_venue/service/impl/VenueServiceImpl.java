package com.ustb.asset.module4_venue.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.common.service.OperationLogService;
import com.ustb.asset.module4_venue.dto.BorrowQuery;
import com.ustb.asset.module4_venue.dto.BorrowRequest;
import com.ustb.asset.module4_venue.entity.Asset;
import com.ustb.asset.module4_venue.entity.Borrow;
import com.ustb.asset.module4_venue.entity.PlaceDevice;
import com.ustb.asset.module4_venue.entity.Room;
import com.ustb.asset.module4_venue.entity.Building;
import com.ustb.asset.module4_venue.mapper.AssetMapper;
import com.ustb.asset.module4_venue.mapper.BuildingMapper;
import com.ustb.asset.module4_venue.mapper.BorrowMapper;
import com.ustb.asset.module4_venue.mapper.PlaceDeviceMapper;
import com.ustb.asset.module4_venue.mapper.RoomMapper;
import com.ustb.asset.module4_venue.service.VenueService;
import com.ustb.asset.module_person.entity.Employee;
import com.ustb.asset.module_person.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教学场地服务实现
 * <p>
 * 核心业务规则（对应设计报告 7.1 的 PDL）：
 * 1. 场地类型必须是 04 教学场地
 * 2. 使用人数不得超过场地容量
 * 3. 同一场地同一日期，时段不得重叠（半开区间比较，首尾相接不算冲突）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VenueServiceImpl implements VenueService {

    /** 场地类型：教学场地 */
    private static final String ROOM_TYPE_VENUE = "04";

    /** 教室子类型码表（顺序即展示顺序） */
    private static final java.util.List<String> SUBTYPE_ORDER = java.util.List.of(
            "0401", "0402", "0403", "0404", "0405", "0406", "0407", "0408");

    /** 实验室专业类别码表 */
    private static final java.util.List<String> LAB_ORDER = java.util.List.of(
            "0501", "0502", "0503", "0504", "0505", "0506", "0507", "0508", "0509");

    private static final java.util.Map<String, String> LAB_NAME = java.util.Map.of(
            "0501", "化学实验室",
            "0502", "物理实验室",
            "0503", "金工实习车间",
            "0504", "电子电工实验室",
            "0505", "材料实验室",
            "0506", "计算机实验室",
            "0507", "生物实验室",
            "0508", "力学实验室",
            "0509", "热工实验室");

    /** 子类型码 → 中文名 */
    private static final java.util.Map<String, String> SUBTYPE_NAME = java.util.Map.of(
            "0401", "普通教室",
            "0402", "阶梯教室",
            "0403", "研讨室",
            "0404", "微机室",
            "0405", "实验室",
            "0406", "语音室",
            "0407", "画室",
            "0408", "多功能厅");

    private final RoomMapper roomMapper;
    private final com.ustb.asset.common.org.service.OrgService orgService;
    private final BorrowMapper borrowMapper;
    private final PlaceDeviceMapper placeDeviceMapper;
    private final AssetMapper assetMapper;
    private final EmployeeMapper employeeMapper;
    private final BuildingMapper buildingMapper;
    private final OperationLogService opLog;

    @Override
    public List<Room> listVenues() {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.eq(Room::getRoomType, ROOM_TYPE_VENUE)
         .orderByAsc(Room::getRoomSubtype)
         .orderByAsc(Room::getRoomId);
        return roomMapper.selectList(w);
    }

    @Override
    public List<Room> listVenuesBySubtype(String subtype, String orgId) {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.eq(Room::getRoomType, ROOM_TYPE_VENUE)
         .eq(StringUtils.hasText(subtype), Room::getRoomSubtype, subtype);
        // 按二级单位筛选，含下属子部门
        if (StringUtils.hasText(orgId)) {
            java.util.List<String> ids = orgService.allOrgIdsUnder(orgId);
            if (!ids.isEmpty()) {
                w.in(Room::getOrgId, ids);
            }
        }
        w.orderByAsc(Room::getRoomSubtype).orderByAsc(Room::getRoomId);
        return roomMapper.selectList(w);
    }

    @Override
    public Map<String, Object> pageVenues(String subtype, String buildingId, String keyword,
                                          String labCategory, Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.eq(Room::getRoomType, ROOM_TYPE_VENUE)
         .eq(StringUtils.hasText(subtype), Room::getRoomSubtype, subtype)
         .eq(StringUtils.hasText(buildingId), Room::getBuildingId, buildingId)
         .eq(StringUtils.hasText(labCategory), Room::getLabCategory, labCategory);
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(Room::getRoomName, keyword)
                        .or().like(Room::getRoomCode, keyword)
                        .or().like(Room::getRoomNumber, keyword));
        }
        w.orderByAsc(Room::getBuildingId)
         .orderByAsc(Room::getRoomId);

        Page<Room> page = new Page<>(pageNum == null ? 1 : pageNum,
                                     pageSize == null ? 24 : pageSize);
        Page<Room> result = roomMapper.selectPage(page, w);

        // 楼栋名映射，避免前端二次查询
        Map<String, String> bmap = new java.util.HashMap<>();
        for (Building b : buildingMapper.selectList(null)) {
            bmap.put(b.getBuildingId(), b.getBuildingName());
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Room r : result.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("roomId", r.getRoomId());
            m.put("roomCode", r.getRoomCode());
            m.put("roomName", r.getRoomName());
            m.put("roomNumber", r.getRoomNumber());
            m.put("buildingId", r.getBuildingId());
            m.put("buildingName", bmap.getOrDefault(r.getBuildingId(), r.getBuildingId()));
            m.put("floor", r.getFloor());
            m.put("capacity", r.getCapacity());
            m.put("computerNum", r.getComputerNum());
            m.put("equipDesc", r.getEquipDesc());
            m.put("roomType", r.getRoomType());
            m.put("roomSubtype", r.getRoomSubtype());
            m.put("subtypeName", SUBTYPE_NAME.getOrDefault(r.getRoomSubtype(), "未分类"));
            m.put("labCategory", r.getLabCategory());
            m.put("labCategoryName", r.getLabCategory() == null ? null
                    : LAB_NAME.getOrDefault(r.getLabCategory(), "未分类"));
            m.put("roomStatus", r.getRoomStatus());
            rows.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", result.getTotal());
        out.put("pageNum", result.getCurrent());
        out.put("pageSize", result.getSize());
        out.put("pages", result.getPages());
        out.put("records", rows);
        return out;
    }

    @Override
    public List<Map<String, Object>> listBuildings() {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.eq(Room::getRoomType, ROOM_TYPE_VENUE);
        List<Room> all = roomMapper.selectList(w);

        Map<String, Integer> cnt = new java.util.HashMap<>();
        for (Room r : all) {
            cnt.merge(r.getBuildingId(), 1, Integer::sum);
        }

        LambdaQueryWrapper<Building> wb = new LambdaQueryWrapper<>();
        wb.orderByAsc(Building::getBuildingId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Building b : buildingMapper.selectList(wb)) {
            Integer c = cnt.get(b.getBuildingId());
            if (c == null || c == 0) {
                continue;   // 没有场地的楼栋不展示
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("buildingId", b.getBuildingId());
            m.put("buildingName", b.getBuildingName());
            m.put("count", c);
            out.add(m);
        }
        // 按场地数降序
        out.sort((a, b) -> Integer.compare((Integer) b.get("count"), (Integer) a.get("count")));
        return out;
    }

    @Override
    public List<Map<String, Object>> statLabCategory() {
        LambdaQueryWrapper<Room> w = new LambdaQueryWrapper<>();
        w.eq(Room::getRoomType, ROOM_TYPE_VENUE)
         .eq(Room::getRoomSubtype, "0405");
        List<Room> labs = roomMapper.selectList(w);

        java.util.LinkedHashMap<String, int[]> stat = new java.util.LinkedHashMap<>();
        for (String code : LAB_ORDER) {
            stat.put(code, new int[]{0, 0});
        }
        for (Room r : labs) {
            String code = r.getLabCategory();
            if (code == null) {
                continue;
            }
            int[] v = stat.computeIfAbsent(code, k -> new int[]{0, 0});
            v[0]++;
            v[1] += r.getCapacity() != null ? r.getCapacity() : 0;
        }

        List<Map<String, Object>> out = new ArrayList<>();
        stat.forEach((code, v) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("category", code);
            m.put("categoryName", LAB_NAME.getOrDefault(code, code));
            m.put("count", v[0]);
            m.put("totalCapacity", v[1]);
            out.add(m);
        });
        return out;
    }

    @Override
    public List<Map<String, Object>> statBySubtype() {
        List<Room> all = listVenues();
        // 按子类型分组，保留固定顺序，便于前端渲染
        java.util.LinkedHashMap<String, int[]> stat = new java.util.LinkedHashMap<>();
        for (String code : SUBTYPE_ORDER) {
            stat.put(code, new int[]{0, 0});
        }
        for (Room r : all) {
            String code = r.getRoomSubtype();
            if (code == null) {
                continue;
            }
            int[] v = stat.computeIfAbsent(code, k -> new int[]{0, 0});
            v[0]++;
            v[1] += r.getCapacity() != null ? r.getCapacity() : 0;
        }

        List<Map<String, Object>> out = new ArrayList<>();
        stat.forEach((code, v) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("subtype", code);
            m.put("subtypeName", SUBTYPE_NAME.getOrDefault(code, code));
            m.put("count", v[0]);
            m.put("totalCapacity", v[1]);
            out.add(m);
        });
        return out;
    }

    @Override
    public List<Borrow> listOccupied(String roomId, LocalDate date) {
        LambdaQueryWrapper<Borrow> w = new LambdaQueryWrapper<>();
        w.eq(Borrow::getRoomId, roomId)
         .eq(Borrow::getBorrowDate, date)
         .eq(Borrow::getAuditStatus, "1")
         .orderByAsc(Borrow::getTimeStart);
        return borrowMapper.selectList(w);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Borrow apply(BorrowRequest req) {
        // ---- 1. 校验场地存在且为教学场地 ----
        Room room = roomMapper.selectById(req.getRoomId());
        if (room == null) {
            throw new BusinessException("场地不存在：" + req.getRoomId());
        }
        if (!ROOM_TYPE_VENUE.equals(room.getRoomType())) {
            throw new BusinessException("该空间不是教学场地，无法借用");
        }
        // 场地状态：01空闲 02占用 03维修中 04停用
        if ("03".equals(room.getRoomStatus())) {
            throw new BusinessException("该场地正在维修，暂不可借用");
        }
        if ("04".equals(room.getRoomStatus())) {
            throw new BusinessException("该场地已停用，暂不可借用");
        }

        // ---- 2. 校验申请人存在 ----
        Employee emp = employeeMapper.selectById(req.getEmpId());
        if (emp == null) {
            throw new BusinessException("申请人不存在：" + req.getEmpId());
        }
        if (!"1".equals(emp.getEmployeeStatus())) {
            throw new BusinessException("申请人已离职或调出，不可申请");
        }

        // ---- 3. 校验时段合法 ----
        if (!req.getTimeEnd().isAfter(req.getTimeStart())) {
            throw new BusinessException("结束时间必须晚于开始时间");
        }

        // ---- 4. 校验容量 ----
        Integer capacity = room.getCapacity();
        if (capacity != null && req.getPersonNum() > capacity) {
            throw new BusinessException(
                    String.format("申请使用人数 %d 超过场地容量 %d 人", req.getPersonNum(), capacity));
        }

        // ---- 5. 校验时段冲突（与已通过的记录比较）----
        Borrow conflict = findConflict(req.getRoomId(), req.getBorrowDate(),
                req.getTimeStart(), req.getTimeEnd(), null);
        if (conflict != null) {
            throw new BusinessException(String.format(
                    "该时段已被占用（%s - %s），请选择其他时段",
                    conflict.getTimeStart(), conflict.getTimeEnd()));
        }

        // ---- 6. 写入申请 ----
        Borrow b = new Borrow();
        b.setRoomId(req.getRoomId());
        b.setEmpId(req.getEmpId());
        b.setBorrowDate(req.getBorrowDate());
        b.setTimeStart(req.getTimeStart());
        b.setTimeEnd(req.getTimeEnd());
        b.setPersonNum(req.getPersonNum());
        b.setPurpose(req.getPurpose());
        b.setAuditStatus("0");
        borrowMapper.insert(b);

        opLog.log(req.getEmpId(), OperationLogService.OP_INSERT, "ast_borrow",
                b.getBorrowId(), "提交场地借用：" + room.getRoomName()
                + " " + req.getBorrowDate() + " " + req.getTimeStart() + "-" + req.getTimeEnd());
        log.info("场地借用申请提交成功 borrowId={} roomId={} date={} {}~{}",
                b.getBorrowId(), b.getRoomId(), b.getBorrowDate(),
                b.getTimeStart(), b.getTimeEnd());
        return b;
    }

    @Override
    public Map<String, Object> pageBorrow(BorrowQuery q) {
        LambdaQueryWrapper<Borrow> w = new LambdaQueryWrapper<>();
        w.eq(StringUtils.hasText(q.getRoomId()), Borrow::getRoomId, q.getRoomId())
         .eq(StringUtils.hasText(q.getEmpId()), Borrow::getEmpId, q.getEmpId())
         .eq(StringUtils.hasText(q.getAuditStatus()), Borrow::getAuditStatus, q.getAuditStatus())
         .orderByDesc(Borrow::getBorrowDate)
         .orderByDesc(Borrow::getBorrowId);
        if (StringUtils.hasText(q.getBorrowDate())) {
            w.eq(Borrow::getBorrowDate, LocalDate.parse(q.getBorrowDate()));
        }

        Page<Borrow> page = new Page<>(q.getPageNum(), q.getPageSize());
        Page<Borrow> result = borrowMapper.selectPage(page, w);

        // 补充场地名与申请人姓名，避免前端二次查询
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Borrow b : result.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("borrowId", b.getBorrowId());
            m.put("roomId", b.getRoomId());
            m.put("roomName", nameOfRoom(b.getRoomId()));
            m.put("empId", b.getEmpId());
            m.put("empName", nameOfEmp(b.getEmpId()));
            m.put("borrowDate", b.getBorrowDate());
            m.put("timeStart", b.getTimeStart());
            m.put("timeEnd", b.getTimeEnd());
            m.put("personNum", b.getPersonNum());
            m.put("purpose", b.getPurpose());
            m.put("auditStatus", b.getAuditStatus());
            m.put("auditStatusText", auditText(b.getAuditStatus()));
            m.put("rejectReason", b.getRejectReason());
            m.put("auditorId", b.getAuditorId());
            rows.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", result.getTotal());
        out.put("pageNum", result.getCurrent());
        out.put("pageSize", result.getSize());
        out.put("records", rows);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, noRollbackFor = BusinessException.class)
    public void audit(Long borrowId, String result, String auditorId, String reason) {
        com.ustb.asset.common.auth.Permission.checkManager();   // 仅管理人员可审核借用申请
        Borrow b = borrowMapper.selectById(borrowId);
        if (b == null) {
            throw new BusinessException("借用申请不存在：" + borrowId);
        }
        if (!"0".equals(b.getAuditStatus())) {
            throw new BusinessException("该申请已审核过，不可重复审核");
        }

        if ("1".equals(result)) {
            // 二次冲突校验：提交到审核之间可能已被他人占用
            Borrow conflict = findConflict(b.getRoomId(), b.getBorrowDate(),
                    b.getTimeStart(), b.getTimeEnd(), b.getBorrowId());
            if (conflict != null) {
                // 先把本条置为退回并提交，再向外抛错，避免整体回滚丢失状态
                b.setAuditStatus("2");
                b.setRejectReason(String.format("审核时该时段已被他人占用（%s - %s）",
                        conflict.getTimeStart(), conflict.getTimeEnd()));
                b.setAuditorId(auditorId);
                borrowMapper.updateById(b);
                log.warn("借用审核二次校验未通过，已退回 borrowId={}", borrowId);
                throw new BusinessException(String.format(
                        "此时段已被他人占用（%s - %s），申请已自动退回",
                        conflict.getTimeStart(), conflict.getTimeEnd()));
            }
            b.setAuditStatus("1");
            b.setRejectReason(null);
        } else {
            b.setAuditStatus("2");
            b.setRejectReason(reason);
        }
        b.setAuditorId(auditorId);
        borrowMapper.updateById(b);

        opLog.log(auditorId, OperationLogService.OP_AUDIT, "ast_borrow",
                borrowId, "借用审核：" + ("1".equals(result) ? "通过" : "退回"));
        log.info("借用审核完成 borrowId={} result={} auditor={}", borrowId, result, auditorId);
    }

    @Override
    public void cancel(Long borrowId) {
        Borrow b = borrowMapper.selectById(borrowId);
        if (b == null) {
            throw new BusinessException("借用申请不存在：" + borrowId);
        }
        if (!"0".equals(b.getAuditStatus())) {
            throw new BusinessException("只有待审状态的申请可以撤销");
        }
        borrowMapper.deleteById(borrowId);
        log.info("借用申请已撤销 borrowId={}", borrowId);
    }

    @Override
    public List<Map<String, Object>> listAssets(String keyword) {
        LambdaQueryWrapper<Asset> w = new LambdaQueryWrapper<>();
        w.eq(Asset::getAssetStatus, "1");   // 只要在用的资产
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(Asset::getAssetName, keyword)
                        .or().like(Asset::getAssetNo, keyword));
        }
        w.orderByAsc(Asset::getAssetId);

        List<Map<String, Object>> out = new ArrayList<>();
        for (Asset a : assetMapper.selectList(w)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("assetId", a.getAssetId());
            m.put("assetNo", a.getAssetNo());
            m.put("assetName", a.getAssetName());
            m.put("spec", a.getSpec());
            m.put("unit", a.getUnit());
            m.put("roomId", a.getRoomId());
            out.add(m);
        }
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveDevice(String roomId, String assetId, Integer quantity) {
        // ---- 1. 校验场地 ----
        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException("场地不存在：" + roomId);
        }
        if (!ROOM_TYPE_VENUE.equals(room.getRoomType())) {
            throw new BusinessException("该空间不是教学场地，无法关联设备");
        }

        // ---- 2. 校验资产 ----
        Asset asset = assetMapper.selectById(assetId);
        if (asset == null) {
            throw new BusinessException("资产不存在，请先在资产台账登记：" + assetId);
        }
        if (!"1".equals(asset.getAssetStatus())) {
            throw new BusinessException("该资产状态不是「在用」，无法关联");
        }

        // ---- 3. 校验数量 ----
        if (quantity == null || quantity <= 0) {
            throw new BusinessException("数量必须大于 0");
        }

        // ---- 4. 已存在则更新，否则新增 ----
        LambdaQueryWrapper<PlaceDevice> w = new LambdaQueryWrapper<>();
        w.eq(PlaceDevice::getRoomId, roomId)
         .eq(PlaceDevice::getAssetId, assetId)
         .eq(PlaceDevice::getRelStatus, "1");
        PlaceDevice exist = placeDeviceMapper.selectOne(w);

        if (exist != null) {
            exist.setQuantity(quantity);
            placeDeviceMapper.updateById(exist);
            log.info("设备关联已更新 roomId={} assetId={} quantity={}", roomId, assetId, quantity);
        } else {
            PlaceDevice pd = new PlaceDevice();
            pd.setRoomId(roomId);
            pd.setAssetId(assetId);
            pd.setQuantity(quantity);
            pd.setRelStatus("1");
            placeDeviceMapper.insert(pd);
            log.info("设备关联已新增 roomId={} assetId={} quantity={}", roomId, assetId, quantity);
        }
    }

    @Override
    public void removeDevice(Long relId) {
        PlaceDevice pd = placeDeviceMapper.selectById(relId);
        if (pd == null) {
            throw new BusinessException("设备关联记录不存在：" + relId);
        }
        if (!"1".equals(pd.getRelStatus())) {
            throw new BusinessException("该关联已撤除，无需重复操作");
        }
        // 逻辑删除：保留历史记录，置为撤除状态
        pd.setRelStatus("0");
        placeDeviceMapper.updateById(pd);
        log.info("设备关联已撤除 relId={} roomId={} assetId={}",
                relId, pd.getRoomId(), pd.getAssetId());
    }

    @Override
    public List<Map<String, Object>> listDevices(String roomId) {
        LambdaQueryWrapper<PlaceDevice> w = new LambdaQueryWrapper<>();
        w.eq(PlaceDevice::getRoomId, roomId)
         .eq(PlaceDevice::getRelStatus, "1");
        List<PlaceDevice> list = placeDeviceMapper.selectList(w);

        List<Map<String, Object>> out = new ArrayList<>();
        for (PlaceDevice pd : list) {
            Asset a = assetMapper.selectById(pd.getAssetId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("relId", pd.getRelId());
            m.put("assetId", pd.getAssetId());
            m.put("assetNo", a != null ? a.getAssetNo() : "-");
            m.put("assetName", a != null ? a.getAssetName() : "（资产已删除）");
            m.put("spec", a != null ? a.getSpec() : null);
            m.put("quantity", pd.getQuantity());
            out.add(m);
        }
        return out;
    }

    // ========================================================================
    //  内部工具
    // ========================================================================

    /**
     * 查找时段冲突的记录。
     * <p>
     * 判断条件：已有时段的开始 &lt; 本次结束 且 已有时段的结束 &gt; 本次开始。
     * 这是半开区间比较，所以「10:00-12:00」和「12:00-14:00」不会误判为冲突。
     *
     * @param excludeId 需要排除的借用单号（审核时排除自己）
     */
    private Borrow findConflict(String roomId, LocalDate date,
                                LocalTime start, LocalTime end, Long excludeId) {
        LambdaQueryWrapper<Borrow> w = new LambdaQueryWrapper<>();
        w.eq(Borrow::getRoomId, roomId)
         .eq(Borrow::getBorrowDate, date)
         .eq(Borrow::getAuditStatus, "1")
         .lt(Borrow::getTimeStart, end)      // 已有时段.开始 < 本次.结束
         .gt(Borrow::getTimeEnd, start);     // 已有时段.结束 > 本次.开始
        if (excludeId != null) {
            w.ne(Borrow::getBorrowId, excludeId);
        }
        List<Borrow> list = borrowMapper.selectList(w);
        return list.isEmpty() ? null : list.get(0);
    }

    private String nameOfRoom(String roomId) {
        Room r = roomMapper.selectById(roomId);
        return r != null ? r.getRoomName() : roomId;
    }

    private String nameOfEmp(String empId) {
        Employee e = employeeMapper.selectById(empId);
        return e != null ? e.getEmpName() : empId;
    }

    private String auditText(String status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case "0" -> "待审核";
            case "1" -> "已通过";
            case "2" -> "已退回";
            default -> status;
        };
    }
}