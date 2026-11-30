package com.ustb.logistics.module.meta;

import com.ustb.logistics.common.ApiResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 健康检查与下拉框数据。
 * <pre>
 * GET /api/ping                      探活
 * GET /api/meta/persons              人员列表（可按类别过滤）
 * GET /api/meta/dict-items           字典项（故障类型、投诉类型等）
 * GET /api/meta/consumables          消耗品列表（申领时选物品）
 * GET /api/meta/departments          后勤部门列表
 * </pre>
 */
@RestController
@RequestMapping("/api")
public class MetaController {

    private final JdbcTemplate jdbc;

    public MetaController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/ping")
    public ApiResult<Map<String, Object>> ping() {
        Integer one = jdbc.queryForObject("SELECT 1", Integer.class);
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
        return ApiResult.ok(Map.of("status", "up", "db", String.valueOf(db), "select1", one));
    }

    @GetMapping("/meta/persons")
    public ApiResult<List<Map<String, Object>>> persons(
            @RequestParam(required = false) String category) {
        String sql = """
                SELECT person_id, person_code, name, department, position, person_category
                  FROM lg_person
                 WHERE person_status = 1
                """;
        if (category == null || category.isBlank()) {
            return ApiResult.ok(jdbc.queryForList(sql + " ORDER BY person_id"));
        }
        return ApiResult.ok(jdbc.queryForList(sql + " AND person_category = ? ORDER BY person_id", category));
    }

    @GetMapping("/meta/dict-items")
    public ApiResult<List<Map<String, Object>>> dictItems(
            @RequestParam(required = false) String type) {
        if (type == null || type.isBlank()) {
            return ApiResult.ok(jdbc.queryForList(
                    "SELECT dict_id, dict_type, dict_code, dict_label, sort_no FROM lg_dict_item WHERE status = 1 ORDER BY dict_type, sort_no"));
        }
        return ApiResult.ok(jdbc.queryForList(
                "SELECT dict_id, dict_type, dict_code, dict_label, sort_no FROM lg_dict_item WHERE status = 1 AND dict_type = ? ORDER BY sort_no",
                type));
    }

    /** 车辆：班次编制时选车 */
    @GetMapping("/meta/vehicles")
    public ApiResult<List<Map<String, Object>>> vehicles() {
        return ApiResult.ok(jdbc.queryForList("""
                SELECT v.vehicle_id, v.plate_no, v.vehicle_type, v.owner_dept, p.name AS driver_name
                  FROM lg_vehicle v LEFT JOIN lg_person p ON p.person_id = v.driver_id
                 WHERE v.vehicle_status = 1 ORDER BY v.vehicle_id
                """));
    }

    /** 通勤线路：查询条件用下拉、结果里把 route_id 显示成「起点 → 终点」 */
    @GetMapping("/meta/commute-routes")
    public ApiResult<List<Map<String, Object>>> commuteRoutes() {
        return ApiResult.ok(jdbc.queryForList("""
                SELECT route_id, route_code, route_name, start_point, end_point
                  FROM lg_commute_route
                 WHERE status = 1
                 ORDER BY route_id
                """));
    }

    @GetMapping("/meta/consumables")
    public ApiResult<List<Map<String, Object>>> consumables() {
        return ApiResult.ok(jdbc.queryForList("""
                SELECT consumable_id, item_code, item_name, category, spec, unit,
                       stock_qty, safety_stock, storage_location
                  FROM lg_consumable
                 WHERE is_active = 1
                 ORDER BY item_code
                """));
    }

    @GetMapping("/meta/departments")
    public ApiResult<List<String>> departments() {
        return ApiResult.ok(jdbc.queryForList(
                "SELECT DISTINCT department FROM lg_person WHERE department IS NOT NULL ORDER BY department",
                String.class));
    }
}
