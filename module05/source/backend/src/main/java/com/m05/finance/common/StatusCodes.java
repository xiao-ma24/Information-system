package com.m05.finance.common;

/** G05 字典要求状态字段为 CHAR(2)，统一在这里做中文状态与两位码的互转。 */
public final class StatusCodes {

    private StatusCodes() {
    }

    // 单据：与《统一数据字典》对齐 —— 00 草稿、01 待审、02 已付款(审核通过)、03 已退回、04 已作废
    // 前端仍用八态文案，这里把中间的"待签批/待制单/待付款"折叠进 01 与 02
    public static String claimCode(String label) {
        if (label == null) {
            return "00";
        }
        return switch (label) {
            case "草稿" -> "00";
            case "待签批", "待审核" -> "01";
            case "待制单", "待付款", "已付款" -> "02";
            case "已退回" -> "03";
            case "已作废" -> "04";
            default -> "00";
        };
    }

    // 预算申请：01 待审、02 已通过、03 已退回
    public static String budgetCode(String label) {
        if ("已通过".equals(label)) {
            return "02";
        }
        if ("已退回".equals(label)) {
            return "03";
        }
        return "01";
    }

    // 收费：01 待审、02 已审（实收金额由 received_amount 决定，状态码只表审核）
    public static String chargeCode(String label) {
        return "已缴".equals(label) ? "02" : "01";
    }

    // 预算账号：01 正常、02 冻结、03 未启用、04 注销
    public static String accountCode(String label) {
        return "冻结".equals(label) ? "02" : "01";
    }
}
