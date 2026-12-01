package com.ustb.asset.common.service;

import java.util.Map;

/**
 * 个人资产视图（跨模块）
 * <p>
 * 对应设计报告 8.1。此功能不属于任何单一模块，
 * 而是把四个模块的占用记录按工号聚合到一起，
 * 回答「这个人在全校占用了哪些空间资源」。
 */
public interface PersonalAssetService {

    /**
     * 查询指定工号的全部资产占用。
     *
     * @param empId 工号
     * @return 人员信息 + 工位 + 办公用房 + 周转住房 + 教学场地 四组结果
     */
    Map<String, Object> query(String empId);

    /**
     * 汇总统计：全校人员资产占用概览
     */
    Map<String, Object> overview();
}