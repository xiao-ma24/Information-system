package com.ustb.asset.common.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.common.service.PersonalAssetService;
import com.ustb.asset.module2_office.entity.OverAreaFee;
import com.ustb.asset.module2_office.entity.SpaceUsage;
import com.ustb.asset.module2_office.mapper.OverAreaFeeMapper;
import com.ustb.asset.module2_office.mapper.SpaceAreaMapper;
import com.ustb.asset.module2_office.mapper.SpaceUsageMapper;
import com.ustb.asset.module4_venue.entity.Asset;
import com.ustb.asset.module4_venue.entity.Borrow;
import com.ustb.asset.module4_venue.entity.Building;
import com.ustb.asset.module4_venue.entity.Room;
import com.ustb.asset.module4_venue.mapper.AssetMapper;
import com.ustb.asset.module4_venue.mapper.BorrowMapper;
import com.ustb.asset.module4_venue.mapper.BuildingMapper;
import com.ustb.asset.module4_venue.mapper.RoomMapper;
import com.ustb.asset.module_person.entity.Employee;
import com.ustb.asset.module_person.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * 个人资产视图实现
 * <p>
 * 数据来源：
 *   工位 / 办公用房 → ast_space_usage（usage_type 1 用房 2 工位）
 *   周转住房       → ast_lease（对方模块，直接查表，表结构已确定）
 *   教学场地       → ast_borrow
 * <p>
 * 注意：周转住房模块由其他同学开发，此处只读表、不调对方接口，
 * 避免耦合；等对方接口就绪后可改为调用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PersonalAssetServiceImpl implements PersonalAssetService {

    private final EmployeeMapper employeeMapper;
    private final RoomMapper roomMapper;
    private final BuildingMapper buildingMapper;
    private final SpaceUsageMapper usageMapper;
    private final OverAreaFeeMapper feeMapper;
    private final BorrowMapper borrowMapper;
    private final AssetMapper assetMapper;
    private final SpaceAreaMapper spaceAreaMapper;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public Map<String, Object> query(String empId) {
        // 权限：普通教师只能查本人，管理员可查任意人
        com.ustb.asset.common.auth.Permission.checkSelfOrManager(empId);
        Employee emp = employeeMapper.selectById(empId);
        if (emp == null) {
            throw new BusinessException("人员不存在：" + empId);
        }

        Map<String, String> bmap = new HashMap<>();
        for (Building b : buildingMapper.selectList(null)) {
            bmap.put(b.getBuildingId(), b.getBuildingName());
        }

        Map<String, Object> out = new LinkedHashMap<>();

        // ---- 人员基本信息 ----
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("empId", emp.getEmpId());
        info.put("empName", emp.getEmpName());
        info.put("orgId", emp.getOrgId());
        info.put("employeeTitle", emp.getEmployeeTitle());
        info.put("employeeStatus", emp.getEmployeeStatus());
        out.put("person", info);

        // ---- 一、工位 ----
        List<Map<String, Object>> jobs = new ArrayList<>();
        for (SpaceUsage u : usageList(empId, 2)) {
            Room r = roomMapper.selectById(u.getRoomId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("roomId", u.getRoomId());
            m.put("roomName", r != null ? r.getRoomName() : u.getRoomId());
            m.put("buildingName", r != null ? bmap.getOrDefault(r.getBuildingId(), "-") : "-");
            m.put("floor", r != null ? r.getFloor() : null);
            m.put("startDate", u.getStartDate());
            m.put("usageId", u.getUsageId());
            jobs.add(m);
        }
        out.put("jobs", jobs);
        out.put("jobCount", jobs.size());

        // ---- 二、办公用房 ----
        List<Map<String, Object>> offices = new ArrayList<>();
        BigDecimal totalFee = BigDecimal.ZERO;
        for (SpaceUsage u : usageList(empId, 1)) {
            Room r = roomMapper.selectById(u.getRoomId());
            BigDecimal area = spaceAreaMapper.selectAreaByRoomId(u.getRoomId());

            // 该用房的最新一条计费单
            LambdaQueryWrapper<OverAreaFee> fw = new LambdaQueryWrapper<>();
            fw.eq(OverAreaFee::getUsageId, u.getUsageId())
              .orderByDesc(OverAreaFee::getFeeYear)
              .last("LIMIT 1");
            OverAreaFee fee = feeMapper.selectOne(fw);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("roomId", u.getRoomId());
            m.put("roomName", r != null ? r.getRoomName() : u.getRoomId());
            m.put("buildingName", r != null ? bmap.getOrDefault(r.getBuildingId(), "-") : "-");
            m.put("floor", r != null ? r.getFloor() : null);
            m.put("area", area);
            m.put("startDate", u.getStartDate());
            m.put("usageId", u.getUsageId());
            if (fee != null) {
                m.put("feeYear", fee.getFeeYear());
                m.put("excessArea", fee.getExcessArea());
                m.put("amount", fee.getAmount());
                m.put("payStatus", fee.getPayStatus());
                m.put("payStatusText", "1".equals(fee.getPayStatus()) ? "已缴" : "未缴");
                totalFee = totalFee.add(fee.getAmount());
            } else {
                m.put("feeYear", null);
                m.put("excessArea", BigDecimal.ZERO);
                m.put("amount", BigDecimal.ZERO);
                m.put("payStatusText", "未计费");
            }
            offices.add(m);
        }
        out.put("offices", offices);
        out.put("officeCount", offices.size());
        out.put("officeFeeTotal", totalFee);

        // ---- 三、周转住房 ----
        List<Map<String, Object>> leases = new ArrayList<>();
        try {
            String sql = "SELECT l.lease_id, l.room_id, l.check_in_date, l.check_out_date, " +
                    "       r.room_name, r.building_id, s.area " +
                    "  FROM ast_lease l " +
                    "  LEFT JOIN aca_room r ON r.room_id = l.room_id " +
                    "  LEFT JOIN ast_space s ON s.room_id = l.room_id " +
                    " WHERE l.emp_id = ? AND l.check_out_date IS NULL";
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, empId);
            for (Map<String, Object> row : rows) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("leaseId", row.get("lease_id"));
                m.put("roomId", row.get("room_id"));
                m.put("roomName", row.get("room_name"));
                m.put("buildingName", bmap.getOrDefault(
                        String.valueOf(row.get("building_id")), "-"));
                m.put("area", row.get("area"));
                m.put("checkInDate", row.get("check_in_date"));
                leases.add(m);
            }
        } catch (Exception e) {
            // 周转住房表可能因对方模块调整而变化，失败不影响其他三块
            log.warn("查询周转住房失败（不影响其他分区）：{}", e.getMessage());
        }
        out.put("leases", leases);
        out.put("leaseCount", leases.size());

        // ---- 四、教学场地借用（近一年）----
        List<Map<String, Object>> borrows = new ArrayList<>();
        LocalDate oneYearAgo = LocalDate.now().minusYears(1);
        LambdaQueryWrapper<Borrow> bw = new LambdaQueryWrapper<>();
        bw.eq(Borrow::getEmpId, empId)
          .ge(Borrow::getBorrowDate, oneYearAgo)
          .orderByDesc(Borrow::getBorrowDate);
        for (Borrow b : borrowMapper.selectList(bw)) {
            Room r = roomMapper.selectById(b.getRoomId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("borrowId", b.getBorrowId());
            m.put("roomId", b.getRoomId());
            m.put("roomName", r != null ? r.getRoomName() : b.getRoomId());
            m.put("buildingName", r != null ? bmap.getOrDefault(r.getBuildingId(), "-") : "-");
            m.put("borrowDate", b.getBorrowDate());
            m.put("timeStart", b.getTimeStart());
            m.put("timeEnd", b.getTimeEnd());
            m.put("purpose", b.getPurpose());
            m.put("auditStatus", b.getAuditStatus());
            m.put("auditStatusText", switch (b.getAuditStatus()) {
                case "1" -> "已通过";
                case "2" -> "已退回";
                default -> "待审核";
            });
            borrows.add(m);
        }
        out.put("borrows", borrows);
        out.put("borrowCount", borrows.size());

        // ---- 汇总 ----
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalItems", jobs.size() + offices.size() + leases.size());
        summary.put("jobCount", jobs.size());
        summary.put("officeCount", offices.size());
        summary.put("leaseCount", leases.size());
        summary.put("borrowCount", borrows.size());
        summary.put("officeFeeTotal", totalFee);
        out.put("summary", summary);

        return out;
    }

    /** 查询某人在某类型下的有效占用 */
    private List<SpaceUsage> usageList(String empId, int usageType) {
        LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
        w.eq(SpaceUsage::getEmpId, empId)
         .eq(SpaceUsage::getUsageType, usageType)
         .isNull(SpaceUsage::getEndDate);
        return usageMapper.selectList(w);
    }

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> out = new LinkedHashMap<>();

        // 人员总数
        LambdaQueryWrapper<Employee> ew = new LambdaQueryWrapper<>();
        ew.eq(Employee::getEmployeeStatus, "1");
        Long totalEmp = employeeMapper.selectCount(ew);

        // 各类占用数量
        out.put("employeeTotal", totalEmp);
        out.put("jobOccupied", countUsage(2));
        out.put("officeOccupied", countUsage(1));

        try {
            Integer c = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM ast_lease WHERE check_out_date IS NULL", Integer.class);
            out.put("leaseOccupied", c);
        } catch (Exception e) {
            out.put("leaseOccupied", null);
        }

        // 资产台账
        LambdaQueryWrapper<Asset> aw = new LambdaQueryWrapper<>();
        aw.eq(Asset::getAssetStatus, "1");
        out.put("assetTotal", assetMapper.selectCount(aw));

        return out;
    }

    private long countUsage(int usageType) {
        LambdaQueryWrapper<SpaceUsage> w = new LambdaQueryWrapper<>();
        w.eq(SpaceUsage::getUsageType, usageType).isNull(SpaceUsage::getEndDate);
        return usageMapper.selectCount(w);
    }
}