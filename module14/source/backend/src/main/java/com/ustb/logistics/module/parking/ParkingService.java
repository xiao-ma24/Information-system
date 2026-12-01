package com.ustb.logistics.module.parking;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.module.charge.ChargePaidEvent;
import com.ustb.logistics.module.charge.ChargeRepository;
import com.ustb.logistics.module.charge.ChargeService;
import com.ustb.logistics.util.CodeGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ParkingService {
    private final ParkingRepository repo;
    private final ChargeRepository charges;
    private final ChargeService chargeService;
    private final CodeGenerator codes;
    private final boolean demoPayment;

    /** 业务时区固定东八区：服务器时区不同也不会让包年生效日差一天。 */
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    public ParkingService(ParkingRepository repo, ChargeRepository charges, ChargeService chargeService,
                          CodeGenerator codes, @Value("${parking.demo-payment-enabled:false}") boolean demoPayment) {
        this.repo = repo; this.charges = charges; this.chargeService = chargeService;
        this.codes = codes; this.demoPayment = demoPayment;
    }

    private LocalDate today() { return LocalDate.now(ZONE); }

    /**
     * 收费单缴清后联动：包年激活一年，单次停车放行闸机。
     * 由收费模块发布事件，停车模块监听，charge 不再反向依赖 parking。
     */
    @EventListener
    public void onChargePaid(ChargePaidEvent event) {
        if (event.sourceId() == null) return;
        if ("PARK_ANNUAL".equals(event.sourceType())) {
            LocalDate start = today();
            repo.activate(event.sourceId(), start, start.plusYears(1).minusDays(1));
        } else if ("PARK_ENTRY".equals(event.sourceType())) {
            repo.release(event.sourceId());
        }
    }

    public Map<String, Object> overview(Long me) {
        return Map.of("permits", repo.permits(me), "bills", repo.bills(me),
                "standards", charges.listStandards().stream()
                    .filter(s -> List.of("校内停车包年", "校内停车计时").contains(s.get("charge_item"))).toList(),
                "demoPaymentEnabled", demoPayment);
    }

    public PageResult<Map<String, Object>> records(Long me, String from, String to, int page, int size) {
        from = date(from); to = date(to);
        if (from != null && to != null && from.compareTo(to) > 0) throw new BizException("开始日期不能晚于结束日期");
        int p = Math.max(1, page), s = Math.min(100, Math.max(1, size));
        var rows = repo.records(me, from, to, (p - 1) * s, s);
        rows.forEach(r -> r.put("fee", feeOf(r)));
        return PageResult.of(rows, repo.count(me, from, to), p, s);
    }

    @Transactional
    public Long bind(Long me, String value) {
        String plate = value == null ? "" : value.trim().toUpperCase(java.util.Locale.ROOT);
        if (!plate.matches("[\\p{IsHan}][A-Z][A-Z0-9]{5,6}")) throw new BizException("请输入有效的普通或新能源车牌号");
        repo.lockRegistry();
        // 校车 / 公务车的车牌不能登记成教职工个人车辆，否则同一辆车有两个身份
        if (repo.isUnitVehicle(plate)) throw new BizException(409, "该车牌是校车或公务车，不能登记为个人车辆");
        var existing = repo.platePermits(plate);
        for (var permit : existing) {
            if (permit.get("owner_person_id") == null || !me.equals(number(permit.get("owner_person_id"))))
                throw new BizException(409, "该车牌已有其他归属，请联系管理员核实");
        }
        if (!existing.isEmpty()) return number(existing.get(0).get("permit_id"));
        return repo.insertPermit(plate, me);
    }

    @Transactional
    public Map<String, Object> annual(Long me, Long permitId) {
        repo.lockRegistry();
        var permit = ownPermit(me, permitId);
        String plate = permit.get("plate_no").toString();
        if (!repo.annualCoverage(plate, today()).isEmpty()) throw new BizException("该车牌包年仍在有效期内，无需重复购买");
        for (var p : repo.platePermits(plate)) {
            var bill = repo.sourceBill("PARK_ANNUAL", number(p.get("permit_id")));
            if (bill != null && ((Number) bill.get("charge_status")).intValue() < 2)
                throw new BizException(409, "包年已办理，请在我的账单缴费，勿重复申请");
        }
        if (repo.pendingAnnual(plate) != null) throw new BizException(409, "已提交包年申请，请等待车辆管理中心办理");
        for (var p : repo.platePermits(plate)) {
            if (((Number) p.get("status")).intValue() == 1 && p.get("valid_to") != null
                    && !today().isAfter(java.time.LocalDate.parse(p.get("valid_to").toString())))
                throw new BizException(409, "包年已办理，请在我的账单缴费，勿重复申请");
        }
        repo.requestAnnual(plate, me);
        return Map.of("status", "PENDING", "message", "已提交包年申请，等待车辆管理中心办理并开单");
    }

    @Transactional
    public Map<String, Object> enter(Long me, Long permitId) {
        repo.lockRegistry();
        var permit = ownPermit(me, permitId);
        String plate = permit.get("plate_no").toString();
        var existing = repo.openEntry(plate);
        if (existing != null) throw new BizException(409, "车辆已有未离场记录，请先缴费并离场");
        var coverage = repo.annualCoverage(plate, today());
        boolean covered = !coverage.isEmpty();
        // 入场不收费，闸机直接放行；出场时按时长结算（包年车免费）
        Long recordId = repo.enter(plate, covered ? number(coverage.get(0).get("permit_id")) : permitId, true);
        return repo.record(recordId);
    }

    /** 等待实际缴费时保留新账单，模拟结算失败则回滚全部写入。 */
    @Transactional(noRollbackFor = PaymentRequiredException.class)
    public Map<String, Object> exit(Long me, Long id) {
        repo.lockRegistry();
        var record = repo.record(id);
        if (record == null) throw new BizException(404, "停车记录不存在");
        ownPermit(me, number(record.get("permit_id")));
        if (record.get("exit_time") != null) return record;
        String plate = String.valueOf(record.get("plate_no"));
        // 包年有效：直接放行
        if (!repo.annualCoverage(plate, today()).isEmpty()) {
            repo.release(id);
            repo.exit(id);
            return repo.record(id);
        }
        var existing = repo.sourceBill("PARK_ENTRY", id);
        if (existing != null && !existing.isEmpty()) {
            int status = ((Number) existing.get("charge_status")).intValue();
            if (status != 2) {
                throw new BizException(409, "本次停车费尚未缴清，请先在「我的停车账单」缴费后再离场");
            }
            repo.release(id);
            repo.exit(id);
            return repo.record(id);
        }
        // 第一次点离场：按停车时长开单，缴清后才能放行
        BigDecimal amount = parkingFee(record);
        if (amount.signum() <= 0) {
            repo.release(id);
            repo.exit(id);
            return repo.record(id);
        }
        var created = bill(me, "校内停车计时", amount, "停车 " + hoursOf(record) + " 小时",
                "PARK_ENTRY", id, plate);
        if (!demoPayment) {
            throw new PaymentRequiredException("已生成停车费 " + amount.toPlainString() + " 元，请缴费后再点一次离场");
        }
        Long billId = number(created.get("charge_id"));
        chargeService.registerPayment(billId, me, amount, 5, "GATE-" + codes.next("PK"), me);
        repo.release(id);
        repo.exit(id);
        var settled = new LinkedHashMap<>(repo.record(id));
        settled.put("paidAmount", amount);
        return settled;
    }

    private static final class PaymentRequiredException extends BizException {
        private PaymentRequiredException(String message) {
            super(409, message);
        }
    }

    /** 按时计费：超过免费时长按小时向上取整，最少 1 小时，24 小时封顶 */
    private BigDecimal parkingFee(Map<String, Object> record) {
        var standard = charges.findStandard("校内停车计时", "校内车辆", today().toString());
        if (standard == null) throw new BizException("请先配置当前生效的「校内停车计时」收费标准（小时）");
        Object v = standard.get("unit_price");
        if (v == null) throw new BizException("请先配置当前生效的「校内停车计时」收费标准（小时）");
        BigDecimal hourly = new BigDecimal(v.toString());
        int free = standard.get("free_minutes") == null ? 0 : ((Number) standard.get("free_minutes")).intValue();
        int hours = hoursOf(record);
        if (hours == 0) return BigDecimal.ZERO;
        return hourly.multiply(BigDecimal.valueOf(Math.min(hours, 24)));
    }

    /** 计费小时数：不足 1 小时按 1 小时，免费时长内返回 0 */
    private int hoursOf(Map<String, Object> record) {
        Object raw = record.get("entry_time");
        if (raw == null) return 1;
        LocalDateTime entry = raw instanceof java.sql.Timestamp ts
                ? ts.toLocalDateTime() : LocalDateTime.parse(raw.toString().replace(' ', 'T'));
        long minutes = java.time.Duration.between(entry, LocalDateTime.now(ZONE)).toMinutes();
        var standard = charges.findStandard("校内停车计时", "校内车辆", today().toString());
        int free = (standard == null || standard.get("free_minutes") == null)
                ? 0 : ((Number) standard.get("free_minutes")).intValue();
        if (minutes <= free) return 0;
        return (int) Math.ceil((minutes - free) / 60.0);
    }

    @Transactional
    public Map<String, Object> pay(Long me, Long id) {
        if (!demoPayment) throw new BizException(403, "模拟缴费未启用，请联系财务登记缴费");
        repo.lockRegistry();
        var bill = charges.findByIdForUpdate(id);
        if (bill == null) throw new BizException(404, "账单不存在");
        if (!me.equals(number(bill.get("person_id"))) || !List.of("PARK_ANNUAL", "PARK_ENTRY").contains(bill.get("source_type")))
            throw new BizException(403, "只能缴纳本人的校内停车账单");
        int status = ((Number) bill.get("charge_status")).intValue();
        if (status == 3) throw new BizException("账单已作废");
        if (status == 4) throw new BizException("账单已退款");
        if (status == 2) return chargeService.detail(id);
        BigDecimal remain = new BigDecimal(bill.get("amount").toString()).subtract(charges.paidSumForUpdate(id));
        // Demo ledger entry only; never represents a real bank or wallet charge.
        var result = chargeService.registerPayment(id, me, remain, 5, "DEMO-" + codes.next("PK"), me);
        return result;
    }

    private Map<String, Object> ownPermit(Long me, Long id) {
        if (id == null) throw new BizException("请选择车辆");
        var permit = repo.permit(id);
        if (permit == null) throw new BizException(404, "车辆不存在");
        if (!me.equals(number(permit.get("owner_person_id")))) throw new BizException(403, "只能操作本人车辆");
        return permit;
    }

    private BigDecimal price(String item, String unit) {
        var standard = charges.findStandard(item, "校内车辆", today().toString());
        if (standard == null || !unit.equals(standard.get("billing_unit"))) throw new BizException("请先配置当前生效的「" + item + "」收费标准（" + unit + "）");
        BigDecimal amount = new BigDecimal(standard.get("unit_price").toString());
        if (amount.signum() <= 0) throw new BizException("停车收费标准单价必须大于零");
        return amount;
    }

    private Map<String, Object> bill(Long me, String item, BigDecimal amount, String period, String type, Long source, String plate) {
        String no = codes.next("SF");
        charges.insertBill(no, me, item, amount, period, today().plusDays(1).toString(), type, source, "车牌 " + plate);
        return chargeService.detail(charges.findIdByNo(no));
    }

    /** 每条入校记录的停车费：包年 0 元；临时车 15 分钟免费，每小时 5 元，不足 1 小时按 1 小时，24 小时封顶 */
    private BigDecimal feeOf(Map<String, Object> r) {
        if (r.get("amount") != null) return new BigDecimal(r.get("amount").toString());
        Long permitId = number(r.get("permit_id"));
        if (permitId != null && repo.hasAnnualBill(permitId)) return BigDecimal.ZERO;
        if (r.get("entry_time") == null) return BigDecimal.ZERO;
        LocalDateTime start = toLdt(r.get("entry_time"));
        LocalDateTime end = r.get("exit_time") == null ? LocalDateTime.now(ZONE) : toLdt(r.get("exit_time"));
        long minutes = java.time.Duration.between(start, end).toMinutes();
        if (minutes <= 15) return BigDecimal.ZERO;
        int hours = Math.min(24, (int) Math.ceil((minutes - 15) / 60.0));
        return rate().multiply(BigDecimal.valueOf(hours));
    }

    private LocalDateTime toLdt(Object v) {
        return v instanceof java.sql.Timestamp ts ? ts.toLocalDateTime()
                : LocalDateTime.parse(v.toString().replace(' ', 'T'));
    }

    private BigDecimal rate() {
        var standard = charges.findStandard("校内停车计时", "校内车辆", today().toString());
        return standard == null || standard.get("unit_price") == null
                ? new BigDecimal("5.00") : new BigDecimal(standard.get("unit_price").toString());
    }

    private Long number(Object v) { return v == null ? null : ((Number) v).longValue(); }
    private String date(String value) {
        if (value == null || value.isBlank()) return null;
        try { return LocalDate.parse(value).toString(); }
        catch (java.time.format.DateTimeParseException ex) { throw new BizException("日期格式应为 yyyy-MM-dd"); }
    }
}
