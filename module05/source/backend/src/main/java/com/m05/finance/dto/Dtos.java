package com.m05.finance.dto;

import java.math.BigDecimal;
import java.util.List;

public final class Dtos {

    private Dtos() {
    }

    public record User(String username, String name, String no, String roleCode, String roleName,
                       String dept, List<String> perms) {
    }

    public record LoginReq(String username, String password) {
    }

    public record SsoTicketReq(String studentNo, String returnUrl) {
    }

    public record SsoTicketLoginReq(String ticket) {
    }

    public record SsoTicketResult(String ticket, String redirectUrl, String returnUrl, int expiresIn) {
    }

    public record Bill(String id, String item, String period, BigDecimal amount, String status,
                       String due, String payNo) {
    }

    public record Payment(String id, String no, String item, BigDecimal amount, String channel,
                          String time, String status) {
    }

    /** 供学籍系统按学号查询“是否缴清”，不暴露登录账号与密码信息。 */
    public record FeeStatus(String studentNo, String studentName, boolean cleared, int billCount,
                            int unpaidCount, BigDecimal totalAmount, BigDecimal unpaidAmount,
                            BigDecimal paidAmount, String lastPaidAt, String checkedAt,
                            List<Bill> bills) {
    }

    /** 财务审核时的预算余额提醒，不改变单据本身。 */
    public record BudgetCheck(String account, boolean found, BigDecimal quota, BigDecimal used,
                              BigDecimal balance, BigDecimal requested, BigDecimal afterBalance,
                              boolean sufficient, BigDecimal executionRate, String message) {
    }

    /** 未缴费名单按学生汇总，金额为待缴账单合计。 */
    public record UnpaidStudent(String studentNo, String studentName, String dept, int billCount,
                                int unpaidCount, BigDecimal totalUnpaid, int overdueCount,
                                BigDecimal overdueAmount, String oldestDue, int maxOverdueDays,
                                String lastPaidAt, List<Bill> bills) {
    }

    public record DocItem(String subject, String note, BigDecimal amount) {
    }

    public record DocHistory(String node, String by, String time, String opinion) {
    }

    public record Doc(String id, String username, String type, String applicant, String applicantNo,
                      String dept, String summary, BigDecimal amount, String account, String inboundNo,
                      String invoiceNo, BigDecimal assetAmount, String status, String createdAt,
                      List<DocItem> items, List<DocHistory> history) {
    }

    public record CreateDocReq(String type, String dept, String summary, BigDecimal amount,
                              String account, String inboundNo, String invoiceNo, BigDecimal assetAmount,
                              List<DocItem> items) {
    }

    public record DecisionReq(String action, String comment) {
    }

    public record PayReq(String channel) {
    }

    public record PayslipItem(String code, String name, BigDecimal amount) {
    }

    public record Payslip(String month, String username, String batch, BigDecimal gross, BigDecimal social,
                          BigDecimal tax, BigDecimal other, BigDecimal net, String paidAt,
                          List<PayslipItem> items) {
    }

    public record Account(String code, String unit, String project, BigDecimal quota, BigDecimal used,
                          BigDecimal balance, String status, String date) {
    }

    public record BudgetApplicationEvent(String node, String by, String time, String opinion) {
    }

    public record BudgetApplication(String id, String applicant, String applicantNo, String dept, String unit,
                                    int year, String project, String projectName, BigDecimal quota,
                                    BigDecimal approvedQuota, BigDecimal preQuota, String reason,
                                    String status, String accountCode, String createdAt, String reviewedBy,
                                    String reviewedAt, String reviewOpinion,
                                    List<BudgetApplicationEvent> history) {
    }

    public record BudgetApplicationReq(Integer year, String project, String projectName, BigDecimal quota,
                                       String reason) {
    }

    public record BudgetReviewReq(String action, String opinion, BigDecimal approvedQuota) {
    }

    public record BudgetPrequota(Long id, String unit, int year, String project, String projectName,
                                 BigDecimal preQuota, String remark, String setBy, String setAt) {
    }

    public record BudgetPrequotaReq(String unit, Integer year, String project, String projectName,
                                    BigDecimal preQuota, String remark) {
    }

    public record Recon(String id, String payer, BigDecimal amount, String time, String result,
                        String recordNo) {
    }

    public record SettleReq(String recordNo) {
    }

    // ---------- 工资核算 ----------

    public record PayrollItem(String code, String name, String direction, String calcType,
                              boolean taxable, boolean socialBase, int sortNo, boolean enabled) {
    }

    public record PayrollRate(String effectiveFrom, BigDecimal pensionRate, BigDecimal medicalRate,
                              BigDecimal unemploymentRate, BigDecimal housingRate, BigDecimal taxThreshold,
                              BigDecimal socialMin, BigDecimal socialMax, BigDecimal housingMin,
                              BigDecimal housingMax, BigDecimal workDays) {
    }

    public record SalaryStandard(String username, String name, String no, String dept, int gradeLevel,
                                 BigDecimal baseSalary, BigDecimal postSalary, BigDecimal gradeSalary,
                                 BigDecimal performanceBase, BigDecimal hourlyRate, BigDecimal titleCoef,
                                 BigDecimal allowance, BigDecimal socialBase, BigDecimal housingBase,
                                 BigDecimal specialDeduction, String bankAccount, String effectiveFrom,
                                 String status) {
    }

    public record SalaryStandardReq(String username, Integer gradeLevel, String effectiveFrom, BigDecimal baseSalary,
                                    BigDecimal postSalary, BigDecimal gradeSalary, BigDecimal performanceBase,
                                    BigDecimal hourlyRate, BigDecimal titleCoef, BigDecimal allowance,
                                    BigDecimal socialBase, BigDecimal housingBase, BigDecimal specialDeduction,
                                    String bankAccount, String status) {
    }

    public record SalaryGrade(int gradeLevel, String gradeName, BigDecimal baseSalary, BigDecimal postSalary,
                              BigDecimal gradeSalary, BigDecimal performanceBase, BigDecimal hourlyRate,
                              BigDecimal titleCoef, BigDecimal allowance, String effectiveFrom, String status) {
    }

    public record PayrollBatch(String id, String batchNo, String payMonth, String scope, String status,
                               int headCount, BigDecimal totalGross, BigDecimal totalSocial,
                               BigDecimal totalHousing, BigDecimal totalTax, BigDecimal totalOther,
                               BigDecimal totalNet, String createdBy, String createdAt, String submittedAt,
                               String reviewedBy, String reviewedAt, String approvedAt, String approvalOpinion,
                               String approvalAttachment, String paidAt, String archivedAt, String remark) {
    }

    public record PayrollBatchReq(String payMonth, String scope, String remark) {
    }

    public record PayrollDetailItem(String code, String name, String direction, BigDecimal amount,
                                    boolean taxable, String formula) {
    }

    public record PayrollDetail(String username, String name, String no, String dept, BigDecimal gross,
                                BigDecimal social, BigDecimal housing, BigDecimal tax, BigDecimal otherDeduct,
                                BigDecimal net, String deptStatus, String confirmedBy, String confirmedAt,
                                String bankAccount, List<PayrollDetailItem> items, List<String> warnings) {
    }

    public record PayrollInputReq(BigDecimal attendanceDays, BigDecimal absenceDays, String leaveType,
                                  BigDecimal actualHours, BigDecimal deptCoef, BigDecimal personalCoef,
                                  BigDecimal otherEarn, BigDecimal otherDeduct, String remark) {
    }

    public record PayrollApproveReq(String opinion, String attachment) {
    }

    public record PayrollAdjustmentReq(String username, String targetMonth, String type, BigDecimal amount,
                                       String reason) {
    }

    public record PayrollAdjustment(String id, String targetMonth, String username, String name, String type,
                                    BigDecimal amount, String reason, String status, String createdBy,
                                    String createdAt) {
    }

    public record PayrollAppealReq(String payMonth, String reason) {
    }

    public record PayrollAppeal(String id, String username, String name, String payMonth, String reason,
                                String status, String reply, String createdAt, String repliedAt) {
    }

    // ---------- 测试数据管理 ----------

    public record DemoSummary(int students, int bills, int unpaidBills, int payments, int documents,
                              int accounts) {
    }

    public record DemoStudent(String username, String no, String name, String dept, int billCount,
                              int unpaidCount, BigDecimal unpaidAmount) {
    }

    public record DemoBillUpdateReq(String item, String period, BigDecimal amount, String status,
                                    String due, String payNo) {
    }

    public record DemoGenerateReq(Integer students, Integer billsPerStudent) {
    }
}
