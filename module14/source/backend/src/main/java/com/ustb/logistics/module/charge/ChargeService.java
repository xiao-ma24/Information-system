package com.ustb.logistics.module.charge;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.util.CodeGenerator;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 收费缴费服务。
 *
 * 计费方式：全部从 lg_fee_standard 读单价，不硬编码。
 *   水电网费   —— 由抄表记录生成：(本期读数 - 上期读数) × 单价
 *   停车费(临时) —— 由停车记录生成：max(0, 停放分钟 - 免费时长) × 每分钟单价
 *   停车费(租位) / 住宿费 —— 手工开单：单价 × 月数
 *
 * 开单是「手动点按钮」触发（不是录入即开单），便于核对。
 */
@Service
public class ChargeService {

    private final ChargeRepository repo;
    private final CodeGenerator codeGenerator;
    private final ApplicationEventPublisher events;

    @org.springframework.beans.factory.annotation.Value("${parking.demo-payment-enabled:false}")
    private boolean demoPayment;

    public ChargeService(ChargeRepository repo, CodeGenerator codeGenerator, ApplicationEventPublisher events) {
        this.repo = repo;
        this.codeGenerator = codeGenerator;
        this.events = events;
    }

    // ---------------- 查询 ----------------

    public PageResult<Map<String, Object>> list(Long personId, Integer status, String item,
                                                String dateFrom, String dateTo,
                                                Integer page, Integer size) {
        int p = (page == null || page < 1) ? 1 : page;
        int s = (size == null || size < 1 || size > 100) ? 10 : size;
        long total = repo.count(personId, status, item, dateFrom, dateTo);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : repo.page(personId, status, item, dateFrom, dateTo, (p - 1) * s, s);
        return PageResult.of(rows, total, p, s);
    }

    private static final List<String> PERSONAL_FIELDS = List.of("charge_id", "bill_no", "charge_item",
            "amount", "paid_amount", "fee_period", "bill_date", "due_date", "charge_status");

    public PageResult<Map<String, Object>> myBills(long personId, Integer status, String dateFrom,
                                                   String dateTo, Integer page, Integer size) {
        var result = list(personId, status, null, dateFrom, dateTo, page, size);
        return PageResult.of(result.list().stream().map(this::personalFields).toList(),
                result.total(), result.page(), result.size());
    }

    public Map<String, Object> myBill(long personId, Long id) {
        Map<String, Object> bill = repo.findOwnedBill(id, personId);
        if (bill == null) {
            throw new BizException(404, "账单不存在");
        }
        Map<String, Object> result = personalFields(bill);
        result.put("payments", repo.findPersonalPayments(id, personId));
        return result;
    }

    private Map<String, Object> personalFields(Map<String, Object> bill) {
        Map<String, Object> result = new LinkedHashMap<>();
        PERSONAL_FIELDS.forEach(field -> result.put(field, bill.get(field)));
        return result;
    }

    /** 退费：登记负数流水并把账单置为「已退款(4)」 */
    @Transactional
    public Map<String, Object> refundBill(Long chargeId, Long operatorId) {
        Map<String, Object> bill = repo.findByIdForUpdate(chargeId);
        if (bill == null) throw new BizException(404, "账单不存在");
        int status = ((Number) bill.get("charge_status")).intValue();
        if (status == 3 || status == 4) return detail(chargeId);
        BigDecimal paid = repo.paidSumForUpdate(chargeId);
        if (paid.signum() > 0) {
            String paymentNo = codeGenerator.next("TK");
            repo.insertPayment(paymentNo, chargeId,
                    longOrNull(bill.get("person_id")), paid.negate(), 1, "REFUND-" + paymentNo, operatorId);
        }
        repo.updateChargeStatus(chargeId, 4);
        return detail(chargeId);
    }

    public Map<String, Object> latestBill(long personId, String item) { return repo.latestBill(personId, item); }

    /** 本人扫码支付（演示）：仅账单归属人、仅未缴清，金额取未缴余额 */
    @Transactional
    public Map<String, Object> payOwnBill(Long chargeId, long personId, Integer payMethod) {
        if (!demoPayment) throw new BizException(403, "模拟支付未启用，请联系财务缴费");
        Map<String, Object> bill = repo.findByIdForUpdate(chargeId);
        if (bill == null || !Long.valueOf(personId).equals(longOrNull(bill.get("person_id")))) {
            throw new BizException(404, "账单不存在");
        }
        int status = ((Number) bill.get("charge_status")).intValue();
        if (status == 3) throw new BizException("账单已作废");
        if (status == 4) throw new BizException("账单已退款");
        if (status == 2) return detail(chargeId);
        BigDecimal remain = dec(bill.get("amount")).subtract(repo.paidSumForUpdate(chargeId));
        if (remain.signum() <= 0) return detail(chargeId);
        int method = payMethod == null ? 3 : payMethod;
        if (method != 3 && method != 4) throw new BizException("仅支持微信或支付宝");
        return registerPayment(chargeId, personId, remain, method,
                "DEMO-" + codeGenerator.next("PAY"), personId);
    }

    /** 账单详情：主单 + 缴费明细 */
    public Map<String, Object> detail(Long id) {
        Map<String, Object> bill = repo.findById(id);
        if (bill == null) {
            throw new BizException(404, "收费单不存在：" + id);
        }
        Map<String, Object> out = new LinkedHashMap<>(bill);
        out.put("payments", repo.findPayments(id));
        return out;
    }

    public List<Map<String, Object>> pendingReadings() {
        return repo.pendingReadings();
    }

    public List<Map<String, Object>> pendingParkings() {
        return repo.pendingParkings();
    }

    public List<Map<String, Object>> feeStandards() {
        return repo.listStandards();
    }

    public List<Map<String, Object>> statistics() {
        return repo.statistics();
    }

    public List<Map<String, Object>> topUnpaid(Integer limit) {
        return repo.topUnpaid(limit == null || limit < 1 ? 10 : limit);
    }

    // ---------------- 开单 ----------------

    /**
     * 从抄表记录生成水电网费账单。
     */
    @Transactional
    public Map<String, Object> generateByMeter(Long readingId, String dueDate) {
        Map<String, Object> reading = repo.findReading(readingId);
        if (reading == null) {
            throw new BizException(404, "抄表记录不存在：" + readingId);
        }
        BigDecimal usage = dec(reading.get("usage_qty"));
        if (usage.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException("本期读数不高于上期读数，无法计费");
        }
        BigDecimal unitPrice = dec(reading.get("unit_price"));
        BigDecimal amount = usage.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);

        // 账单归属人：优先记在实际住户（当前有效入住记录）名下，没有住户再记房间负责人
        Long personId = longOrNull(reading.get("occupant_id"));
        if (personId == null) {
            personId = longOrNull(reading.get("manager_id"));
        }
        if (personId == null) {
            throw new BizException("该表计所属房间既没有在住人员、也没有负责人，无法开单");
        }

        String billNo = codeGenerator.next("SF");
        String period = str(reading.get("period"));
        String item = readingItemName(reading);
        repo.insertBill(billNo, personId, item, amount, period, defaultDueDate(dueDate),
                "METER", readingId,
                "抄表 " + str(reading.get("meter_no")) + " 用量 " + usage.stripTrailingZeros().toPlainString());
        return detail(repo.findIdByNo(billNo));
    }

    /**
     * 从停车记录生成临时车停车费。
     */
    @Transactional
    public Map<String, Object> generateByParking(Long parkingId, Long ownerPersonId, String dueDate) {
        if (repo.hasSelfServiceBill(parkingId)) {
            throw new BizException("该记录属于老师停车自助服务，已按包年或单次处理，请勿重复开单");
        }
        Map<String, Object> record = repo.findParking(parkingId);
        if (record == null) {
            throw new BizException(404, "停车记录不存在：" + parkingId);
        }
        Object exit = record.get("exit_time");
        if (exit == null) {
            throw new BizException("车辆尚未出场，无法计费");
        }
        if (ownerPersonId == null) {
            throw new BizException("请指定账单归属人");
        }
        String vehicleType = str(record.get("vehicle_type"));
        Map<String, Object> standard = repo.findStandard("停车费", vehicleType, LocalDate.now().toString());
        if (standard == null) {
            throw new BizException("没有找到「" + vehicleType + "」当前生效的停车收费标准");
        }
        int minutes = ((Number) record.get("park_minutes")).intValue();
        int free = standard.get("free_minutes") == null ? 0 : ((Number) standard.get("free_minutes")).intValue();
        int billable = Math.max(0, minutes - free);
        BigDecimal unitPrice = dec(standard.get("unit_price"));
        BigDecimal amount = unitPrice.multiply(BigDecimal.valueOf(billable)).setScale(2, RoundingMode.HALF_UP);

        String billNo = codeGenerator.next("SF");
        repo.insertBill(billNo, ownerPersonId, "停车费", amount,
                str(record.get("entry_time")).substring(0, 10), defaultDueDate(dueDate),
                "PARKING", parkingId,
                "车牌 " + str(record.get("plate_no")) + "，停放 " + minutes + " 分钟，免费 " + free + " 分钟");
        return detail(repo.findIdByNo(billNo));
    }

    /**
     * 手工开单：停车位租金、住宿费等按月计费的场景。
     */
    @Transactional
    public Map<String, Object> generateManual(Long personId, String chargeItem, String vehicleType,
                                              Integer months, String feePeriod, String dueDate,
                                              String remark) {
        if (personId == null) {
            throw new BizException("请指定账单归属人");
        }
        if (chargeItem == null || chargeItem.isBlank()) {
            throw new BizException("请选择收费项目");
        }
        int m = (months == null || months < 1) ? 1 : months;

        Map<String, Object> standard = repo.findStandard(chargeItem, vehicleType, LocalDate.now().toString());
        if (standard == null) {
            throw new BizException("没有找到「" + chargeItem + "」当前生效的收费标准");
        }
        BigDecimal unitPrice = dec(standard.get("unit_price"));
        BigDecimal amount = unitPrice.multiply(BigDecimal.valueOf(m)).setScale(2, RoundingMode.HALF_UP);

        String billNo = codeGenerator.next("SF");
        repo.insertBill(billNo, personId, chargeItem, amount,
                feePeriod == null || feePeriod.isBlank() ? m + " 个月" : feePeriod,
                defaultDueDate(dueDate), null, null,
                remark == null ? "手工开单" : remark);
        return detail(repo.findIdByNo(billNo));
    }

    /** 应收汇总（含住宿费/停车费/水电网费），按开单日期统计 */
    public Map<String, Object> summary(String from, String to) {
        var rows = repo.summary(from, to);
        BigDecimal rec = BigDecimal.ZERO, paid = BigDecimal.ZERO;
        int cnt = 0;
        for (var r : rows) {
            rec = rec.add(dec(r.get("receivable")));
            paid = paid.add(dec(r.get("paid")));
            cnt += ((Number) r.get("cnt")).intValue();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", rows);
        out.put("count", cnt);
        out.put("receivable", rec);
        out.put("paid", paid);
        out.put("unpaid", rec.subtract(paid));
        out.put("dateFrom", from);
        out.put("dateTo", to);
        return out;
    }

    // ---------------- 缴费 ----------------

    /**
     * 缴费登记：支持一张账单多次缴费，自动刷新账单状态。
     */
    @Transactional
    public Map<String, Object> registerPayment(Long chargeId, Long payerId, BigDecimal paidAmount,
                                               Integer payMethod, String transactionNo, Long operatorId) {
        Map<String, Object> bill = repo.findByIdForUpdate(chargeId);
        if (bill == null) {
            throw new BizException(404, "收费单不存在：" + chargeId);
        }
        int status = ((Number) bill.get("charge_status")).intValue();
        if (status == 3) {
            throw new BizException("该账单已作废，不能缴费");
        }
        if (status == 4) {
            throw new BizException("该账单已退款，不能缴费");
        }
        if (paidAmount == null || paidAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException("缴费金额必须大于 0");
        }
        BigDecimal receivable = dec(bill.get("amount"));
        BigDecimal paid = repo.paidSumForUpdate(chargeId);
        BigDecimal remain = receivable.subtract(paid);
        if (paidAmount.compareTo(remain) > 0) {
            throw new BizException("缴费金额超过未缴金额（未缴 " + remain.toPlainString() + " 元）");
        }
        if (payMethod == null) {
            throw new BizException("请选择支付方式");
        }
        // 非现金必须填写流水号
        if (payMethod != 1 && (transactionNo == null || transactionNo.isBlank())) {
            throw new BizException("非现金支付必须填写支付流水号");
        }

        String paymentNo = codeGenerator.next("JF");
        repo.insertPayment(paymentNo, chargeId,
                payerId == null ? longOrNull(bill.get("person_id")) : payerId,
                paidAmount, payMethod, transactionNo, operatorId);

        BigDecimal newPaid = paid.add(paidAmount);
        repo.updateChargeStatus(chargeId, newPaid.compareTo(receivable) >= 0 ? 2 : 1);
        if (newPaid.compareTo(receivable) >= 0) {
            // 收费模块只发布「已缴清」事实，停车等业务自行监听并决定是否放行/激活。
            events.publishEvent(new ChargePaidEvent(chargeId,
                    (String) bill.get("source_type"), longOrNull(bill.get("source_id"))));
        }
        return detail(chargeId);
    }

    @Transactional
    public Map<String, Object> voidBill(Long chargeId, String reason) {
        Map<String, Object> bill = repo.findByIdForUpdate(chargeId);
        if (bill == null) {
            throw new BizException(404, "收费单不存在：" + chargeId);
        }
        if (repo.paidSumForUpdate(chargeId).compareTo(BigDecimal.ZERO) > 0) {
            throw new BizException("该账单已有缴费记录，不能作废");
        }
        repo.voidBill(chargeId);
        return detail(chargeId);
    }

    // ---------------- 工具 ----------------

    private String readingItemName(Map<String, Object> reading) {
        String meterNo = str(reading.get("meter_no"));
        if (meterNo != null && meterNo.startsWith("WM")) {
            return "水电费";   // 水表
        }
        return "水电费";
    }

    private String defaultDueDate(String dueDate) {
        return (dueDate == null || dueDate.isBlank()) ? LocalDate.now().plusDays(15).toString() : dueDate;
    }

    private BigDecimal dec(Object v) {
        if (v == null) {
            return BigDecimal.ZERO;
        }
        if (v instanceof BigDecimal b) {
            return b;
        }
        return new BigDecimal(v.toString());
    }

    private Long longOrNull(Object v) {
        return v == null ? null : ((Number) v).longValue();
    }

    private String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
