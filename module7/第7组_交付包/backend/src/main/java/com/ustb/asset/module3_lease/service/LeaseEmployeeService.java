package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.entity.LeaseEmployee;
import com.ustb.asset.module3_lease.entity.Lease;
import com.ustb.asset.module3_lease.entity.Space;
import com.ustb.asset.module3_lease.entity.TalentInfo;
import com.ustb.asset.module3_lease.mapper.LeaseEmployeeMapper;
import com.ustb.asset.module3_lease.mapper.LeaseMapper;
import com.ustb.asset.module3_lease.mapper.SpaceMapper;
import com.ustb.asset.module3_lease.mapper.TalentMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class LeaseEmployeeService {

    private final LeaseEmployeeMapper employeeMapper;
    private final TalentMapper talentMapper;
    private final LeaseMapper leaseMapper;
    private final SpaceMapper spaceMapper;
    private final RentRuleService rentRuleService;

    public LeaseEmployeeService(LeaseEmployeeMapper employeeMapper, TalentMapper talentMapper,
                           LeaseMapper leaseMapper, SpaceMapper spaceMapper,
                           RentRuleService rentRuleService) {
        this.employeeMapper = employeeMapper;
        this.talentMapper = talentMapper;
        this.leaseMapper = leaseMapper;
        this.spaceMapper = spaceMapper;
        this.rentRuleService = rentRuleService;
    }

    public Map<String, Object> profile(String empId) {
        if (!StringUtils.hasText(empId)) {
            throw new BusinessException("请输入教师工号");
        }
        LeaseEmployee emp = employeeMapper.selectById(empId.trim());
        if (emp == null) {
            throw new BusinessException("未查询到工号为 " + empId + " 的教职工信息");
        }
        TalentInfo talent = talentMapper.selectOne(new QueryWrapper<TalentInfo>().eq("emp_id", emp.getEmpId()));
        Lease active = leaseMapper.selectOne(new QueryWrapper<Lease>()
                .eq("emp_id", emp.getEmpId()).eq("lease_status", 1).last("limit 1"));
        Space space = active == null ? null : spaceMapper.selectById(active.getSpaceId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("employee", emp);
        result.put("talent", talent);
        result.put("hireTypeText", emp.getHireType() != null && emp.getHireType() == 2 ? "引进人才" : "新入职教师");
        result.put("empStatusText", emp.getEmpStatus() != null && emp.getEmpStatus() == 1 ? "在职正常" : "状态异常");
        if (talent != null) {
            result.put("talentLevelText", rentRuleService.levelName(talent.getTalentLevel()));
            result.put("talentStatusText", switch (talent.getVerifyStatus()) {
                case 1 -> "资格核验通过";
                case 2 -> "资格核验驳回";
                default -> "资格核验中";
            });
        }
        if (active != null && space != null) {
            Map<String, Object> lease = new LinkedHashMap<>();
            lease.put("leaseId", active.getLeaseId());
            lease.put("leaseNo", active.getLeaseNo());
            lease.put("spaceId", active.getSpaceId());
            lease.put("building", space.getBuilding());
            lease.put("roomNo", space.getRoomNo());
            lease.put("area", space.getArea());
            lease.put("checkInDate", active.getCheckInDate());
            lease.put("leaseYears", LocalDate.now().getYear() - active.getCheckInDate().getYear());
            result.put("activeLease", lease);
        } else {
            result.put("activeLease", null);
        }

        boolean eligible = true;
        String reason;
        if (active != null) {
            eligible = false;
            reason = "该教师名下已有在租周转住房（租约 " + active.getLeaseNo() + "），不符合分配条件";
        } else if (emp.getEmpStatus() == null || emp.getEmpStatus() != 1) {
            eligible = false;
            reason = "该教师在职状态异常，暂不可分配周转住房";
        } else if (emp.getHireType() == null || (emp.getHireType() != 1 && emp.getHireType() != 2)) {
            eligible = false;
            reason = "该教师不属于新入职教师或引进人才，不符合周转住房保障范围";
        } else if (talent == null) {
            eligible = false;
            reason = "未查询到人才资格档案，请先提交人才资格申报";
        } else if (talent.getVerifyStatus() == null || talent.getVerifyStatus() == 0) {
            eligible = false;
            reason = "人才资格正在核验中，核验通过后方可分配房源";
        } else if (talent.getVerifyStatus() == 2) {
            eligible = false;
            reason = "人才资格核验未通过：" + (talent.getVerifyRemark() == null ? "请联系人事处" : talent.getVerifyRemark());
        } else {
            reason = "资格核验通过：在职正常、人才资格有效、名下无在租周转房，可分配空闲房源";
        }
        result.put("eligible", eligible);
        result.put("reason", reason);
        return result;
    }

    public List<Map<String, Object>> eligible() {
        List<LeaseEmployee> employees = employeeMapper.selectList(new QueryWrapper<LeaseEmployee>()
                .eq("employee_status", "1").orderByAsc("emp_id"));
        List<Map<String, Object>> result = new ArrayList<>();
        for (LeaseEmployee emp : employees) {
            TalentInfo talent = talentMapper.selectOne(new QueryWrapper<TalentInfo>().eq("emp_id", emp.getEmpId()));
            if (talent == null || talent.getVerifyStatus() == null || talent.getVerifyStatus() != 1) {
                continue;
            }
            Long active = leaseMapper.selectCount(new QueryWrapper<Lease>()
                    .eq("emp_id", emp.getEmpId()).eq("lease_status", 1));
            if (active > 0) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("empId", emp.getEmpId());
            row.put("empName", emp.getEmpName());
            row.put("dept", emp.getDept());
            row.put("title", emp.getTitle());
            row.put("hireDate", emp.getHireDate());
            row.put("hireType", emp.getHireType());
            row.put("talentLevel", talent.getTalentLevel());
            row.put("talentLevelText", rentRuleService.levelName(talent.getTalentLevel()));
            result.add(row);
        }
        return result;
    }
}
