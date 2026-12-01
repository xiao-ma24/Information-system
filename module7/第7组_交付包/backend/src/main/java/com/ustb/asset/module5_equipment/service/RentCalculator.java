package com.ustb.asset.module5_equipment.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 校外借用租金核算器
 * <p>
 * 规则全部集中在这里，任何地方要算租金都调它，保证口径统一、可复称。
 *
 * <h3>计算公式</h3>
 * <pre>
 *   租金 = 资产原值 × 日费率 × 借用天数 × 时长折扣
 * </pre>
 *
 * <h3>日费率</h3>
 * 按资产类别取占原值的比例，见 {@link #RATE_BY_TYPE}：
 * <pre>
 *   大型仪器  0.30% / 天
 *   电子设备  0.20% / 天
 *   教学设备  0.15% / 天
 *   家具      0.05% / 天
 *   构筑物    0.05% / 天
 * </pre>
 *
 * <h3>时长折扣</h3>
 * <pre>
 *   ≤ 7 天    不打折（1.00）
 *   8 ~ 30 天 8 折（0.80）
 *   &gt; 30 天   6 折（0.60）
 * </pre>
 */
@Component
public class RentCalculator {

    /** 日费率：占资产原值的比例 */
    public static final Map<Integer, BigDecimal> RATE_BY_TYPE = new LinkedHashMap<>();

    static {
        RATE_BY_TYPE.put(5, new BigDecimal("0.0005"));   // 家具     0.05%/天
        RATE_BY_TYPE.put(6, new BigDecimal("0.0005"));   // 构筑物   0.05%/天
        RATE_BY_TYPE.put(7, new BigDecimal("0.0015"));   // 教学设备 0.15%/天
        RATE_BY_TYPE.put(8, new BigDecimal("0.0020"));   // 电子设备 0.20%/天
        RATE_BY_TYPE.put(9, new BigDecimal("0.0030"));   // 大型仪器 0.30%/天
    }

    /** 默认日费率：类别未知时按教学设备算 */
    private static final BigDecimal DEFAULT_RATE = new BigDecimal("0.0015");

    /** 计费天数 */
    public int daysBetween(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            return 0;
        }
        long d = ChronoUnit.DAYS.between(from, to);
        // 当天借当天还，至少算 1 天
        return d <= 0 ? 1 : (int) d;
    }

    /** 按类别取日费率 */
    public BigDecimal rateOf(Integer assetType) {
        if (assetType == null) {
            return DEFAULT_RATE;
        }
        return RATE_BY_TYPE.getOrDefault(assetType, DEFAULT_RATE);
    }

    /** 按时长取折扣 */
    public BigDecimal discountOf(int days) {
        if (days <= 7) {
            return new BigDecimal("1.00");
        }
        if (days <= 30) {
            return new BigDecimal("0.80");
        }
        return new BigDecimal("0.60");
    }

    /**
     * 完整核算。
     *
     * @param origValue 资产原值
     * @param assetType 资产类别
     * @param borrowDate 借出日期
     * @param dueDate    应还日期
     * @return 含天数、费率、折扣、租金明细的结果
     */
    public Map<String, Object> calculate(BigDecimal origValue, Integer assetType,
                                         LocalDate borrowDate, LocalDate dueDate) {
        int days = daysBetween(borrowDate, dueDate);
        BigDecimal rate = rateOf(assetType);
        BigDecimal discount = discountOf(days);
        BigDecimal amount = calc(origValue, rate, days, discount);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rentDays", days);
        m.put("unitPrice", rate);
        m.put("discount", discount);
        m.put("rentAmount", amount);
        // 给前端展示用的说明文字
        m.put("formula", String.format("原值 %s × 费率 %s × %d 天 × 折扣 %s = %s 元",
                origValue == null ? "0" : origValue.toPlainString(),
                rate.multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP) + "%",
                days, discount.toPlainString(), amount.toPlainString()));
        return m;
    }

    /** 纯计算：原值 × 费率 × 天数 × 折扣 */
    public BigDecimal calc(BigDecimal origValue, BigDecimal rate, int days, BigDecimal discount) {
        if (origValue == null || rate == null || discount == null) {
            return BigDecimal.ZERO;
        }
        return origValue
                .multiply(rate)
                .multiply(BigDecimal.valueOf(days))
                .multiply(discount)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** 费率百分比文字，如 "0.30%" */
    public String rateText(Integer assetType) {
        return rateOf(assetType)
                .multiply(new BigDecimal("100"))
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString() + "%";
    }

    /** 全部费率表，供前端展示 */
    public Map<String, String> allRates() {
        Map<String, String> out = new LinkedHashMap<>();
        out.put("大型仪器（9）", "0.30% / 天");
        out.put("电子设备（8）", "0.20% / 天");
        out.put("教学设备（7）", "0.15% / 天");
        out.put("家具（5）", "0.05% / 天");
        out.put("构筑物（6）", "0.05% / 天");
        return out;
    }
}