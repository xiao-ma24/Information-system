package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.dto.VerifyRequest;
import com.ustb.asset.module3_lease.entity.LeaseEmployee;
import com.ustb.asset.module3_lease.entity.TalentInfo;
import com.ustb.asset.module3_lease.entity.TalentLog;
import com.ustb.asset.module3_lease.entity.TalentPolicy;
import com.ustb.asset.module3_lease.mapper.LeaseEmployeeMapper;
import com.ustb.asset.module3_lease.mapper.TalentLogMapper;
import com.ustb.asset.module3_lease.mapper.TalentMapper;
import com.ustb.asset.module3_lease.mapper.TalentPolicyMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class TalentService {

    private final TalentMapper talentMapper;
    private final TalentLogMapper logMapper;
    private final TalentPolicyMapper policyMapper;
    private final LeaseEmployeeMapper employeeMapper;
    private final RentRuleService rentRuleService;

    public TalentService(TalentMapper talentMapper, TalentLogMapper logMapper,
                         TalentPolicyMapper policyMapper, LeaseEmployeeMapper employeeMapper,
                         RentRuleService rentRuleService) {
        this.talentMapper = talentMapper;
        this.logMapper = logMapper;
        this.policyMapper = policyMapper;
        this.employeeMapper = employeeMapper;
        this.rentRuleService = rentRuleService;
    }

    public List<Map<String, Object>> list(Integer status, String keyword) {
        QueryWrapper<TalentInfo> wrapper = new QueryWrapper<>();
        if (status != null) {
            wrapper.eq("verify_status", status);
        }
        wrapper.orderByAsc("verify_status").orderByDesc("apply_date");
        List<TalentInfo> talents = talentMapper.selectList(wrapper);
        Map<String, LeaseEmployee> empMap = employeeMapper.selectList(null).stream()
                .collect(Collectors.toMap(LeaseEmployee::getEmpId, e -> e));
        int currentYear = LocalDate.now().getYear();
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;

        List<Map<String, Object>> rows = new ArrayList<>();
        for (TalentInfo t : talents) {
            LeaseEmployee emp = empMap.get(t.getEmpId());
            if (kw != null) {
                String dept = emp == null ? "" : emp.getDept();
                boolean hit = t.getEmpId().contains(kw) || t.getEmpName().contains(kw)
                        || dept.contains(kw)
                        || (t.getMajor() != null && t.getMajor().contains(kw))
                        || (t.getGradSchool() != null && t.getGradSchool().contains(kw));
                if (!hit) {
                    continue;
                }
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("talentId", t.getTalentId());
            row.put("empId", t.getEmpId());
            row.put("empName", t.getEmpName());
            row.put("gender", t.getGender());
            row.put("dept", emp == null ? "-" : emp.getDept());
            row.put("hireDate", emp == null ? null : emp.getHireDate());
            row.put("titleLevel", t.getTitleLevel());
            row.put("education", t.getEducation());
            row.put("gradSchool", t.getGradSchool());
            row.put("major", t.getMajor());
            row.put("talentLevel", t.getTalentLevel());
            row.put("talentLevelText", rentRuleService.levelName(t.getTalentLevel()));
            row.put("hireType", t.getHireType());
            row.put("hireTypeText", t.getHireType() != null && t.getHireType() == 2 ? "引进人才" : "新入职教师");
            row.put("applyDate", t.getApplyDate());
            row.put("verifyStatus", t.getVerifyStatus());
            row.put("verifyStatusText", statusText(t.getVerifyStatus()));
            row.put("verifyBy", t.getVerifyBy());
            row.put("verifyTime", t.getVerifyTime());
            row.put("verifyRemark", t.getVerifyRemark());
            row.put("subsidy", t.getSubsidy());
            row.put("contractYears", t.getContractYears());
            row.put("age", t.getBirthYear() == null ? null : currentYear - t.getBirthYear());
            rows.add(row);
        }
        return rows;
    }

    public Map<String, Object> detail(String empId) {
        TalentInfo talent = talentMapper.selectOne(new QueryWrapper<TalentInfo>().eq("emp_id", empId));
        if (talent == null) {
            throw new BusinessException("未查询到 " + empId + " 的人才资格档案");
        }
        LeaseEmployee emp = employeeMapper.selectById(empId);
        TalentPolicy policy = talent.getTalentLevel() == null ? null
                : policyMapper.selectById(talent.getTalentLevel());
        List<TalentLog> logs = logMapper.selectList(new QueryWrapper<TalentLog>()
                .eq("emp_id", empId).orderByDesc("log_time"));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("talent", talent);
        result.put("employee", emp);
        result.put("policy", policy);
        result.put("logs", logs);
        result.put("talentLevelText", rentRuleService.levelName(talent.getTalentLevel()));
        result.put("statusText", statusText(talent.getVerifyStatus()));
        result.put("age", talent.getBirthYear() == null ? null
                : LocalDate.now().getYear() - talent.getBirthYear());
        return result;
    }

    @Transactional
    public Map<String, Object> verify(String empId, VerifyRequest request) {
        com.ustb.asset.common.auth.Permission.checkManager();   // 仅管理人员可核验人才资格
        TalentInfo talent = talentMapper.selectOne(new QueryWrapper<TalentInfo>().eq("emp_id", empId));
        if (talent == null) {
            throw new BusinessException("人才档案不存在，无法核验");
        }
        if (talent.getVerifyStatus() == null || talent.getVerifyStatus() != 0) {
            throw new BusinessException("该申请已完成核验，无需重复操作");
        }
        if (request == null || request.pass() == null) {
            throw new BusinessException("请选择核验结论");
        }
        String remark = request.remark() == null ? "" : request.remark().trim();
        if (!request.pass() && remark.length() < 5) {
            throw new BusinessException("驳回时必须填写不少于 5 个字的核验意见");
        }
        com.ustb.asset.common.auth.LoginUserInfo user = com.ustb.asset.common.auth.LoginContext.get();
        String operator = user == null ? "系统管理员" : user.empName();

        int newStatus = request.pass() ? 1 : 2;
        talent.setVerifyStatus(newStatus);
        talent.setVerifyBy(operator);
        talent.setVerifyTime(LocalDateTime.now());
        talent.setVerifyRemark(remark.isEmpty()
                ? "经核验申报材料真实有效，符合" + rentRuleService.levelName(talent.getTalentLevel()) + "认定条件。"
                : remark);
        talentMapper.updateById(talent);

        TalentLog log = new TalentLog();
        log.setEmpId(empId);
        log.setAction("人才资格核验");
        log.setResult(request.pass() ? "通过" : "驳回");
        log.setOperator(operator);
        log.setLogTime(LocalDateTime.now());
        log.setRemark(talent.getVerifyRemark());
        logMapper.insert(log);

        return detail(empId);
    }

    public List<TalentPolicy> policies() {
        return policyMapper.selectList(new QueryWrapper<TalentPolicy>().orderByAsc("priority"));
    }

    private String statusText(Integer status) {
        if (status == null) {
            return "待审核";
        }
        return switch (status) {
            case 1 -> "已通过";
            case 2 -> "已驳回";
            default -> "待审核";
        };
    }
}
