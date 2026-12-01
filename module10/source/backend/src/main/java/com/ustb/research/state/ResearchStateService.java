package com.ustb.research.state;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ResearchStateService {

    private static final Map<String, String> COLLEGE_CODES = Map.of(
            "计算机与通信工程学院", "0101",
            "材料科学与工程学院", "0201",
            "自动化学院", "0301",
            "经济管理学院", "0401",
            "科技史与文化遗产研究院", "0501",
            "能源与环境工程学院", "0601",
            "机械工程学院", "0701",
            "数理学院", "0801",
            "新金属材料国家重点实验室", "0901"
    );

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public ResearchStateService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public Map<String, List<Map<String, Object>>> load() {
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        result.put("projects", readJsonList("rsr_project", "project_id"));
        result.put("achievements", readJsonList("rsr_project_member", "cg_id"));
        result.put("arrivals", readJsonList("rsr_attachment", "arrival_id"));
        result.put("expenses", readJsonList("rsr_project_close", "expense_id"));
        result.put("processRecords", readJsonList("rsr_award", "process_id"));
        result.put("closeoutSubmissions", readCloseout());
        return result;
    }

    private List<Map<String, Object>> readJsonList(String table, String orderBy) {
        List<String> rows = jdbc.queryForList(
                "SELECT meta_json FROM `" + table + "` WHERE meta_json IS NOT NULL ORDER BY `" + orderBy + "`",
                String.class
        );
        return rows.stream().map(this::parseObject).collect(Collectors.toList());
    }

    private List<Map<String, Object>> readCloseout() {
        List<String> rows = jdbc.queryForList(
                "SELECT MIN(CAST(meta_json AS CHAR)) FROM rsr_project_achievement " +
                        "WHERE meta_json IS NOT NULL GROUP BY project_id ORDER BY project_id",
                String.class
        );
        return rows.stream().map(this::parseObject).collect(Collectors.toList());
    }

    private Map<String, Object> parseObject(String json) {
        try {
            return mapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            throw new IllegalStateException("Cannot parse stored state", e);
        }
    }

    @Transactional
    public void save(Map<String, List<Map<String, Object>>> state) {
        List<Map<String, Object>> projects = list(state, "projects");
        List<Map<String, Object>> achievements = list(state, "achievements");
        List<Map<String, Object>> arrivals = list(state, "arrivals");
        List<Map<String, Object>> expenses = list(state, "expenses");
        List<Map<String, Object>> processRecords = list(state, "processRecords");
        List<Map<String, Object>> closeouts = list(state, "closeoutSubmissions");

        jdbc.update("DELETE FROM rsr_project_achievement WHERE meta_json IS NOT NULL");
        jdbc.update("DELETE FROM rsr_award WHERE meta_json IS NOT NULL");
        jdbc.update("DELETE FROM rsr_project_close WHERE meta_json IS NOT NULL");
        jdbc.update("DELETE FROM rsr_attachment WHERE meta_json IS NOT NULL");
        jdbc.update("DELETE FROM rsr_project_member WHERE meta_json IS NOT NULL");
        jdbc.update("DELETE FROM rsr_project WHERE meta_json IS NOT NULL");

        Map<String, String> leaders = new HashMap<>();
        for (Map<String, Object> project : projects) {
            leaders.put(str(project.get("id")), str(project.get("leaderId")));
            writeProject(project, false);
        }
        for (Map<String, Object> achievement : achievements) {
            writeAchievement(achievement, false);
        }
        for (Map<String, Object> arrival : arrivals) {
            writeArrival(arrival, false);
        }
        for (Map<String, Object> expense : expenses) {
            writeExpense(expense, leaders.getOrDefault(str(expense.get("projectId")), "20240101"), false);
        }
        int processId = 1;
        for (Map<String, Object> record : processRecords) {
            writeProcess(record, processId++, false);
        }
        for (Map<String, Object> closeout : closeouts) {
            insertCloseout(closeout);
        }
    }

    void apply(ResearchSection section, Map<String, Object> row, boolean existing, String employeeId) {
        switch (section) {
            case PROJECTS -> writeProject(row, existing);
            case ACHIEVEMENTS -> writeAchievement(row, existing);
            case ARRIVALS -> writeArrival(row, existing);
            case EXPENSES -> writeExpense(row, employeeId, existing);
            case PROCESS -> writeProcess(row, existing ? null : jdbc.queryForObject(
                    "SELECT COALESCE(MAX(process_id), 0) + 1 FROM rsr_award", Long.class), existing);
            case CLOSEOUTS -> {
                if (existing) {
                    jdbc.update("DELETE FROM rsr_project_achievement WHERE project_id = ? AND meta_json IS NOT NULL",
                            str(row.get("projectId")));
                }
                insertCloseout(row);
            }
        }
    }

    private void writeProject(Map<String, Object> p, boolean existing) {
        String id = str(p.get("id"));
        String start = str(p.get("start"));
        String end = str(p.get("end"));
        String createdAt = str(p.get("createdAt"));
        writeRow(ResearchSection.PROJECTS, id, existing,
                "approved_date, college_id, created_at, leader_emp_id, org_id, " +
                        "project_category, project_id, project_name, project_status, security_level, total_fund, " +
                        "valid_from, valid_to, close_status, emp_id, lx_jl, project_date_range, meta_json",
                date(str(p.getOrDefault("approvedDate", start))), collegeCode(str(p.get("college"))), timestamp(createdAt),
                str(p.get("leaderId")), "000000", str(p.get("category")), id, str(p.get("name")),
                status(p.get("status")), "2", decimal(p.get("total")), date(start), date(end),
                p.get("closeStatus") == null ? null : status(p.get("closeStatus")), str(p.get("leaderId")),
                str(p.get("stage")), dateRange(start, end), json(p)
        );
    }

    private void writeAchievement(Map<String, Object> a, boolean existing) {
        String date = str(a.get("date"));
        String material = str(a.get("materialCount"));
        String authors = "";
        Object rawAuthors = a.get("authors");
        if (rawAuthors instanceof List<?> list) {
            authors = list.stream().map(item -> str(((Map<?, ?>) item).get("name"))).collect(Collectors.joining(","));
        }
        writeRow(ResearchSection.ACHIEVEMENTS, str(a.get("id")), existing,
                "cg_id, cg_lx, cg_mc, cl_bz, doi, owner_emp_id, project_id, " +
                        "rd_dj, security_level, sh_zt, zz_list, meta_json",
                str(a.get("id")), str(a.get("type")), str(a.get("title")),
                (date + "|" + material).substring(0, Math.min(100, (date + "|" + material).length())),
                a.get("doi"), str(a.get("ownerId")), blankToNull(str(a.get("projectId"))),
                str(a.get("level")), "2", str(a.get("status")),
                authors.substring(0, Math.min(200, authors.length())), json(a)
        );
    }

    private void writeArrival(Map<String, Object> a, boolean existing) {
        String projectId = str(a.get("projectId"));
        String year = str(a.get("year"));
        writeRow(ResearchSection.ARRIVALS, str(a.get("id")), existing,
                "amount, arrival_date, arrival_id, claim_status, finance_batch_no, " +
                        "fund_year, project_id, security_level, source_unit, tz_id, voucher_no, meta_json",
                decimal(a.get("amount")), date(str(a.get("date"))), str(a.get("id")),
                str(a.get("status")), str(a.get("batch")), decimal(year), projectId, "2",
                str(a.get("source")), "TZ" + projectId, str(a.get("voucher")), json(a)
        );
    }

    private void writeExpense(Map<String, Object> e, String employeeId, boolean existing) {
        String projectId = str(e.get("projectId"));
        String year = str(e.get("date")).substring(0, 4);
        writeRow(ResearchSection.EXPENSES, str(e.get("id")), existing,
                "amount, created_by_emp_id, expense_date, expense_id, " +
                        "expense_status, fund_year, project_id, purpose, security_level, subject_code, voucher_no, meta_json",
                decimal(e.get("amount")), employeeId,
                date(str(e.get("date"))), str(e.get("id")), str(e.get("status")), decimal(year),
                projectId, str(e.get("purpose")), "2", str(e.get("subject")),
                str(e.get("voucher")), json(e)
        );
    }

    private void writeProcess(Map<String, Object> r, Number processId, boolean existing) {
        writeRow(ResearchSection.PROCESS, str(r.get("id")), existing,
                "apply_content, apply_emp_id, approval_id, new_end_date, old_end_date, " +
                        "process_id, process_result, process_type, project_id, security_level, submitted_at, meta_json",
                str(r.get("content")), str(r.get("applyEmpId")), null,
                date(str(r.get("newEndDate"))), date(str(r.get("oldEndDate"))), processId,
                str(r.get("result")), str(r.get("type")), str(r.get("projectId")), "2",
                timestamp(str(r.get("date"))), json(r)
        );
    }

    private void writeRow(ResearchSection section, String id, boolean existing, String columns, Object... values) {
        // Identifiers come from the internal section mapping, and data values are bound parameters.
        String[] names = columns.split(", ");
        if (!existing) {
            String placeholders = Arrays.stream(names).map(this::placeholder).collect(Collectors.joining(", "));
            jdbc.update("INSERT INTO " + section.table + " (" + columns + ") VALUES (" + placeholders + ")", values);
            return;
        }
        List<String> assignments = new ArrayList<>();
        List<Object> bindings = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            String column = names[i];
            if (column.equals(section.idColumn) || List.of("security_level", "org_id",
                    "created_by_emp_id", "approval_id").contains(column)) continue;
            assignments.add(column + " = " + placeholder(column));
            bindings.add(values[i]);
        }
        bindings.add(id);
        jdbc.update("UPDATE " + section.table + " SET " + String.join(", ", assignments)
                + " WHERE meta_json IS NOT NULL AND " + section.rowPredicate(), bindings.toArray());
    }

    private String placeholder(String column) {
        return column.equals("meta_json") ? "CAST(? AS JSON)" : "?";
    }

    private void insertCloseout(Map<String, Object> c) {
        Object rawMaterials = c.get("materials");
        Map<?, ?> materials = rawMaterials instanceof Map<?, ?> map ? map : Map.of();
        String projectId = str(c.get("projectId"));
        String submittedAt = str(c.get("submittedAt"));
        String status = str(c.get("status"));
        String json = json(c);
        for (String key : List.of("report", "outcomes", "final")) {
            String file = str(materials.get(key));
            if (file.isBlank()) {
                continue;
            }
            jdbc.update(
                    "INSERT INTO rsr_project_achievement (cl_lx, cl_pc, jy_jg, project_id, submitted_at, wj_id, meta_json) " +
                            "VALUES (?,?,?,?,?,?,CAST(? AS JSON))",
                    key, submittedAt, status, projectId, timestamp(submittedAt), file, json
            );
        }
    }

    private List<Map<String, Object>> list(Map<String, List<Map<String, Object>>> state, String key) {
        return state.getOrDefault(key, List.of());
    }

    private String collegeCode(String college) {
        return COLLEGE_CODES.getOrDefault(college, "0100");
    }

    private String status(Object value) {
        int number = value instanceof Number n ? n.intValue() : Integer.parseInt(str(value));
        return String.format("%02d", number);
    }

    private String dateRange(String start, String end) {
        if (start.isBlank() || end.isBlank()) return "";
        return start.replace("-", "") + "-" + end.replace("-", "");
    }

    private Date date(String value) {
        return value == null || value.isBlank() ? null : Date.valueOf(LocalDate.parse(value.substring(0, 10)));
    }

    private Timestamp timestamp(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.length() <= 10 ? value + " 00:00:00" : value.replace('T', ' ');
        if (normalized.length() == 16) normalized += ":00";
        return Timestamp.valueOf(LocalDateTime.parse(normalized.replace(' ', 'T')));
    }

    private BigDecimal decimal(Object value) {
        return value == null || str(value).isBlank() ? BigDecimal.ZERO : new BigDecimal(str(value));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot serialize state", e);
        }
    }
}
