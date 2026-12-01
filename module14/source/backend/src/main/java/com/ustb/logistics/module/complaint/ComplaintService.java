package com.ustb.logistics.module.complaint;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.util.CodeGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 投诉服务。
 *
 * 状态：0 待受理 → 1 处理中 → 2 已办结
 * 每次状态变化都写一条 lg_complaint_trace，形成可展示的流转时间轴。
 */
@Service
public class ComplaintService {

    private static final int PENDING = 0;
    private static final int DOING = 1;
    private static final int CLOSED = 2;

    private final ComplaintRepository repo;
    private final CodeGenerator codeGenerator;

    public ComplaintService(ComplaintRepository repo, CodeGenerator codeGenerator) {
        this.repo = repo;
        this.codeGenerator = codeGenerator;
    }

    public List<Map<String, Object>> list(Integer status, String type, Long complainantId,
                                          Long handlerId, String dateFrom, String dateTo) {
        return repo.list(status, type, complainantId, handlerId, dateFrom, dateTo);
    }

    /** 详情 + 流转记录 */
    public Map<String, Object> detail(Long id) {
        Map<String, Object> row = repo.findById(id);
        if (row == null) {
            throw new BizException(404, "投诉工单不存在：" + id);
        }
        Map<String, Object> out = new LinkedHashMap<>(row);
        out.put("traces", repo.traces(id));
        return out;
    }

    public Map<String, Object> statistics() {
        return repo.statistics();
    }

    @Transactional
    public Map<String, Object> create(Long complainantId, String target, String type, Long fileId) {
        if (target == null || target.isBlank()) {
            throw new BizException("请填写投诉对象");
        }
        if (type == null || type.isBlank()) {
            throw new BizException("请选择投诉类型");
        }
        if (fileId == null) {
            throw new BizException("投诉必须附上正文或证据文件");
        }
        String no = codeGenerator.next("TS");
        repo.insert(no, complainantId, target.trim(), "待分派", type, fileId);
        Long id = repo.findIdByNo(no);
        repo.addTrace(id, "CREATE", null, PENDING, complainantId, "提交投诉");
        return detail(id);
    }

    /** 分派：办公室指定责任部门与处理人 → 处理中 */
    @Transactional
    public Map<String, Object> assign(Long id, Long operatorId, String dept, Long handlerId) {
        Map<String, Object> row = detail(id);
        int status = ((Number) row.get("complaint_status")).intValue();
        if (status != PENDING) {
            throw new BizException("只有待受理的投诉才能分派");
        }
        if (dept == null || dept.isBlank()) {
            throw new BizException("请选择责任部门");
        }
        if (handlerId == null) {
            throw new BizException("请指定处理人");
        }
        repo.assign(id, dept.trim(), handlerId);
        repo.addTrace(id, "ASSIGN", PENDING, DOING, operatorId, "分派至 " + dept.trim());
        return detail(id);
    }

    /** 办结：处理人本人或办公室 */
    @Transactional
    public Map<String, Object> close(Long id, Long operatorId, String result) {
        Map<String, Object> row = detail(id);
        int status = ((Number) row.get("complaint_status")).intValue();
        if (status != DOING) {
            throw new BizException("只有处理中的投诉才能办结");
        }
        if (result == null || result.isBlank()) {
            throw new BizException("办结时必须填写处理结果");
        }
        repo.close(id, result.trim());
        repo.addTrace(id, "CLOSE", DOING, CLOSED, operatorId, result.trim());
        return detail(id);
    }
}
