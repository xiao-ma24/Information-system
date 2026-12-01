package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.entity.LeaseEmployee;
import com.ustb.asset.module3_lease.entity.Lease;
import com.ustb.asset.module3_lease.entity.RentBill;
import com.ustb.asset.module3_lease.entity.RentTier;
import com.ustb.asset.module3_lease.entity.Space;
import com.ustb.asset.module3_lease.mapper.LeaseEmployeeMapper;
import com.ustb.asset.module3_lease.mapper.LeaseMapper;
import com.ustb.asset.module3_lease.mapper.RentBillMapper;
import com.ustb.asset.module3_lease.mapper.RentTierMapper;
import com.ustb.asset.module3_lease.mapper.SpaceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class BillService {

    private final RentBillMapper billMapper;
    private final LeaseMapper leaseMapper;
    private final LeaseEmployeeMapper employeeMapper;
    private final SpaceMapper spaceMapper;
    private final RentTierMapper tierMapper;
    private final RentRuleService rentRuleService;

    public BillService(RentBillMapper billMapper, LeaseMapper leaseMapper, LeaseEmployeeMapper employeeMapper,
                       SpaceMapper spaceMapper, RentTierMapper tierMapper, RentRuleService rentRuleService) {
        this.billMapper = billMapper;
        this.leaseMapper = leaseMapper;
        this.employeeMapper = employeeMapper;
        this.spaceMapper = spaceMapper;
        this.tierMapper = tierMapper;
        this.rentRuleService = rentRuleService;
    }

    public List<Map<String, Object>> list(Integer year, Integer payStatus, String keyword) {
        QueryWrapper<RentBill> wrapper = new QueryWrapper<>();
        if (year != null) {
            wrapper.eq("bill_year", year);
        }
        if (payStatus != null) {
            wrapper.eq("pay_status", payStatus);
        }
        wrapper.orderByAsc("bill_no");
        List<RentBill> bills = billMapper.selectList(wrapper);

        Map<Long, Lease> leaseMap = leaseMapper.selectList(null).stream()
                .collect(Collectors.toMap(Lease::getLeaseId, l -> l));
        Map<String, LeaseEmployee> empMap = employeeMapper.selectList(null).stream()
                .collect(Collectors.toMap(LeaseEmployee::getEmpId, e -> e));
        Map<String, Space> spaceMap = spaceMapper.selectList(new QueryWrapper<Space>().eq("room_type", "03")).stream()
                .collect(Collectors.toMap(Space::getSpaceId, s -> s));
        Map<Long, RentTier> tierMap = tierMapper.selectList(null).stream()
                .collect(Collectors.toMap(RentTier::getTierId, t -> t));
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;

        List<Map<String, Object>> rows = new ArrayList<>();
        for (RentBill bill : bills) {
            Lease lease = leaseMap.get(bill.getLeaseId());
            LeaseEmployee emp = lease == null ? null : empMap.get(lease.getEmpId());
            Space space = lease == null ? null : spaceMap.get(lease.getSpaceId());
            RentTier tier = tierMap.get(bill.getTierId());
            String text = bill.getBillNo()
                    + (lease == null ? "" : lease.getLeaseNo())
                    + (emp == null ? "" : emp.getEmpName() + emp.getDept())
                    + (space == null ? "" : space.getBuilding() + space.getRoomNo());
            if (kw != null && !text.contains(kw)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("billId", bill.getBillId());
            row.put("billNo", bill.getBillNo());
            row.put("leaseId", bill.getLeaseId());
            row.put("leaseNo", lease == null ? "-" : lease.getLeaseNo());
            row.put("billYear", bill.getBillYear());
            row.put("empId", lease == null ? "-" : lease.getEmpId());
            row.put("empName", emp == null ? "-" : emp.getEmpName());
            row.put("dept", emp == null ? "-" : emp.getDept());
            row.put("spaceId", lease == null ? "-" : lease.getSpaceId());
            row.put("building", space == null ? "-" : space.getBuilding());
            row.put("roomNo", space == null ? "-" : space.getRoomNo());
            row.put("area", space == null ? null : space.getArea());
            row.put("leaseYears", bill.getLeaseYears());
            row.put("tierId", bill.getTierId());
            row.put("coefficient", tier == null ? null : tier.getCoefficient());
            row.put("vsMarket", tier == null ? null : tier.getVsMarket());
            row.put("basePrice", bill.getBasePrice());
            row.put("amount", bill.getAmount());
            row.put("monthly", bill.getAmount().divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP));
            row.put("payStatus", bill.getPayStatus());
            row.put("payStatusText", bill.getPayStatus() != null && bill.getPayStatusInt() == 1 ? "已缴" : "未缴");
            row.put("payTime", bill.getPayTime());
            row.put("warning", bill.getLeaseYears() != null && bill.getLeaseYears() >= 6);
            rows.add(row);
        }
        return rows;
    }

    @Transactional
    public Map<String, Object> generate(Integer year) {
        int y = year == null ? LocalDate.now().getYear() : year;
        if (y < 2000 || y > 2100) {
            throw new BusinessException("核算年度不合法");
        }
        List<Lease> leases = leaseMapper.selectList(new QueryWrapper<Lease>().eq("lease_status", 1));
        int created = 0;
        int updated = 0;
        int skippedPaid = 0;
        BigDecimal total = BigDecimal.ZERO;
        List<Map<String, Object>> warnings = new ArrayList<>();

        for (Lease lease : leases) {
            if (lease.getCheckInDate().getYear() > y) {
                continue;
            }
            Space space = spaceMapper.selectById(lease.getSpaceId());
            if (space == null) {
                continue;
            }
            int years = y - lease.getCheckInDate().getYear();
            RentTier tier = rentRuleService.matchTier(years);
            BigDecimal base = rentRuleService.basePrice(space, y);
            BigDecimal amount = base.multiply(tier.getCoefficient()).setScale(2, RoundingMode.HALF_UP);

            RentBill existing = billMapper.selectOne(new QueryWrapper<RentBill>()
                    .eq("lease_id", lease.getLeaseId()).eq("bill_year", y));
            if (existing != null && existing.getPayStatus() != null && existing.getPayStatusInt() == 1) {
                skippedPaid++;
            } else if (existing != null) {
                existing.setTierId(tier.getTierId());
                existing.setLeaseYears(years);
                existing.setBasePrice(base);
                existing.setAmount(amount);
                billMapper.updateById(existing);
                updated++;
                total = total.add(amount);
            } else {
                RentBill bill = new RentBill();
                bill.setBillNo(nextBillNo(y));
                bill.setLeaseId(lease.getLeaseId());
                bill.setBillYear(y);
                bill.setTierId(tier.getTierId());
                bill.setLeaseYears(years);
                bill.setBasePrice(base);
                bill.setAmount(amount);
                bill.setPayStatus(0);
                billMapper.insert(bill);
                created++;
                total = total.add(amount);
            }
            if (years >= 6) {
                LeaseEmployee emp = employeeMapper.selectById(lease.getEmpId());
                Map<String, Object> warning = new LinkedHashMap<>();
                warning.put("leaseId", lease.getLeaseId());
                warning.put("leaseNo", lease.getLeaseNo());
                warning.put("empId", lease.getEmpId());
                warning.put("empName", emp == null ? "-" : emp.getEmpName());
                warning.put("dept", emp == null ? "-" : emp.getDept());
                warning.put("building", space.getBuilding());
                warning.put("roomNo", space.getRoomNo());
                warning.put("leaseYears", years);
                warning.put("amount", amount);
                warnings.add(warning);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("year", y);
        result.put("created", created);
        result.put("updated", updated);
        result.put("skippedPaid", skippedPaid);
        result.put("warningCount", warnings.size());
        result.put("totalAmount", total);
        result.put("warnings", warnings);
        return result;
    }

    @Transactional
    public void pay(Long billId) {
        RentBill bill = billMapper.selectById(billId);
        if (bill == null) {
            throw new BusinessException("账单不存在");
        }
        if (bill.getPayStatus() != null && bill.getPayStatusInt() == 1) {
            throw new BusinessException("该账单已缴费，请勿重复操作");
        }
        bill.setPayStatus(1);
        bill.setPayTime(LocalDateTime.now());
        billMapper.updateById(bill);
    }

    public Map<String, Object> summary(Integer year) {
        int y = year == null ? LocalDate.now().getYear() : year;
        List<RentBill> bills = billMapper.selectList(new QueryWrapper<RentBill>().eq("bill_year", y));
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        int paidCount = 0;
        int warningCount = 0;
        for (RentBill bill : bills) {
            total = total.add(bill.getAmount());
            if (bill.getPayStatus() != null && bill.getPayStatusInt() == 1) {
                paid = paid.add(bill.getAmount());
                paidCount++;
            }
            if (bill.getLeaseYears() != null && bill.getLeaseYears() >= 6) {
                warningCount++;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("year", y);
        result.put("billCount", bills.size());
        result.put("paidCount", paidCount);
        result.put("unpaidCount", bills.size() - paidCount);
        result.put("totalAmount", total);
        result.put("paidAmount", paid);
        result.put("unpaidAmount", total.subtract(paid));
        result.put("collectRate", total.compareTo(BigDecimal.ZERO) == 0 ? 0
                : paid.divide(total, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                .setScale(1, RoundingMode.HALF_UP));
        result.put("warningCount", warningCount);
        return result;
    }

    private String nextBillNo(int year) {
        String prefix = "B" + year;
        List<RentBill> last = billMapper.selectList(new QueryWrapper<RentBill>()
                .likeRight("bill_no", prefix).orderByDesc("bill_no").last("limit 1"));
        int seq = 1;
        if (!last.isEmpty()) {
            String no = last.get(0).getBillNo();
            seq = Integer.parseInt(no.substring(prefix.length())) + 1;
        }
        return prefix + String.format("%04d", seq);
    }
}
