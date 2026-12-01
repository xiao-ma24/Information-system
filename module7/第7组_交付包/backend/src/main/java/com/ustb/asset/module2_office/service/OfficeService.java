package com.ustb.asset.module2_office.service;

import com.ustb.asset.module2_office.entity.AreaStandard;
import com.ustb.asset.module2_office.entity.OverAreaFee;
import com.ustb.asset.module2_office.entity.SpaceUsage;

import java.util.List;
import java.util.Map;

/**
 * 办公场地服务接口（成员 2：办公用房 + 办公工位）
 */
public interface OfficeService {

    // ==================== 空间查询 ====================

    /** 分页查询办公用房 / 工位（roomType：01 用房，02 工位） */
    Map<String, Object> pageSpaces(String roomType, String buildingId, String keyword, String status,
                                   String orgId, Integer pageNum, Integer pageSize);

    /** 楼栋列表（含各楼房间数） */
    List<Map<String, Object>> listBuildings();

    /** 空间类型统计 */
    List<Map<String, Object>> statByType();

    // ==================== 分配管理 ====================

    /** 分页查询占用登记 */
    Map<String, Object> pageUsage(Integer usageType, String keyword, Integer pageNum, Integer pageSize);

    /** 分配房间或工位 */
    SpaceUsage assign(String roomId, String empId, Integer usageType, String startDate);

    /** 释放房间或工位 */
    void release(Long usageId, String endDate);

    /** 变更（先释放后占用，同一事务） */
    Map<String, Object> transfer(Long usageId, String newRoomId, String changeDate);

    // ==================== 面积标准 ====================

    /** 查询全部面积标准 */
    List<AreaStandard> listStandards();

    /** 新增或更新面积标准 */
    void saveStandard(String title, java.math.BigDecimal requiredArea, String validFrom, String remark);

    // ==================== 超标计费 ====================

    /** 分页查询计费单 */
    Map<String, Object> pageFees(String keyword, String payStatus, Integer feeYear,
                                 Integer pageNum, Integer pageSize);

    /** 计算某条用房登记的年度超标费用 */
    OverAreaFee calcFee(Long usageId, Integer year);

    /** 批量生成年度计费单 */
    Map<String, Object> batchCalcFee(Integer year);

    /** 登记缴费 */
    void payFee(Long feeId);

    /** 计费统计：按职称汇总 */
    List<Map<String, Object>> statFee();

    /** 单价配置（元/平米·年） */
    java.math.BigDecimal getUnitPrice();
}