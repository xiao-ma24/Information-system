package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.module3_lease.entity.LeaseEmployee;
import com.ustb.asset.module3_lease.entity.Lease;
import com.ustb.asset.module3_lease.entity.RentBill;
import com.ustb.asset.module3_lease.entity.Space;
import com.ustb.asset.module3_lease.entity.TalentInfo;
import com.ustb.asset.module3_lease.entity.Waitlist;
import com.ustb.asset.module3_lease.mapper.LeaseEmployeeMapper;
import com.ustb.asset.module3_lease.mapper.LeaseMapper;
import com.ustb.asset.module3_lease.mapper.RentBillMapper;
import com.ustb.asset.module3_lease.mapper.SpaceMapper;
import com.ustb.asset.module3_lease.mapper.TalentMapper;
import com.ustb.asset.module3_lease.mapper.WaitlistMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final SpaceMapper spaceMapper;
    private final LeaseMapper leaseMapper;
    private final LeaseEmployeeMapper employeeMapper;
    private final RentBillMapper billMapper;
    private final TalentMapper talentMapper;
    private final WaitlistMapper waitlistMapper;
    private final TalentService talentService;
    private final RentRuleService rentRuleService;

    public DashboardService(SpaceMapper spaceMapper, LeaseMapper leaseMapper, LeaseEmployeeMapper employeeMapper,
                            RentBillMapper billMapper, TalentMapper talentMapper, WaitlistMapper waitlistMapper,
                            TalentService talentService, RentRuleService rentRuleService) {
        this.spaceMapper = spaceMapper;
        this.leaseMapper = leaseMapper;
        this.employeeMapper = employeeMapper;
        this.billMapper = billMapper;
        this.talentMapper = talentMapper;
        this.waitlistMapper = waitlistMapper;
        this.talentService = talentService;
        this.rentRuleService = rentRuleService;
    }

    public Map<String, Object> overview() {
        int year = LocalDate.now().getYear();
        List<Space> spaces = spaceMapper.selectList(new QueryWrapper<Space>().eq("room_type", "03"));
        List<Lease> leases = leaseMapper.selectList(new QueryWrapper<Lease>().eq("lease_status", 1));
        Map<String, LeaseEmployee> empMap = employeeMapper.selectList(null).stream()
                .collect(Collectors.toMap(LeaseEmployee::getEmpId, e -> e));
        Map<String, Space> spaceMap = spaces.stream()
                .collect(Collectors.toMap(Space::getSpaceId, s -> s));
        List<RentBill> yearBills = billMapper.selectList(new QueryWrapper<RentBill>().eq("bill_year", year));
        Map<Long, RentBill> billByLease = yearBills.stream()
                .collect(Collectors.toMap(RentBill::getLeaseId, b -> b, (a, b) -> a));

        long vacant = spaces.stream().filter(s -> s.getStatus() != null && s.getStatus() == 0).count();
        long rented = spaces.stream().filter(s -> s.getStatus() != null && s.getStatus() == 1).count();
        long maintenance = spaces.stream().filter(s -> s.getStatus() != null && s.getStatus() == 2).count();
        int usable = (int) (spaces.size() - maintenance);
        long warningCount = leases.stream()
                .filter(l -> year - l.getCheckInDate().getYear() >= 6).count();
        long pendingTalent = talentMapper.selectCount(new QueryWrapper<TalentInfo>().eq("verify_status", 0));
        long waitlistCount = waitlistMapper.selectCount(new QueryWrapper<Waitlist>().eq("wait_status", "1"));
        BigDecimal receivable = yearBills.stream().map(RentBill::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal received = yearBills.stream()
                .filter(b -> b.getPayStatus() != null && b.getPayStatusInt() == 1)
                .map(RentBill::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unpaid = receivable.subtract(received);
        BigDecimal collectRate = receivable.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                : received.divide(receivable, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).setScale(1, RoundingMode.HALF_UP);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("spaceTotal", spaces.size());
        stats.put("vacant", vacant);
        stats.put("rented", rented);
        stats.put("maintenance", maintenance);
        stats.put("occupancyRate", usable == 0 ? 0
                : BigDecimal.valueOf(rented * 100.0 / usable).setScale(1, RoundingMode.HALF_UP));
        stats.put("activeLeases", leases.size());
        stats.put("warningCount", warningCount);
        stats.put("pendingTalent", pendingTalent);
        stats.put("waitlistCount", waitlistCount);
        stats.put("year", year);
        stats.put("yearReceivable", receivable);
        stats.put("yearReceived", received);
        stats.put("yearUnpaid", unpaid);
        stats.put("collectRate", collectRate);
        stats.put("totalArea", spaces.stream().map(Space::getArea)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));

        List<Map<String, Object>> spaceStatus = List.of(
                Map.of("name", "空闲", "value", vacant),
                Map.of("name", "已租", "value", rented),
                Map.of("name", "维修", "value", maintenance)
        );

        Map<String, List<Space>> byBuilding = spaces.stream()
                .collect(Collectors.groupingBy(Space::getBuilding, TreeMap::new, Collectors.toList()));
        List<Map<String, Object>> buildings = new ArrayList<>();
        for (Map.Entry<String, List<Space>> entry : byBuilding.entrySet()) {
            List<Space> list = entry.getValue();
            long bRented = list.stream().filter(s -> s.getStatus() != null && s.getStatus() == 1).count();
            long bVacant = list.stream().filter(s -> s.getStatus() != null && s.getStatus() == 0).count();
            long bMaintain = list.stream().filter(s -> s.getStatus() != null && s.getStatus() == 2).count();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("building", entry.getKey());
            row.put("total", list.size());
            row.put("rented", bRented);
            row.put("vacant", bVacant);
            row.put("maintenance", bMaintain);
            row.put("occupancyRate", list.size() - bMaintain == 0 ? 0
                    : BigDecimal.valueOf(bRented * 100.0 / (list.size() - bMaintain)).setScale(1, RoundingMode.HALF_UP));
            buildings.add(row);
        }

        List<RentBill> allBills = billMapper.selectList(null);
        Map<Integer, List<RentBill>> byYear = allBills.stream()
                .collect(Collectors.groupingBy(RentBill::getBillYear, TreeMap::new, Collectors.toList()));
        List<Map<String, Object>> yearlyIncome = new ArrayList<>();
        for (int y = year - 2; y <= year; y++) {
            List<RentBill> list = byYear.getOrDefault(y, List.of());
            BigDecimal expected = list.stream().map(RentBill::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal paid = list.stream()
                    .filter(b -> b.getPayStatus() != null && b.getPayStatusInt() == 1)
                    .map(RentBill::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("year", y);
            row.put("expected", expected);
            row.put("paid", paid);
            yearlyIncome.add(row);
        }

        List<Map<String, Object>> warnings = new ArrayList<>();
        for (Lease lease : leases) {
            int leaseYears = year - lease.getCheckInDate().getYear();
            if (leaseYears < 6) {
                continue;
            }
            LeaseEmployee emp = empMap.get(lease.getEmpId());
            Space space = spaceMap.get(lease.getSpaceId());
            RentBill bill = billByLease.get(lease.getLeaseId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("leaseId", lease.getLeaseId());
            row.put("leaseNo", lease.getLeaseNo());
            row.put("empId", lease.getEmpId());
            row.put("empName", emp == null ? "-" : emp.getEmpName());
            row.put("dept", emp == null ? "-" : emp.getDept());
            row.put("building", space == null ? "-" : space.getBuilding());
            row.put("roomNo", space == null ? "-" : space.getRoomNo());
            row.put("checkInDate", lease.getCheckInDate());
            row.put("leaseYears", leaseYears);
            row.put("amount", bill == null ? null : bill.getAmount());
            warnings.add(row);
        }
        warnings.sort(Comparator.comparing(m -> (Integer) m.get("leaseYears"), Comparator.reverseOrder()));

        List<Map<String, Object>> pendingTalents = talentService.list(0, null).stream()
                .limit(5).collect(Collectors.toList());

        List<Map<String, Object>> waitlist = new ArrayList<>();
        List<Waitlist> waits = waitlistMapper.selectList(new QueryWrapper<Waitlist>()
                .eq("wait_status", "1").orderByAsc("apply_date"));
        for (Waitlist wait : waits) {
            LeaseEmployee emp = empMap.get(wait.getEmpId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("waitId", wait.getWaitId());
            row.put("empId", wait.getEmpId());
            row.put("empName", emp == null ? "-" : emp.getEmpName());
            row.put("dept", emp == null ? "-" : emp.getDept());
            row.put("applyDate", wait.getApplyDate());
            row.put("remark", wait.getRemark());
            waitlist.add(row);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stats", stats);
        result.put("spaceStatus", spaceStatus);
        result.put("buildings", buildings);
        result.put("yearlyIncome", yearlyIncome);
        result.put("warnings", warnings);
        result.put("pendingTalents", pendingTalents);
        result.put("waitlist", waitlist);
        result.put("tiers", rentRuleService.allTiers());
        return result;
    }
}
