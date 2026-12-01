package com.ustb.asset.module3_lease.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module3_lease.entity.LeaseEmployee;
import com.ustb.asset.module3_lease.entity.Lease;
import com.ustb.asset.module3_lease.entity.TalentInfo;
import com.ustb.asset.module3_lease.entity.Waitlist;
import com.ustb.asset.module3_lease.mapper.LeaseEmployeeMapper;
import com.ustb.asset.module3_lease.mapper.LeaseMapper;
import com.ustb.asset.module3_lease.mapper.TalentMapper;
import com.ustb.asset.module3_lease.mapper.WaitlistMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class WaitlistService {

    private final WaitlistMapper waitlistMapper;
    private final LeaseEmployeeMapper employeeMapper;
    private final TalentMapper talentMapper;
    private final LeaseMapper leaseMapper;

    public WaitlistService(WaitlistMapper waitlistMapper, LeaseEmployeeMapper employeeMapper,
                           TalentMapper talentMapper, LeaseMapper leaseMapper) {
        this.waitlistMapper = waitlistMapper;
        this.employeeMapper = employeeMapper;
        this.talentMapper = talentMapper;
        this.leaseMapper = leaseMapper;
    }

    public List<Map<String, Object>> list() {
        List<Waitlist> waits = waitlistMapper.selectList(new QueryWrapper<Waitlist>()
                .orderByAsc("wait_status").orderByAsc("apply_date"));
        Map<String, LeaseEmployee> empMap = employeeMapper.selectList(null).stream()
                .collect(Collectors.toMap(LeaseEmployee::getEmpId, e -> e));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Waitlist wait : waits) {
            LeaseEmployee emp = empMap.get(wait.getEmpId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("waitId", wait.getWaitId());
            row.put("empId", wait.getEmpId());
            row.put("empName", emp == null ? "-" : emp.getEmpName());
            row.put("dept", emp == null ? "-" : emp.getDept());
            row.put("applyDate", wait.getApplyDate());
            row.put("hopeFloor", wait.getHopeFloor());
            row.put("hopeType", wait.getHopeType());
            row.put("priority", wait.getPriority());
            row.put("status", wait.getStatus());
            // wait_status 约定：1 排队中，2 已分配，3 已取消
            int st = wait.getStatus() == null ? 1 : wait.getStatus();
            row.put("statusText", st == 1 ? "排队中" : st == 2 ? "已分配"
                    : st == 3 ? "已取消" : "未知");
            row.put("remark", wait.getRemark());
            rows.add(row);
        }
        return rows;
    }

    public Waitlist add(String empId, String remark) {
        if (!StringUtils.hasText(empId)) {
            throw new BusinessException("请输入教师工号");
        }
        LeaseEmployee emp = employeeMapper.selectById(empId.trim());
        if (emp == null) {
            throw new BusinessException("未查询到该工号的教职工信息");
        }
        TalentInfo talent = talentMapper.selectOne(new QueryWrapper<TalentInfo>().eq("emp_id", emp.getEmpId()));
        if (talent == null || talent.getVerifyStatus() == null || talent.getVerifyStatus() != 1) {
            throw new BusinessException("该教师人才资格尚未通过核验，不能进入轮候队列");
        }
        Long active = leaseMapper.selectCount(new QueryWrapper<Lease>()
                .eq("emp_id", emp.getEmpId()).eq("lease_status", 1));
        if (active > 0) {
            throw new BusinessException("该教师名下已有在租周转住房，不能重复轮候");
        }
        Waitlist exist = waitlistMapper.selectOne(new QueryWrapper<Waitlist>()
                .eq("emp_id", emp.getEmpId()).eq("wait_status", "1").last("limit 1"));
        if (exist != null) {
            throw new BusinessException("该教师已在轮候队列中");
        }
        Waitlist wait = new Waitlist();
        wait.setEmpId(emp.getEmpId());
        wait.setEmpName(emp.getEmpName());
        wait.setApplyDate(LocalDate.now());
        wait.setPriority(0);
        wait.setWaitStatus("1");
        wait.setCreateTime(java.time.LocalDateTime.now());
        wait.setRemark(StringUtils.hasText(remark) ? remark.trim() : "提交周转住房申请，等待房源匹配");
        waitlistMapper.insert(wait);
        return wait;
    }
}
