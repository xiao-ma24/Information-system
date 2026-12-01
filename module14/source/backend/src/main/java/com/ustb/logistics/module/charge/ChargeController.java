package com.ustb.logistics.module.charge;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 收费缴费接口。
 *
 * 访问控制：只有财务室人员与系统管理员可以进入本模块。
 * 「财务」不是独立角色 —— 是「部门管理员 + 部门=财务室」，按部门判断。
 *
 * <pre>
 * GET  /api/charges                      账单列表
 * GET  /api/charges/{id}                 账单详情（含缴费记录）
 * GET  /api/charges/statistics           按收费项目统计
 * GET  /api/charges/unpaid               欠费清单
 * GET  /api/charges/fee-standards        收费标准
 * GET  /api/charges/pending/readings     可开单的抄表记录
 * GET  /api/charges/pending/parkings     可开单的停车记录
 * POST /api/charges/generate/meter       由抄表生成账单
 * POST /api/charges/generate/parking     由停车记录生成账单
 * POST /api/charges/generate/manual      手工开单（租金 / 住宿费）
 * POST /api/charges/{id}/payments        缴费登记
 * PUT  /api/charges/{id}/void            作废
 * </pre>
 */
@RestController
@RequestMapping("/api/charges")
public class ChargeController {

    private final ChargeService service;
    private final AccessService access;

    public ChargeController(ChargeService service, AccessService access) {
        this.service = service;
        this.access = access;
    }

    /** 模块准入：财务室人员或系统管理员 */
    private CurrentUser requireChargeModule() {
        CurrentUser user = access.current();
        access.require(access.isFinance(user) || access.isSysAdmin(user), user, "使用收费缴费模块");
        return user;
    }

    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> list(
            @RequestParam(required = false) Long personId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String item,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        requireChargeModule();
        return ApiResult.ok(service.list(personId, status, item, dateFrom, dateTo, page, size));
    }

    /** 登录用户只能查询会话所属人的账单。 */
    @GetMapping("/mine")
    public ApiResult<PageResult<Map<String, Object>>> myBills(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        return ApiResult.ok(service.myBills(access.current().personId(), status, dateFrom, dateTo, page, size));
    }

    @GetMapping("/mine/{id}")
    public ApiResult<Map<String, Object>> myBill(@PathVariable Long id) {
        return ApiResult.ok(service.myBill(access.current().personId(), id));
    }

    /** 本人扫码支付（演示）：微信 / 支付宝 */
    @PostMapping("/mine/{id}/pay")
    public ApiResult<Map<String, Object>> myPay(@PathVariable Long id,
                                                @RequestBody(required = false) PayMethodReq req) {
        CurrentUser user = access.current();
        return ApiResult.ok(service.payOwnBill(id, user.personId(), req == null ? 3 : req.payMethod()));
    }

    /** 应收汇总表 */
    @GetMapping("/summary")
    public ApiResult<Map<String, Object>> summary(@RequestParam(required = false) String dateFrom,
                                                    @RequestParam(required = false) String dateTo) {
        requireChargeModule();
        return ApiResult.ok(service.summary(dateFrom, dateTo));
    }

    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable Long id) {
        requireChargeModule();
        return ApiResult.ok(service.detail(id));
    }

    @GetMapping("/statistics")
    public ApiResult<List<Map<String, Object>>> statistics() {
        requireChargeModule();
        return ApiResult.ok(service.statistics());
    }

    @GetMapping("/unpaid")
    public ApiResult<List<Map<String, Object>>> unpaid(
            @RequestParam(defaultValue = "10") Integer limit) {
        requireChargeModule();
        return ApiResult.ok(service.topUnpaid(limit));
    }

    @GetMapping("/fee-standards")
    public ApiResult<List<Map<String, Object>>> feeStandards() {
        requireChargeModule();
        return ApiResult.ok(service.feeStandards());
    }

    @GetMapping("/pending/readings")
    public ApiResult<List<Map<String, Object>>> pendingReadings() {
        requireChargeModule();
        return ApiResult.ok(service.pendingReadings());
    }

    @GetMapping("/pending/parkings")
    public ApiResult<List<Map<String, Object>>> pendingParkings() {
        requireChargeModule();
        return ApiResult.ok(service.pendingParkings());
    }

    /** 由抄表记录生成水电网费账单 */
    @PostMapping("/generate/meter")
    public ApiResult<Map<String, Object>> generateByMeter(@RequestBody MeterReq req) {
        requireChargeModule();
        return ApiResult.ok(service.generateByMeter(req.readingId(), req.dueDate()));
    }

    /** 由停车记录生成临时车停车费 */
    @PostMapping("/generate/parking")
    public ApiResult<Map<String, Object>> generateByParking(@RequestBody ParkingReq req) {
        requireChargeModule();
        return ApiResult.ok(service.generateByParking(req.parkingId(), req.ownerPersonId(), req.dueDate()));
    }

    /** 手工开单：停车位租金、住宿费 */
    @PostMapping("/generate/manual")
    public ApiResult<Map<String, Object>> generateManual(@RequestBody ManualReq req) {
        requireChargeModule();
        return ApiResult.ok(service.generateManual(req.personId(), req.chargeItem(), req.vehicleType(),
                req.months(), req.feePeriod(), req.dueDate(), req.remark()));
    }

    /** 缴费登记 */
    @PostMapping("/{id}/payments")
    public ApiResult<Map<String, Object>> pay(@PathVariable Long id, @RequestBody PayReq req) {
        CurrentUser user = requireChargeModule();
        if (req.payerId() == null || !req.payerId().equals(user.personId())) {
            throw new com.ustb.logistics.common.BizException(403, "财务只能查看账单，不能替他人缴费");
        }
        return ApiResult.ok(service.registerPayment(id, req.payerId(), req.paidAmount(),
                req.payMethod(), req.transactionNo(), user.personId()));
    }

    /** 作废账单 */
    @PutMapping("/{id}/void")
    public ApiResult<Map<String, Object>> voidBill(@PathVariable Long id,
                                                   @RequestParam(required = false) String reason) {
        requireChargeModule();
        return ApiResult.ok(service.voidBill(id, reason));
    }

    public record MeterReq(Long readingId, String dueDate) {
    }

    public record ParkingReq(Long parkingId, Long ownerPersonId, String dueDate) {
    }

    public record ManualReq(Long personId, String chargeItem, String vehicleType, Integer months,
                            String feePeriod, String dueDate, String remark) {
    }

    public record PayMethodReq(Integer payMethod) {
    }

    public record PayReq(Long payerId, BigDecimal paidAmount, Integer payMethod, String transactionNo) {
    }
}
