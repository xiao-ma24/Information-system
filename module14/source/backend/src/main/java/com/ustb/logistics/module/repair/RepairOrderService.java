package com.ustb.logistics.module.repair;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.util.CodeGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class RepairOrderService {

    /** 状态：0 待受理 / 1 处理中 / 2 已完成 / 3 已取消 */
    private static final int PENDING = 0;
    private static final int DOING = 1;
    private static final int DONE = 2;
    private static final int CANCELLED = 3;

    private final RepairOrderRepository repo;
    private final CodeGenerator codeGenerator;

    public RepairOrderService(RepairOrderRepository repo, CodeGenerator codeGenerator) {
        this.repo = repo;
        this.codeGenerator = codeGenerator;
    }

    public PageResult<Map<String, Object>> list(String orderNo, Integer status, Long reporterId,
                                                String deptScope, Long me,
                                                String dateFrom, String dateTo,
                                                Integer page, Integer size) {
        int p = (page == null || page < 1) ? 1 : page;
        int s = (size == null || size < 1 || size > 100) ? 10 : size;
        long total = repo.count(orderNo, status, reporterId, deptScope, me, dateFrom, dateTo);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : repo.page(orderNo, status, reporterId, deptScope, me, dateFrom, dateTo, (p - 1) * s, s);
        return PageResult.of(rows, total, p, s);
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> row = repo.findById(id);
        if (row == null) {
            throw new BizException(404, "报修工单不存在：" + id);
        }
        return row;
    }

    @Transactional
    public Map<String, Object> create(Long reporterId, String location, String faultType,
                                      String description, Integer urgency) {
        if (reporterId == null) {
            throw new BizException("报修人不能为空");
        }
        if (location == null || location.isBlank()) {
            throw new BizException("报修地点不能为空");
        }
        if (description == null || description.isBlank()) {
            throw new BizException("故障描述不能为空");
        }
        String orderNo = codeGenerator.next("BX");
        repo.insert(reporterId, orderNo, location.trim(), faultType, description.trim(), urgency);
        Map<String, Object> created = repo.page(orderNo, null, null, null, null, null, null, 0, 1).stream().findFirst()
                .orElseThrow(() -> new BizException(500, "工单已写入但查询失败"));
        return created;
    }

    @Transactional
    public Map<String, Object> changeStatus(Long id, Integer status, Long handlerId,
                                            String handleResult, String cancelReason) {
        Map<String, Object> row = detail(id);
        int current = ((Number) row.get("repair_status")).intValue();
        if (current == DONE || current == CANCELLED) {
            throw new BizException("工单已完成或已取消，不能再变更状态");
        }
        if (status == null) {
            throw new BizException("目标状态不能为空");
        }
        switch (status) {
            case DOING -> {
                if (handlerId == null) {
                    throw new BizException("受理工单时必须指定处理人");
                }
                repo.accept(id, handlerId);
            }
            case DONE -> {
                if (handleResult == null || handleResult.isBlank()) {
                    throw new BizException("完成工单时必须填写处理结果");
                }
                repo.finish(id, handleResult.trim());
            }
            case CANCELLED -> {
                if (cancelReason == null || cancelReason.isBlank()) {
                    throw new BizException("取消工单时必须填写原因");
                }
                repo.cancel(id, cancelReason.trim());
            }
            case PENDING -> throw new BizException("不能把工单改回待受理");
            default -> throw new BizException("不支持的状态值：" + status);
        }
        return detail(id);
    }

    public List<Map<String, Object>> statistics(Long reporterId, String deptScope, Long me) {
        return repo.statistics(reporterId, deptScope, me);
    }

    public List<Map<String, Object>> statisticsByFaultType(Long reporterId, String deptScope, Long me) {
        return repo.statisticsByFaultType(reporterId, deptScope, me);
    }
}
