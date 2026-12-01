package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.dto.AllocateRequest;
import com.ustb.asset.module3_lease.dto.CheckoutRequest;
import com.ustb.asset.module3_lease.entity.LeaseEmployee;
import com.ustb.asset.module3_lease.entity.Lease;
import com.ustb.asset.module3_lease.entity.RentBill;
import com.ustb.asset.module3_lease.entity.RentTier;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class LeaseService {

    private final LeaseMapper leaseMapper;
    private final LeaseEmployeeMapper employeeMapper;
    private final SpaceMapper spaceMapper;
    private final TalentMapper talentMapper;
    private final RentBillMapper billMapper;
    private final WaitlistMapper waitlistMapper;
    private final RentRuleService rentRuleService;

    public LeaseService(LeaseMapper leaseMapper, LeaseEmployeeMapper employeeMapper, SpaceMapper spaceMapper,
                        TalentMapper talentMapper, RentBillMapper billMapper, WaitlistMapper waitlistMapper,
                        RentRuleService rentRuleService) {
        this.leaseMapper = leaseMapper;
        this.employeeMapper = employeeMapper;
        this.spaceMapper = spaceMapper;
        this.talentMapper = talentMapper;
        this.billMapper = billMapper;
        this.waitlistMapper = waitlistMapper;
        this.rentRuleService = rentRuleService;
    }

    public int currentYear() {
        return LocalDate.now().getYear();
    }

    public List<Map<String, Object>> list(Integer status, String keyword) {
        QueryWrapper<Lease> wrapper = new QueryWrapper<>();
        if (status != null) {
            wrapper.eq("lease_status", status);
        }
        wrapper.orderByDesc("lease_status").orderByDesc("check_in_date");
        List<Lease> leases = leaseMapper.selectList(wrapper);

        Map<String, LeaseEmployee> empMap = employeeMapper.selectList(null).stream()
                .collect(Collectors.toMap(LeaseEmployee::getEmpId, e -> e));
        Map<String, Space> spaceMap = spaceMapper.selectList(new QueryWrapper<Space>().eq("room_type", "03")).stream()
                .collect(Collectors.toMap(Space::getSpaceId, s -> s));
        int year = currentYear();
        Map<Long, RentBill> currentBills = billMapper.selectList(new QueryWrapper<RentBill>()).stream()
                .collect(Collectors.toMap(RentBill::getLeaseId, b -> b,
                        (a, b) -> a.getBillYear() >= b.getBillYear() ? a : b));

        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Lease lease : leases) {
            LeaseEmployee emp = empMap.get(lease.getEmpId());
            Space space = spaceMap.get(lease.getSpaceId());
            int years = lease.getLeaseStatusInt() == 1
                    ? year - lease.getCheckInDate().getYear()
                    : lease.getCheckOutDate() == null ? 0 : lease.getCheckOutDate().getYear() - lease.getCheckInDate().getYear();
            if (kw != null) {
                String text = lease.getLeaseNo()
                        + (emp == null ? "" : emp.getEmpName() + emp.getDept())
                        + lease.getSpaceId()
                        + (space == null ? "" : space.getBuilding() + space.getRoomNo());
                if (!text.contains(kw)) {
                    continue;
                }
            }
            RentBill bill = currentBills.get(lease.getLeaseId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("leaseId", lease.getLeaseId());
            row.put("leaseNo", lease.getLeaseNo());
            row.put("spaceId", lease.getSpaceId());
            row.put("building", space == null ? "-" : space.getBuilding());
            row.put("roomNo", space == null ? "-" : space.getRoomNo());
            row.put("area", space == null ? null : space.getArea());
            row.put("empId", lease.getEmpId());
            row.put("empName", emp == null ? "-" : emp.getEmpName());
            row.put("dept", emp == null ? "-" : emp.getDept());
            row.put("checkInDate", lease.getCheckInDate());
            row.put("checkOutDate", lease.getCheckOutDate());
            row.put("leaseStatus", lease.getLeaseStatus());
            row.put("leaseStatusText", lease.getLeaseStatusInt() == 1 ? "在租" : lease.getLeaseStatusInt() == 2 ? "已退租" : "已到期");
            row.put("leaseYears", years);
            row.put("warning", lease.getLeaseStatusInt() == 1 && years >= 6);
            row.put("amount", bill == null ? null : bill.getAmount());
            row.put("payStatus", bill == null ? null : bill.getPayStatus());
            row.put("checkoutNote", lease.getCheckoutNote());
            row.put("remark", lease.getRemark());
            rows.add(row);
        }
        return rows;
    }

    public Map<String, Object> detail(Long leaseId) {
        Lease lease = leaseMapper.selectById(leaseId);
        if (lease == null) {
            throw new BusinessException("租约不存在");
        }
        LeaseEmployee emp = employeeMapper.selectById(lease.getEmpId());
        Space space = spaceMapper.selectById(lease.getSpaceId());
        TalentInfo talent = talentMapper.selectOne(new QueryWrapper<TalentInfo>().eq("emp_id", lease.getEmpId()));
        boolean active = lease.getLeaseStatus() != null && lease.getLeaseStatusInt() == 1;
        int billingYear = active || lease.getCheckOutDate() == null
                ? currentYear() : lease.getCheckOutDate().getYear();
        int years = billingYear - lease.getCheckInDate().getYear();
        RentTier tier = rentRuleService.matchTier(Math.max(years, 0));
        BigDecimal base = space == null ? BigDecimal.ZERO : rentRuleService.basePrice(space, billingYear);
        BigDecimal expected = base.multiply(tier.getCoefficient()).setScale(2, RoundingMode.HALF_UP);
        RentBill bill = billMapper.selectOne(new QueryWrapper<RentBill>()
                .eq("lease_id", leaseId).eq("bill_year", billingYear));
        if (bill != null) {
            base = bill.getBasePrice();
            expected = bill.getAmount();
            tier = rentRuleService.allTiers().stream()
                    .filter(t -> t.getTierId().equals(bill.getTierId())).findFirst().orElse(tier);
        }
        List<RentBill> bills = billMapper.selectList(new QueryWrapper<RentBill>()
                .eq("lease_id", leaseId).orderByDesc("bill_year"));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("lease", lease);
        result.put("employee", emp);
        result.put("space", space);
        result.put("talent", talent);
        result.put("talentLevelText", talent == null ? "-" : rentRuleService.levelName(talent.getTalentLevel()));
        result.put("leaseYears", years);
        result.put("warning", lease.getLeaseStatusInt() == 1 && years >= 6);
        result.put("tier", tier);
        result.put("currentBasePrice", base);
        result.put("currentAmount", expected);
        result.put("currentMonthly", expected.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP));
        result.put("currentBill", bill);
        result.put("bills", bills);
        result.put("billingYear", billingYear);
        result.put("contractNo", "HT-" + lease.getLeaseNo());
        result.put("contractText", buildContract(lease, emp, space, talent, tier, base, expected, years, billingYear));
        return result;
    }

    @Transactional
    public Map<String, Object> allocate(AllocateRequest request) {
        if (request == null || !StringUtils.hasText(request.empId())) {
            throw new BusinessException("请输入教师工号");
        }
        if (!StringUtils.hasText(request.spaceId())) {
            throw new BusinessException("请选择分配房源");
        }
        LeaseEmployee emp = employeeMapper.selectById(request.empId().trim());
        if (emp == null) {
            throw new BusinessException("校验失败：未查询到该工号对应的教职工信息");
        }
        if (emp.getEmpStatus() == null || emp.getEmpStatus() != 1) {
            throw new BusinessException("校验失败：该教师在职状态异常，不可分配周转住房");
        }
        TalentInfo talent = talentMapper.selectOne(new QueryWrapper<TalentInfo>().eq("emp_id", emp.getEmpId()));
        if (talent == null) {
            throw new BusinessException("校验失败：该教师未提交人才资格申报，请先完成人才资格核验");
        }
        if (talent.getVerifyStatus() == null || talent.getVerifyStatus() != 1) {
            throw new BusinessException("校验失败：人才资格未通过核验（当前状态：" +
                    (talent.getVerifyStatus() != null && talent.getVerifyStatus() == 2 ? "已驳回" : "待审核") + "）");
        }
        Lease active = leaseMapper.selectOne(new QueryWrapper<Lease>()
                .eq("emp_id", emp.getEmpId()).eq("lease_status", 1).last("limit 1"));
        if (active != null) {
            throw new BusinessException("校验失败：该教师名下已有在租周转住房（" + active.getLeaseNo() + "）");
        }
        Space space = spaceMapper.selectById(request.spaceId());
        if (space == null) {
            throw new BusinessException("所选房源不存在，请刷新后重试");
        }
        if (space.getSpaceType() == null || space.getSpaceType() != 3) {
            throw new BusinessException("所选房源不属于周转住房，不可分配");
        }
        if (space.getStatus() == null || space.getStatus() != 0) {
            throw new BusinessException("所选房源当前不可分配（状态：" +
                    (space.getStatus() != null && space.getStatus() == 1 ? "已租" : "维修") + "）");
        }
        LocalDate checkInDate = request.checkInDate() == null ? LocalDate.now() : request.checkInDate();
        if (checkInDate.isAfter(LocalDate.now())) {
            throw new BusinessException("入住日期不能晚于今天");
        }

        Lease lease = new Lease();
        lease.setLeaseNo(nextLeaseNo(checkInDate.getYear()));
        lease.setSpaceId(space.getSpaceId());
        lease.setEmpId(emp.getEmpId());
        lease.setCheckInDate(checkInDate);
        lease.setLeaseStatus(1);
        lease.setRemark(StringUtils.hasText(request.remark()) ? request.remark().trim() : "住房分配登记");
        leaseMapper.insert(lease);

        space.setStatus(1);
        spaceMapper.updateById(space);

        Waitlist waitlist = waitlistMapper.selectOne(new QueryWrapper<Waitlist>()
                .eq("emp_id", emp.getEmpId()).eq("wait_status", "1").last("limit 1"));
        if (waitlist != null) {
            waitlist.setStatus(1);
            waitlistMapper.updateById(waitlist);
        }
        return detail(lease.getLeaseId());
    }

    @Transactional
    public Map<String, Object> checkout(Long leaseId, CheckoutRequest request) {
        Lease lease = leaseMapper.selectById(leaseId);
        if (lease == null) {
            throw new BusinessException("操作失败：未找到有效在租租约");
        }
        if (lease.getLeaseStatus() == null || lease.getLeaseStatusInt() != 1) {
            throw new BusinessException("操作失败：该租约已退租或已到期，不能重复办理");
        }
        String note = request == null || request.inspectionNote() == null ? "" : request.inspectionNote().trim();
        if (note.isEmpty()) {
            throw new BusinessException("请填写验房情况记录后再提交");
        }
        LocalDate checkOutDate = request.checkOutDate() == null ? LocalDate.now() : request.checkOutDate();
        if (checkOutDate.isBefore(lease.getCheckInDate())) {
            throw new BusinessException("退租日期不能早于入住日期");
        }
        lease.setCheckOutDate(checkOutDate);
        lease.setLeaseStatus(2);
        lease.setCheckoutNote(note);
        leaseMapper.updateById(lease);

        Space space = spaceMapper.selectById(lease.getSpaceId());
        if (space != null) {
            space.setStatus(0);
            spaceMapper.updateById(space);
        }
        return detail(leaseId);
    }

    private String nextLeaseNo(int year) {
        String prefix = "L" + year;
        List<Lease> last = leaseMapper.selectList(new QueryWrapper<Lease>()
                .likeRight("lease_no", prefix).orderByDesc("lease_no").last("limit 1"));
        int seq = 1;
        if (!last.isEmpty()) {
            String no = last.get(0).getLeaseNo();
            seq = Integer.parseInt(no.substring(prefix.length())) + 1;
        }
        return prefix + String.format("%03d", seq);
    }

    private String buildContract(Lease lease, LeaseEmployee emp, Space space, TalentInfo talent,
                                 RentTier tier, BigDecimal base, BigDecimal amount, int years, int year) {
        DateTimeFormatter cn = DateTimeFormatter.ofPattern("yyyy年M月d日");
        String empName = emp == null ? "-" : emp.getEmpName();
        String dept = emp == null ? "-" : emp.getDept();
        String address = space == null ? "-" : space.getRegion() + " " + space.getBuilding() + " " + space.getRoomNo() + " 室";
        String area = space == null ? "-" : String.format("%,.2f", space.getArea());
        String tierRemark = tier == null ? "-" : (tier.getRemark() == null ? "-" : tier.getRemark());
        String levelText = talent == null ? "人才" : rentRuleService.levelName(talent.getTalentLevel());
        String monthly = String.format("%,.2f", amount.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP));
        String unitPrice = space == null ? "-" : String.format("%,.2f",
                rentRuleService.priceFor(space.getRegion(), year).getUnitPrice());
        String statusLine = lease.getLeaseStatusInt() == 1 ? "在租" : "已退租（" + (lease.getCheckOutDate() == null ? "-" : lease.getCheckOutDate().format(cn)) + "）";

        return """
                北京科技大学周转住房租赁合同

                合同编号：HT-%s
                甲方（出租方）：北京科技大学资产管理处（房管科）
                乙方（承租方）：%s（工号：%s，%s）

                根据《北京科技大学教职工周转住房管理办法》有关规定，甲乙双方在平等、自愿、协商一致的基础上，就周转住房租赁事宜达成如下协议：

                第一条  房屋基本情况
                甲方将坐落于 %s 的周转住房出租给乙方使用，建筑面积 %s 平方米。该房屋仅限乙方及其共同居住人居住，不得转租、转借、改变房屋用途或用于经营活动。

                第二条  租赁期限
                租赁期自 %s 起，至乙方办理退租并完成房屋验收交接之日止。乙方连续租住满 6 年时，甲方按市场价计收租金并启动退租程序。

                第三条  租金标准与结算
                （一）%d 年度该片区市场指导单价（按年折算）为 %s 元/平方米·年，房屋年基准租金为 %s 元。
                （二）乙方当前租住年限为 %d 年，适用第 %d 档租金档位（系数 %s，%s），本年度应收租金 %s 元，折合每月 %s 元。
                （三）租金按年度核算，由财务处按月从乙方工资账户代扣。乙方逾期未缴的，按学校有关规定处理。

                第四条  甲方的权利与义务
                1. 保证房屋主体结构安全及水、电、气等基础设施正常使用；
                2. 负责房屋公共部位及共用设施的维修养护；
                3. 有权对房屋使用情况进行检查，乙方应予以配合。

                第五条  乙方的权利与义务
                1. 按时足额缴纳租金及水电、物业等相关费用；
                2. 爱护房屋及室内设施，因使用不当造成损坏的照价赔偿；
                3. 不得擅自装修、拆改房屋结构或转租转借；
                4. 租住期满或收到退租通知后，应于 30 日内腾退房屋并办理交接。

                第六条  退租与验收
                乙方退租时，甲方对房屋及室内设施进行查验，双方签署验房记录。水电、物业等费用结清后，甲方收回房屋并释放房源。

                第七条  其他
                本合同一式两份，甲乙双方各执一份，自双方签字盖章之日起生效。乙方人才层次：%s；租约状态：%s。

                甲方（盖章）：北京科技大学资产管理处            乙方（签字）：________________
                经办人：________________                      签订日期：%s
                """.formatted(
                lease.getLeaseNo(), empName, lease.getEmpId(), dept,
                address, area,
                lease.getCheckInDate().format(cn),
                year, unitPrice, String.format("%,.2f", base),
                years, tier == null ? 0 : tier.getTierId(), tier == null ? "-" : tier.getCoefficient().toPlainString(),
                tierRemark, String.format("%,.2f", amount), monthly,
                levelText, statusLine, LocalDate.now().format(cn));
    }
}
