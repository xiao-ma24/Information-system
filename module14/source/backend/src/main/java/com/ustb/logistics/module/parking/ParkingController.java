package com.ustb.logistics.module.parking;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.module.auth.AccessService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/parking")
public class ParkingController {
    private final ParkingService service;
    private final AccessService access;
    public ParkingController(ParkingService service, AccessService access) { this.service = service; this.access = access; }
    private Long teacher() {
        var user = access.current();
        access.require(access.canUseTeacherParking(user), user, "使用老师校内停车服务");
        return user.personId();
    }
    @GetMapping public ApiResult<Map<String, Object>> overview() { return ApiResult.ok(service.overview(teacher())); }
    @GetMapping("/records") public ApiResult<PageResult<Map<String, Object>>> records(
            @RequestParam(required = false) String dateFrom, @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(service.records(teacher(), dateFrom, dateTo, page, size));
    }
    @PostMapping("/vehicles") public ApiResult<Long> bind(@RequestBody PlateReq req) { return ApiResult.ok(service.bind(teacher(), req.plateNo())); }
    @PostMapping("/annual") public ApiResult<Map<String, Object>> annual(@RequestBody PermitReq req) { return ApiResult.ok(service.annual(teacher(), req.permitId())); }
    @PostMapping("/entries") public ApiResult<Map<String, Object>> enter(@RequestBody PermitReq req) { return ApiResult.ok(service.enter(teacher(), req.permitId())); }
    @PutMapping("/records/{id}/exit") public ApiResult<Map<String, Object>> exit(@PathVariable Long id) { return ApiResult.ok(service.exit(teacher(), id)); }
    @PostMapping("/bills/{id}/demo-payment") public ApiResult<Map<String, Object>> pay(@PathVariable Long id) { return ApiResult.ok(service.pay(teacher(), id)); }
    public record PlateReq(String plateNo) {}
    public record PermitReq(Long permitId) {}
}
