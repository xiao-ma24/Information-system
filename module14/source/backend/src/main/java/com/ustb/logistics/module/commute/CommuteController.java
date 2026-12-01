package com.ustb.logistics.module.commute;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.jdbc.core.JdbcTemplate;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 通勤校车班次查询（原「通用查询」收敛为单一业务查询，全校公开只读）。
 */
@RestController
@RequestMapping("/api/commute-schedules")
public class CommuteController {

    private final JdbcTemplate jdbc;
    private final AccessService access;

    public CommuteController(JdbcTemplate jdbc, AccessService access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    @GetMapping
    public ApiResult<List<Map<String, Object>>> list(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(required = false) Long routeId,
            @RequestParam(required = false) String direction) {
        StringBuilder sql = new StringBuilder("""
                SELECT s.vschedule_id, s.work_date, s.trip_direction,
                       r.route_name, r.start_point, r.end_point,
                       v.plate_no, p.name AS driver_name,
                       s.departure_time, s.arrive_time, s.schedule_status, s.reject_reason
                  FROM lg_vehicle_schedule s
                  JOIN lg_commute_route r ON r.route_id = s.route_id
                  JOIN lg_vehicle v ON v.vehicle_id = s.vehicle_id
                  JOIN lg_person p ON p.person_id = s.driver_id
                 WHERE 1 = 1
                """);
        List<Object> args = new java.util.ArrayList<>();
        CurrentUser user = access.current();
        // 非办公室角色只能看到「已公示」班次
        if (!access.isOffice(user) && !access.canManageVehicles(user)) {
            sql.append(" AND s.schedule_status = 2");
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            sql.append(" AND s.work_date >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            sql.append(" AND s.work_date <= ?");
            args.add(dateTo);
        }
        if (routeId != null) {
            sql.append(" AND s.route_id = ?");
            args.add(routeId);
        }
        if (direction != null && !direction.isBlank()) {
            sql.append(" AND s.trip_direction = ?");
            args.add(direction);
        }
        sql.append(" ORDER BY s.work_date DESC, s.departure_time ASC");
        return ApiResult.ok(jdbc.queryForList(sql.toString(), args.toArray()));
    }

    /** 车辆管理中心编制班次 */
    @PostMapping
    public ApiResult<Void> create(@RequestBody CreateReq req) {
        CurrentUser u = access.current();
        access.require(access.canManageVehicles(u), u, "编制通勤班次（需车辆管理中心）");
        if (req.workDate() == null || req.routeId() == null || req.vehicleId() == null
                || req.driverId() == null || req.departureTime() == null || req.arriveTime() == null)
            throw new BizException("请填写完整班次信息");
        var conflicts = jdbc.queryForList("""
                SELECT v.plate_no, p.name AS driver_name, r.route_name,
                       s.departure_time, s.arrive_time
                  FROM lg_vehicle_schedule s
                  JOIN lg_vehicle v ON v.vehicle_id = s.vehicle_id
                  JOIN lg_person p ON p.person_id = s.driver_id
                  JOIN lg_commute_route r ON r.route_id = s.route_id
                 WHERE s.work_date = ? AND (s.vehicle_id = ? OR s.driver_id = ?)
                   AND s.departure_time < ? AND s.arrive_time > ?
                 LIMIT 1
                """, req.workDate(), req.vehicleId(), req.driverId(), req.arriveTime(), req.departureTime());
        if (!conflicts.isEmpty()) {
            var c0 = conflicts.get(0);
            throw new BizException(409, "与 " + c0.get("plate_no") + "（" + c0.get("route_name") + " "
                    + c0.get("departure_time") + "-" + c0.get("arrive_time") + "，司机 " + c0.get("driver_name")
                    + "）时间重合，不能新增");
        }
        jdbc.update("""
                INSERT INTO lg_vehicle_schedule (work_date, route_id, vehicle_id, driver_id, trip_direction,
                                                 departure_time, arrive_time, schedule_status, creator_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?)
                """, req.workDate(), req.routeId(), req.vehicleId(), req.driverId(),
                req.direction() == null ? "去程" : req.direction(), req.departureTime(), req.arriveTime(), u.personId());
        return ApiResult.ok();
    }

    public record CreateReq(String workDate, Long routeId, Long vehicleId, Long driverId,
                           String direction, String departureTime, String arriveTime) {}

    public record RejectReq(String reason) {}

    /** 办公室驳回待确认班次（4=已驳回） */
    @PutMapping("/{id}/reject")
    public ApiResult<Void> reject(@PathVariable Long id, @RequestBody RejectReq req) {
        CurrentUser u = access.current();
        access.require(access.isOffice(u), u, "驳回通勤班次（需办公室）");
        if (req == null || req.reason() == null || req.reason().isBlank())
            throw new BizException("驳回时必须填写原因");
        int n = jdbc.update("UPDATE lg_vehicle_schedule SET schedule_status = 4, reject_reason = ? WHERE vschedule_id = ? AND schedule_status = 0", req.reason().trim(), id);
        if (n == 0) throw new BizException(409, "只有待确认的班次可以驳回");
        return ApiResult.ok();
    }

    /** 车辆管理中心修改被驳回的班次并重新提交 */
    @PutMapping("/{id}")
    public ApiResult<Void> update(@PathVariable Long id, @RequestBody CreateReq req) {
        CurrentUser u = access.current();
        access.require(access.canManageVehicles(u), u, "修改通勤班次（需车辆管理中心）");
        var rows = jdbc.queryForList("SELECT schedule_status FROM lg_vehicle_schedule WHERE vschedule_id = ?", id);
        if (rows.isEmpty()) throw new BizException(404, "班次不存在");
        int st = ((Number) rows.get(0).get("schedule_status")).intValue();
        if (st != 4) throw new BizException(409, "只有被驳回的班次可以修改");
        var conflicts = jdbc.queryForList("""
                SELECT v.plate_no, p.name AS driver_name, r.route_name, s.departure_time, s.arrive_time
                  FROM lg_vehicle_schedule s
                  JOIN lg_vehicle v ON v.vehicle_id = s.vehicle_id
                  JOIN lg_person p ON p.person_id = s.driver_id
                  JOIN lg_commute_route r ON r.route_id = s.route_id
                 WHERE s.work_date = ? AND s.vschedule_id <> ? AND (s.vehicle_id = ? OR s.driver_id = ?)
                   AND s.departure_time < ? AND s.arrive_time > ?
                 LIMIT 1
                """, req.workDate(), id, req.vehicleId(), req.driverId(), req.arriveTime(), req.departureTime());
        if (!conflicts.isEmpty()) {
            var c0 = conflicts.get(0);
            throw new BizException(409, "与 " + c0.get("plate_no") + "（" + c0.get("route_name") + " "
                    + c0.get("departure_time") + "-" + c0.get("arrive_time") + "，司机 " + c0.get("driver_name")
                    + "）时间重合，不能提交");
        }
        jdbc.update("""
                UPDATE lg_vehicle_schedule
                   SET work_date = ?, route_id = ?, vehicle_id = ?, driver_id = ?, trip_direction = ?,
                       departure_time = ?, arrive_time = ?, schedule_status = 0, approver_id = NULL, approve_time = NULL, reject_reason = NULL
                 WHERE vschedule_id = ?
                """, req.workDate(), req.routeId(), req.vehicleId(), req.driverId(),
                req.direction() == null ? "去程" : req.direction(), req.departureTime(), req.arriveTime(), id);
        return ApiResult.ok();
    }

    /** 办公室确认(0→1) / 公示(1→2) */
    @PutMapping("/{id}/status")
    public ApiResult<Void> changeStatus(@PathVariable Long id, @RequestBody StatusReq req) {
        CurrentUser u = access.current();
        access.require(access.isOffice(u), u, "确认或公示通勤班次（需办公室）");
        Integer target = req.status();
        if (target == null || (target != 1 && target != 2)) throw new BizException("只能确认或公示班次");
        Map<String, Object> row = jdbc.queryForMap("SELECT schedule_status FROM lg_vehicle_schedule WHERE vschedule_id = ?", id);
        int current = ((Number) row.get("schedule_status")).intValue();
        if (target == 1 && current != 0) throw new BizException(409, "只有待确认的班次可以确认");
        if (target == 2 && current != 1) throw new BizException(409, "只有已确认的班次可以公示");
        jdbc.update("UPDATE lg_vehicle_schedule SET schedule_status = ? WHERE vschedule_id = ?", target, id);
        return ApiResult.ok();
    }

    public record StatusReq(Integer status) {}

    @GetMapping("/routes")
    public ApiResult<List<Map<String, Object>>> routes() {
        return ApiResult.ok(jdbc.queryForList("""
                SELECT route_id, route_name, start_point, end_point
                  FROM lg_commute_route WHERE status = 1 ORDER BY route_id
                """));
    }
}
