package com.ustb.asset.module1_job.service;

import com.ustb.asset.module4_venue.entity.Room;
import com.ustb.asset.module2_office.entity.SpaceUsage;

import java.util.List;
import java.util.Map;

/**
 * 办公工位服务接口（成员 1）
 * <p>
 * 与办公用房共用 ast_space_usage 表（usage_type = 2），
 * 区别在于：一个教职工可以占用多个工位，但一间办公室只能有一人。
 */
public interface JobService {

    /** 分页查询工位 */
    Map<String, Object> pageJobs(String buildingId, String keyword, String status, String orgId,
                                 Integer pageNum, Integer pageSize);

    /** 楼栋列表（含工位数与已用数） */
    List<Map<String, Object>> listBuildings();

    /** 工位统计 */
    Map<String, Object> stat();

    /** 分页查询工位占用记录 */
    Map<String, Object> pageUsage(String keyword, String buildingId,
                                  Integer pageNum, Integer pageSize);

    /** 按人员查询其占用的全部工位 */
    List<Map<String, Object>> listByEmployee(String empId);

    /** 分配工位 */
    SpaceUsage assign(String roomId, String empId, String startDate);

    /** 批量分配（一个部门的人一次性分到某栋楼） */
    Map<String, Object> batchAssign(List<String> roomIds, String empId, String startDate);

    /** 释放工位 */
    void release(Long usageId, String endDate);

    /** 工位变更：先释放原工位，再占用新工位（同一事务） */
    Map<String, Object> transfer(Long usageId, String newRoomId, String changeDate);

    /** 人员调动触发自动释放（按工号释放其名下所有工位） */
    Map<String, Object> releaseByEmployee(String empId, String changeDate);
}