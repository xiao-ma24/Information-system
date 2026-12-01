package cn.faculty;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static cn.faculty.Core.string;

enum CloudFacultyTable {
    ORG("t_org", "机构",
        "org_id org_name parent_id leader"),
    EMPLOYEE("t_employee", "人员档案",
        "emp_id emp_name org_id post_type post_level title_code edu_level work_date emp_status phone salary"),
    USER("t_user", "账号资料",
        "user_id login_name role_code user_status"),
    LEAVE("t_leave", "请销假",
        "leave_id emp_id leave_type start_time end_time days reason approve_level leave_status"),
    TRAINING("t_training", "培训学时",
        "train_id emp_id train_name train_type start_date real_hour finish_flag"),
    ABROAD("t_abroad", "出国境",
        "abroad_id emp_id abroad_type country start_date end_date approve_doc apply_status"),
    ASSESSMENT("t_assess_result", "年度考核",
        "result_id emp_id assess_year teach_score research_score service_score attend_score total_score grade public_status result_status"),
    MOVEMENT("t_movement", "人员异动",
        "move_id emp_id move_type effect_date reason handover_flag asset_return approve_id");

    final String name;
    final String label;
    final List<String> columns;
    final String key;

    CloudFacultyTable(String name, String label, String columns) {
        this.name = name;
        this.label = label;
        this.columns = List.of(columns.split(" "));
        this.key = this.columns.getFirst();
    }

    static CloudFacultyTable named(String name) {
        return Arrays.stream(values()).filter(table -> table.name.equals(name)).findFirst().orElseThrow(Problem::missing);
    }

    List<String> sourceColumns(boolean financePayroll) {
        if (this != EMPLOYEE || !financePayroll) return columns;
        return columns.stream().filter(column -> !"salary".equals(column)).toList();
    }

    List<String> displayColumns(boolean financePayroll) {
        if (this != EMPLOYEE || !financePayroll) return columns;
        var displayed = new ArrayList<>(columns);
        displayed.add("salary_period");
        return displayed;
    }

    String readSql(List<String> sourceColumns) {
        String fields = sourceColumns.stream().map(column -> "CAST(" + column + " AS CHAR) AS " + column)
            .collect(Collectors.joining(","));
        // Identity values are only used to encrypt newly imported personnel records.
        return "SELECT " + fields + (this == EMPLOYEE ? ",id_card" : "") + " FROM " + name + " ORDER BY " + key;
    }

    String owner(Map<String, ?> row) {
        return switch (this) {
            case ORG -> null;
            case USER -> string(row, "user_id");
            default -> string(row, "emp_id");
        };
    }
}
