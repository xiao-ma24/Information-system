package com.ustb.asset.module5_equipment.service;

import com.ustb.asset.module5_equipment.entity.AssetBorrow;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 设备资产服务接口
 * <p>
 * 覆盖：资产台账查询、校内借用、校外借用（两级审核 + 租金）、归还、逾期管理。
 */
public interface EquipmentService {

    // ==================== 资产台账 ====================

    /** 分页查询资产台账 */
    Map<String, Object> pageAssets(Integer assetType, String assetStatus, String keyword,
                                   Integer pageNum, Integer pageSize);

    /** 资产类别统计 */
    List<Map<String, Object>> statByType();

    /** 资产详情（含借用历史） */
    Map<String, Object> assetDetail(String assetId);

    // ==================== 借用记录 ====================

    /** 分页查询借用记录 */
    Map<String, Object> pageBorrows(String borrowStatus, String borrowScope,
                                    String keyword, Integer pageNum, Integer pageSize);

    /** 校内借用登记（无需审核，不收费） */
    AssetBorrow borrow(String assetId, String empId, String borrowDate,
                       String dueDate, String purpose);

    /** 校外借用申请（提交后进入两级审核，同时锁定资产） */
    AssetBorrow applyOffsite(String assetId, String applicantEmpId,
                             String borrowerUnit, String borrowerContact,
                             String borrowDate, String dueDate,
                             String purpose, String contractNo);

    /** 校外借用审核：stage 传 1 初审 / 2 终审；result 传 1 通过 / 2 驳回 */
    Map<String, Object> audit(Long borrowId, Integer stage, String result,
                              String auditorId, String opinion);

    /** 租金试算：不写库，只返回计算结果 */
    Map<String, Object> previewRent(String assetId, String borrowDate, String dueDate);

    /** 租金表 */
    Map<String, String> rentRates();

    // ==================== 归还与统计 ====================

    /** 归还登记（校外借用会结算实际租金） */
    void giveBack(Long borrowId, String returnDate);

    /** 资产当前是否可借 */
    boolean isAvailable(String assetId);

    /** 借用统计 */
    Map<String, Object> borrowStat();

    /** 刷新超期状态 */
    int refreshOverdue(String today);
}