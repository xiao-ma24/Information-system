package com.ustb.asset.common.selfcheck.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.*;

/**
 * 系统自审查服务
 * <p>
 * 在用户「提交申请之前」把能查出来的问题一次性列出来，
 * 而不是等提交后被后端逐条打回。
 * <p>
 * 覆盖四类申请：
 * <ul>
 *   <li>场地借用：容量、时段、冲突、状态、部门</li>
 *   <li>设备借用：资产状态、借期、校外限制</li>
 *   <li>工位分配：容量、占用、部门</li>
 *   <li>用房分配：占用、超标、部门</li>
 * </ul>
 * <p>
 * 每个问题包含：级别（error 拦死 / warn 提醒）、字段、说明。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SelfCheckService {

    private final JdbcTemplate jdbc;

    /** 问题级别 */
    public static final String ERROR = "error";     // 必须修正，否则不能提交
    public static final String WARN = "warn";       // 可以提交，但需知悉

    /** 单条问题 */
    public record Issue(String level, String field, String message) {
        public static Issue error(String field, String message) {
            return new Issue(ERROR, field, message);
        }

        public static Issue warn(String field, String message) {
            return new Issue(WARN, field, message);
        }
    }

    /** 检查结果 */
    public Map<String, Object> result(List<Issue> issues) {
        List<Map<String, Object>> list = new ArrayList<>();
        int err = 0, warn = 0;
        for (Issue i : issues) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("level", i.level());
            m.put("field", i.field());
            m.put("message", i.message());
            list.add(m);
            if (ERROR.equals(i.level())) {
                err++;
            } else {
                warn++;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pass", err == 0);
        out.put("errorCount", err);
        out.put("warnCount", warn);
        out.put("issues", list);
        return out;
    }

    // ========================================================================
    //  场地借用自审查
    // ========================================================================

    /**
     * @param roomId     场地编号
     * @param empId      申请人工号
     * @param borrowDate 借用日期
     * @param timeStart  开始时间 HH:mm:ss
     * @param timeEnd    结束时间 HH:mm:ss
     * @param personNum  使用人数
     */
    public List<Issue> checkVenue(String roomId, String empId, LocalDate borrowDate,
                                  String timeStart, String timeEnd, Integer personNum) {
        List<Issue> issues = new ArrayList<>();

        // ---- 场地 ----
        if (!StringUtils.hasText(roomId)) {
            issues.add(Issue.error("roomId", "请选择要借用的场地"));
            return issues;
        }
        Map<String, Object> room;
        try {
            room = jdbc.queryForMap(
                    "SELECT room_id, room_name, capacity, room_status, room_type, org_id, " +
                    "       equip_desc FROM aca_room WHERE room_id = ?", roomId);
        } catch (Exception e) {
            issues.add(Issue.error("roomId", "场地不存在，请重新选择"));
            return issues;
        }

        String roomName = String.valueOf(room.get("room_name")).trim();
        String roomStatus = String.valueOf(room.get("room_status"));
        Integer capacity = room.get("capacity") == null ? null
                : ((Number) room.get("capacity")).intValue();

        // 场地类型
        if (!"04".equals(String.valueOf(room.get("room_type")))) {
            issues.add(Issue.error("roomId", "所选空间不是教学场地，无法借用"));
        }

        // 场地状态
        switch (roomStatus) {
            case "03" -> issues.add(Issue.error("roomId", roomName + " 正在维修，暂不可借用"));
            case "04" -> issues.add(Issue.error("roomId", roomName + " 已停用，暂不可借用"));
            default -> { }
        }

        // ---- 容量（核心规则）----
        if (personNum != null && capacity != null && capacity > 0) {
            if (personNum > capacity) {
                int over = personNum - capacity;
                issues.add(Issue.error("personNum", String.format(
                        "当前申请有问题：使用人数 %d 人超过「%s」的容量上限 %d 人（超出 %d 人）。"
                                + "请减少人数或改选更大的场地。",
                        personNum, roomName, capacity, over)));
            } else if (personNum > capacity * 0.8) {
                issues.add(Issue.warn("personNum", String.format(
                        "使用人数 %d 人已达到 %s 容量的 %d%%，场馆会较为拥挤",
                        personNum, roomName, (int) (personNum * 100.0 / capacity))));
            }
        }

        // ---- 申请人 ----
        if (StringUtils.hasText(empId)) {
            List<Map<String, Object>> emps = jdbc.queryForList(
                    "SELECT emp_id, emp_name, employee_status, org_id, " +
                    "       (SELECT COUNT(*) FROM ast_borrow WHERE emp_id = ? " +
                    "         AND audit_status = '2' " +
                    "         AND borrow_date >= DATE_SUB(CURDATE(), INTERVAL 30 DAY)) AS reject30 " +
                    "FROM ast_employee WHERE emp_id = ?",
                    empId, empId);
            if (emps.isEmpty()) {
                issues.add(Issue.error("empId", "申请人不存在"));
            } else {
                Map<String, Object> e = emps.get(0);
                if (!"1".equals(String.valueOf(e.get("employee_status")))) {
                    issues.add(Issue.error("empId", "申请人已离职或调出，不可申请"));
                }
                int reject30 = ((Number) e.get("reject30")).intValue();
                if (reject30 >= 2) {
                    issues.add(Issue.warn("empId", String.format(
                            "您近 30 天内有 %d 次借用申请被驳回，请确认申请信息完整准确", reject30)));
                }
            }
        }

        // ---- 日期 ----
        if (borrowDate == null) {
            issues.add(Issue.error("borrowDate", "请选择借用日期"));
        } else {
            LocalDate today = LocalDate.now();
            if (borrowDate.isBefore(today)) {
                issues.add(Issue.error("borrowDate", "借用日期不能早于今天"));
            } else if (borrowDate.isAfter(today.plusDays(90))) {
                issues.add(Issue.error("borrowDate", "只能预约未来 90 天内的场地"));
            }
        }

        // ---- 时段 ----
        if (!StringUtils.hasText(timeStart) || !StringUtils.hasText(timeEnd)) {
            issues.add(Issue.error("timeRange", "请选择借用时段"));
        } else {
            String ts = normalizeTime(timeStart);
            String te = normalizeTime(timeEnd);
            if (ts.compareTo(te) >= 0) {
                issues.add(Issue.error("timeRange", "结束时间必须晚于开始时间"));
            } else {
                // 教学时段限制
                if (ts.compareTo("07:00:00") < 0 || te.compareTo("22:30:00") > 0) {
                    issues.add(Issue.error("timeRange", "借用时段限 07:00 - 22:30（教学楼开放时间）"));
                }
                // 时长
                long minutes = durationMinutes(ts, te);
                if (minutes > 240) {
                    issues.add(Issue.error("timeRange", String.format(
                            "单次借用最长 4 小时，当前申请 %d 小时 %d 分钟",
                            minutes / 60, minutes % 60)));
                }

                // ---- 时段冲突 ----
                if (borrowDate != null) {
                    List<Map<String, Object>> conflicts = jdbc.queryForList(
                            "SELECT time_start, time_end, emp_id FROM ast_borrow " +
                            "WHERE room_id = ? AND borrow_date = ? AND audit_status IN ('0','1') " +
                            "  AND time_start < ? AND time_end > ?",
                            roomId, borrowDate, te, ts);
                    for (Map<String, Object> c : conflicts) {
                        String cs = String.valueOf(c.get("time_start"));
                        String ce = String.valueOf(c.get("time_end"));
                        boolean self = empId != null && empId.equals(c.get("emp_id"));
                        if (self) {
                            issues.add(Issue.error("timeRange", String.format(
                                    "%s 已被您自己预约（%s - %s），请勿重复申请",
                                    roomName, sub(cs), sub(ce))));
                        } else {
                            issues.add(Issue.error("timeRange", String.format(
                                    "%s 该时段已被预约（%s - %s），请选择其他时段",
                                    roomName, sub(cs), sub(ce))));
                        }
                    }
                }
            }
        }

        return issues;
    }

    // ========================================================================
    //  设备借用自审查
    // ========================================================================

    public List<Issue> checkAsset(String assetId, String empId, LocalDate borrowDate,
                                  LocalDate dueDate, boolean offsite) {
        List<Issue> issues = new ArrayList<>();

        if (!StringUtils.hasText(assetId)) {
            issues.add(Issue.error("assetId", "请选择要借用的设备"));
            return issues;
        }

        Map<String, Object> asset;
        try {
            asset = jdbc.queryForMap(
                    "SELECT asset_name, asset_no, asset_status, orig_value FROM ast_asset " +
                    "WHERE asset_id = ?", assetId);
        } catch (Exception e) {
            issues.add(Issue.error("assetId", "设备不存在，请重新选择"));
            return issues;
        }

        String assetName = String.valueOf(asset.get("asset_name"));
        String status = String.valueOf(asset.get("asset_status"));

        if ("3".equals(status) || "4".equals(status)) {
            issues.add(Issue.error("assetId", assetName + " 已报废或处置，不能借出"));
        } else if (!"1".equals(status)) {
            issues.add(Issue.error("assetId", assetName + " 当前不可借（状态：" + status + "）"));
        }

        // 是否已有未归还
        Integer pending = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ast_asset_borrow WHERE asset_id = ? " +
                "AND audit_status IN ('0','1','2') AND return_date IS NULL",
                Integer.class, assetId);
        if (pending != null && pending > 0) {
            issues.add(Issue.error("assetId", assetName + " 已有未完成的借用记录，无法重复申请"));
        }

        // 申请人
        if (StringUtils.hasText(empId)) {
            List<Map<String, Object>> e = jdbc.queryForList(
                    "SELECT employee_status FROM ast_employee WHERE emp_id = ?", empId);
            if (e.isEmpty()) {
                issues.add(Issue.error("empId", "申请人不存在"));
            } else if (!"1".equals(String.valueOf(e.get(0).get("employee_status")))) {
                issues.add(Issue.error("empId", "申请人已离职或调出，不可借用"));
            }
        }

        // 日期
        LocalDate today = LocalDate.now();
        if (borrowDate == null) {
            issues.add(Issue.error("borrowDate", "请选择借出日期"));
        } else if (borrowDate.isBefore(today)) {
            issues.add(Issue.error("borrowDate", "借出日期不能早于今天"));
        }

        if (dueDate == null) {
            issues.add(Issue.error("dueDate", "请选择应还日期"));
        } else if (borrowDate != null) {
            if (!dueDate.isAfter(borrowDate)) {
                issues.add(Issue.error("dueDate", "应还日期必须晚于借出日期"));
            } else {
                long days = java.time.temporal.ChronoUnit.DAYS.between(borrowDate, dueDate);
                if (offsite && days > 90) {
                    issues.add(Issue.error("dueDate", String.format(
                            "校外借用最长期限 90 天，当前申请 %d 天", days)));
                } else if (!offsite && days > 180) {
                    issues.add(Issue.error("dueDate", String.format(
                            "校内借用最长期限 180 天，当前申请 %d 天", days)));
                }
            }
        }

        return issues;
    }

    // ========================================================================
    //  工位 / 用房分配自审查
    // ========================================================================

    /**
     * @param roomId 房间
     * @param empId  人员
     * @param isJob  true=工位，false=用房
     */
    public List<Issue> checkAssign(String roomId, String empId, boolean isJob) {
        List<Issue> issues = new ArrayList<>();
        String label = isJob ? "工位" : "办公用房";

        if (!StringUtils.hasText(roomId)) {
            issues.add(Issue.error("roomId", "请选择" + label));
            return issues;
        }
        if (!StringUtils.hasText(empId)) {
            issues.add(Issue.error("empId", "请选择分配给哪位人员"));
            return issues;
        }

        Map<String, Object> room;
        try {
            room = jdbc.queryForMap(
                    "SELECT room_name, room_type, room_status, org_id, capacity, parent_room_id " +
                    "FROM aca_room WHERE room_id = ?", roomId);
        } catch (Exception e) {
            issues.add(Issue.error("roomId", label + "不存在"));
            return issues;
        }

        String roomName = String.valueOf(room.get("room_name"));

        // 类型
        String expectType = isJob ? "02" : "01";
        if (!expectType.equals(String.valueOf(room.get("room_type")))) {
            issues.add(Issue.error("roomId", roomName + " 不是" + label + "，无法分配"));
        }

        // 占用
        Integer used = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ast_space_usage WHERE room_id = ? AND end_date IS NULL",
                Integer.class, roomId);
        if (used != null && used > 0) {
            if (isJob) {
                issues.add(Issue.error("roomId", roomName + " 当前已被占用，请先释放"));
            } else {
                issues.add(Issue.error("roomId", roomName + " 当前已被占用，请先释放"));
            }
        }

        // 工位：所属办公室容量
        if (isJob && room.get("parent_room_id") != null) {
            String parentId = String.valueOf(room.get("parent_room_id"));
            try {
                Map<String, Object> parent = jdbc.queryForMap(
                        "SELECT room_name, capacity FROM aca_room WHERE room_id = ?", parentId);
                Integer cap = parent.get("capacity") == null ? null
                        : ((Number) parent.get("capacity")).intValue();
                if (cap != null && cap > 0) {
                    Integer configured = jdbc.queryForObject(
                            "SELECT COUNT(*) FROM aca_room WHERE parent_room_id = ?", Integer.class, parentId);
                    if (configured != null && configured >= cap) {
                        issues.add(Issue.error("roomId", String.format(
                                "所属办公室「%s」座位上限 %d 个，已配置 %d 个，无法再增加",
                                parent.get("room_name"), cap, configured)));
                    }
                }
            } catch (Exception ignored) {
                // 上级房间不存在时不阻断
            }
        }

        // 人员
        Map<String, Object> emp;
        try {
            emp = jdbc.queryForMap(
                    "SELECT emp_name, employee_status, org_id FROM ast_employee WHERE emp_id = ?", empId);
        } catch (Exception e) {
            issues.add(Issue.error("empId", "人员不存在"));
            return issues;
        }
        if (!"1".equals(String.valueOf(emp.get("employee_status")))) {
            issues.add(Issue.error("empId", emp.get("emp_name") + " 已离职或调出，无法分配"));
        }

        // 用房：一人只能一间
        if (!isJob) {
            Integer mine = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ast_space_usage u JOIN aca_room r ON r.room_id = u.room_id " +
                    "WHERE u.emp_id = ? AND u.end_date IS NULL AND r.room_type = '01'",
                    Integer.class, empId);
            if (mine != null && mine > 0) {
                issues.add(Issue.error("empId", emp.get("emp_name")
                        + " 已有一间办公用房，按规定一人只能分配一间"));
            }
        }

        // 部门归属
        String roomOrg = room.get("org_id") == null ? null : String.valueOf(room.get("org_id"));
        String empOrg = emp.get("org_id") == null ? null : String.valueOf(emp.get("org_id"));
        if (StringUtils.hasText(roomOrg) && StringUtils.hasText(empOrg)) {
            String collegeA = collegeOf(roomOrg);
            String collegeB = collegeOf(empOrg);
            if (collegeA != null && !collegeA.equals(collegeB)) {
                issues.add(Issue.error("empId", String.format(
                        "部门不匹配：%s 归口「%s」，而 %s 属于「%s」，不能跨部门分配",
                        roomName, deptName(collegeA), emp.get("emp_name"), deptName(collegeB))));
            }
        }

        return issues;
    }

    // ========================================================================
    //  工具
    // ========================================================================

    /** 向上找父节点为校级的那一层，即二级单位 */
    private String collegeOf(String orgId) {
        String cur = orgId;
        Set<String> visited = new HashSet<>();
        while (cur != null && visited.add(cur)) {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT org_id, parent_id, dept_type FROM ast_organization WHERE org_id = ?", cur);
            if (rows.isEmpty()) {
                return cur;
            }
            Map<String, Object> o = rows.get(0);
            Object parentId = o.get("parent_id");
            if (parentId == null) {
                return String.valueOf(o.get("org_id"));
            }
            List<Map<String, Object>> p = jdbc.queryForList(
                    "SELECT dept_type FROM ast_organization WHERE org_id = ?", parentId);
            if (!p.isEmpty() && p.get(0).get("dept_type") != null
                    && ((Number) p.get(0).get("dept_type")).intValue() == 1) {
                return String.valueOf(o.get("org_id"));
            }
            cur = String.valueOf(parentId);
        }
        return orgId;
    }

    private String deptName(String orgId) {
        List<String> r = jdbc.queryForList(
                "SELECT dept_name FROM ast_organization WHERE org_id = ?", String.class, orgId);
        return r.isEmpty() ? orgId : r.get(0);
    }

    /** HH:mm 补成 HH:mm:ss */
    private String normalizeTime(String t) {
        if (t == null) return "00:00:00";
        if (t.length() == 5) return t + ":00";
        return t;
    }

    private String sub(String t) {
        return t == null ? "-" : (t.length() >= 5 ? t.substring(0, 5) : t);
    }

    private long durationMinutes(String ts, String te) {
        try {
            java.time.LocalTime a = java.time.LocalTime.parse(ts.length() == 5 ? ts + ":00" : ts);
            java.time.LocalTime b = java.time.LocalTime.parse(te.length() == 5 ? te + ":00" : te);
            return java.time.Duration.between(a, b).toMinutes();
        } catch (Exception e) {
            return 0;
        }
    }
}