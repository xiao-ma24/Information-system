package com.ustb.asset.common.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 操作日志服务
 * <p>
 * 对应设计报告各 PDL 中的「写入操作日志」步骤。
 * 用 JdbcTemplate 直接写 ast_operation_log 表，不依赖实体类。
 * <p>
 * 设计原则：日志写失败不能影响主业务，所以所有异常都在内部吃掉并打 warn。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    /** 操作类型常量 */
    public static final String OP_INSERT = "1新增";
    public static final String OP_UPDATE = "2修改";
    public static final String OP_DELETE = "3逻辑删除";
    public static final String OP_RELEASE = "4释放";
    public static final String OP_ASSIGN = "5分配";
    public static final String OP_AUDIT = "6审核";
    public static final String OP_CALC = "7计费";
    public static final String OP_PAY = "8缴费";

    /**
     * 写一条操作日志。
     *
     * @param empId    操作人工号
     * @param operType 操作类型，用上面的常量
     * @param tableName 被操作的表名
     * @param recordId 记录主键（可为空）
     * @param content  操作说明
     */
    public void log(String empId, String operType, String tableName,
                    Object recordId, String content) {
        try {
            String sql = "INSERT INTO ast_operation_log " +
                    "(emp_id, oper_type, table_name, record_id, content, operated_at, ip_addr) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?)";
            jdbcTemplate.update(sql,
                    empId == null ? "system" : empId,
                    operType,
                    tableName,
                    recordId == null ? null : String.valueOf(recordId),
                    content != null && content.length() > 1000
                            ? content.substring(0, 1000) : content,
                    LocalDate.now(),
                    currentIp());
        } catch (Exception e) {
            // 日志失败不影响业务
            log.warn("写操作日志失败：{} | {} {} {}", empId, operType, tableName, content);
        }
    }

    /** 分页查询操作日志 */
    public Map<String, Object> page(Integer pageNum, Integer pageSize,
                                    String empId, String operType, String tableName) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (empId != null && !empId.isBlank()) {
            where.append(" AND emp_id = ?");
            args.add(empId);
        }
        if (operType != null && !operType.isBlank()) {
            where.append(" AND oper_type = ?");
            args.add(operType);
        }
        if (tableName != null && !tableName.isBlank()) {
            where.append(" AND table_name = ?");
            args.add(tableName);
        }

        Integer total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ast_operation_log" + where, Integer.class, args.toArray());

        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 20 : pageSize;
        int offset = (pn - 1) * ps;

        List<Object> qargs = new ArrayList<>(args);
        qargs.add(ps);
        qargs.add(offset);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT log_id, emp_id, oper_type, table_name, record_id, content, " +
                "       operated_at, ip_addr FROM ast_operation_log" + where +
                " ORDER BY log_id DESC LIMIT ? OFFSET ?", qargs.toArray());

        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("logId", r.get("log_id"));
            m.put("empId", r.get("emp_id"));
            m.put("operType", r.get("oper_type"));
            m.put("tableName", r.get("table_name"));
            m.put("recordId", r.get("record_id"));
            m.put("content", r.get("content"));
            m.put("operatedAt", r.get("operated_at"));
            m.put("ipAddr", r.get("ip_addr"));
            records.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("records", records);
        return out;
    }

    /** 操作类型下拉选项 */
    public List<Map<String, Object>> operTypes() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String t : List.of(OP_INSERT, OP_UPDATE, OP_DELETE, OP_RELEASE,
                                OP_ASSIGN, OP_AUDIT, OP_CALC, OP_PAY)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", t.substring(0, 1));
            m.put("name", t);
            out.add(m);
        }
        return out;
    }

    private String currentIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return null;
            }
            HttpServletRequest req = attrs.getRequest();
            String ip = req.getHeader("X-Forwarded-For");
            if (ip == null || ip.isBlank()) {
                ip = req.getRemoteAddr();
            }
            return ip != null && ip.length() > 50 ? ip.substring(0, 50) : ip;
        } catch (Exception e) {
            return null;
        }
    }
}