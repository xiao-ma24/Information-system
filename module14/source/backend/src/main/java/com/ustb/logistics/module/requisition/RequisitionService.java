package com.ustb.logistics.module.requisition;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.util.CodeGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RequisitionService {

    /** 0 待审批 / 1 已批准 / 2 已生成最终单（终态）/ 3 已驳回 / 4 已取消 */
    private static final int DRAFT = 0;
    private static final int APPROVED = 1;
    private static final int FINALIZED = 2;
    private static final int REJECTED = 3;

    private final RequisitionRepository repo;
    private final CodeGenerator codeGenerator;

    public RequisitionService(RequisitionRepository repo, CodeGenerator codeGenerator) {
        this.repo = repo;
        this.codeGenerator = codeGenerator;
    }

    public PageResult<Map<String, Object>> list(Integer status, Long applicantId, String department,
                                                String dateFrom, String dateTo,
                                                Integer page, Integer size) {
        int p = (page == null || page < 1) ? 1 : page;
        int s = (size == null || size < 1 || size > 100) ? 10 : size;
        long total = repo.count(status, applicantId, department, dateFrom, dateTo);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : repo.page(status, applicantId, department, dateFrom, dateTo, (p - 1) * s, s);
        return PageResult.of(rows, total, p, s);
    }

    /** 主单 + 明细 */
    public Map<String, Object> detail(Long id) {
        Map<String, Object> head = repo.findById(id);
        if (head == null) {
            throw new BizException(404, "申领单不存在：" + id);
        }
        Map<String, Object> result = new LinkedHashMap<>(head);
        result.put("items", repo.findItems(id));
        return result;
    }

    @Transactional
    public Map<String, Object> create(Long applicantId, String department, String purpose,
                                      List<ItemReq> items) {
        if (applicantId == null) {
            throw new BizException("申领人不能为空");
        }
        if (department == null || department.isBlank()) {
            throw new BizException("申领部门不能为空");
        }
        if (purpose == null || purpose.isBlank()) {
            throw new BizException("申领用途不能为空");
        }
        if (items == null || items.isEmpty()) {
            throw new BizException("至少要有一条申领明细");
        }
        for (ItemReq it : items) {
            if (it.itemId() == null) {
                throw new BizException("明细缺少物品编号");
            }
            if (it.quantity() == null || it.quantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException("申领数量必须大于 0");
            }
        }

        String no = codeGenerator.next("SY");
        repo.insertMain(no, applicantId, department.trim(), purpose.trim());
        Long id = repo.findIdByNo(no);
        if (id == null) {
            throw new BizException(500, "申领单写入后未能取到编号");
        }
        for (ItemReq it : items) {
            repo.insertItem(id, it.itemType() == null ? 1 : it.itemType(), it.itemId(), it.quantity());
        }
        return detail(id);
    }

    @Transactional
    public Map<String, Object> approve(Long id, Long approverId, Boolean pass, String reason) {
        Map<String, Object> row = mustExist(id);
        int status = ((Number) row.get("requisition_status")).intValue();
        if (status != DRAFT) {
            throw new BizException("只有待审批的申领单才能审批，当前状态：" + status);
        }
        if (approverId == null) {
            throw new BizException("审批人不能为空");
        }
        if (pass == null) throw new BizException("请选择审批结果");
        if (!pass && (reason == null || reason.isBlank())) throw new BizException("驳回时必须填写理由");
        if (pass) repo.approve(id, approverId);
        else repo.reject(id, approverId, reason.trim());
        return detail(id);
    }

    @Transactional
    public Map<String, Object> planCheck(Long id, Long checkBy, boolean pass, String remark) {
        Map<String, Object> row = mustExist(id);
        int status = ((Number) row.get("requisition_status")).intValue();
        int planStatus = ((Number) row.get("plan_check_status")).intValue();
        int budgetStatus = ((Number) row.get("budget_check_status")).intValue();
        if (status != APPROVED) {
            throw new BizException("只有已批准的申领单才能做计划核对");
        }
        if (planStatus != 0) {
            throw new BizException("该申领单已做过计划核对");
        }
        if (checkBy == null) {
            throw new BizException("核对人不能为空");
        }
        repo.planCheck(id, checkBy, pass ? 1 : 2, remark);
        if (pass && budgetStatus == 1) repo.finalize(id);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> budgetCheck(Long id, Long checkBy, boolean pass, String remark) {
        Map<String, Object> row = mustExist(id);
        int planStatus = ((Number) row.get("plan_check_status")).intValue();
        int budgetStatus = ((Number) row.get("budget_check_status")).intValue();

        if (budgetStatus != 0) {
            throw new BizException("该申领单已做过预算核对");
        }
        if (checkBy == null) {
            throw new BizException("核对人不能为空");
        }
        repo.budgetCheck(id, checkBy, pass ? 1 : 2, remark);
        // 预算核对通过 = 申领流程终点：生成最终申领单（状态 2），之后移交物资管理组
        if (pass && planStatus == 1) {
            repo.finalize(id);
        }
        return detail(id);
    }

    @Transactional
    public Map<String, Object> cancel(Long id) {
        Map<String, Object> row = mustExist(id);
        int status = ((Number) row.get("requisition_status")).intValue();
        if (status == FINALIZED) {
            throw new BizException("已生成最终申领单，不能再取消");
        }
        if (status == REJECTED) {
            throw new BizException("已驳回的申领单不能取消");
        }
        repo.cancel(id);
        return detail(id);
    }

    private Map<String, Object> mustExist(Long id) {
        Map<String, Object> row = repo.findById(id);
        if (row == null) {
            throw new BizException(404, "申领单不存在：" + id);
        }
        return row;
    }

    public List<Map<String, Object>> statistics() {
        return new ArrayList<>(repo.statistics());
    }

    public List<Map<String, Object>> statisticsByDept() {
        return repo.statisticsByDept();
    }

    /** 申领明细请求体 */
    public record ItemReq(Integer itemType, Long itemId, BigDecimal quantity) {
    }
}
