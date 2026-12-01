package com.ustb.asset.module4_venue.service;

import com.ustb.asset.module4_venue.dto.BorrowQuery;
import com.ustb.asset.module4_venue.dto.BorrowRequest;
import com.ustb.asset.module4_venue.entity.Borrow;
import com.ustb.asset.module4_venue.entity.Room;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * 教学场地服务接口
 */
public interface VenueService {

    /** 查询全部教学场地 */
    List<Room> listVenues();

    /** 按子类型查询教学场地（subtype 为空则返回全部） */
    List<Room> listVenuesBySubtype(String subtype, String orgId);

    /** 分页查询教学场地：可按子类型、楼栋、关键字筛选 */
    Map<String, Object> pageVenues(String subtype, String buildingId, String keyword,
                                   String labCategory, Integer pageNum, Integer pageSize);

    /** 查询全部楼栋（供前端筛选下拉框） */
    List<Map<String, Object>> listBuildings();

    /** 查询教室类型统计（各子类型的数量与总容量） */
    List<Map<String, Object>> statBySubtype();

    /** 查询实验室专业类别统计 */
    List<Map<String, Object>> statLabCategory();

    /** 查询某场地某日已被占用的时段 */
    List<Borrow> listOccupied(String roomId, LocalDate date);

    /** 提交借用申请（含类型、容量、时段冲突三项校验） */
    Borrow apply(BorrowRequest req);

    /** 分页查询借用记录 */
    Map<String, Object> pageBorrow(BorrowQuery q);

    /** 审核借用申请：result 传 1 通过，2 退回；退回时 reason 记录原因 */
    void audit(Long borrowId, String result, String auditorId, String reason);

    /** 撤销待审申请 */
    void cancel(Long borrowId);

    /** 查询某场地的设备清单 */
    List<Map<String, Object>> listDevices(String roomId);

    /** 查询全部可用资产（供设备关联时选择） */
    List<Map<String, Object>> listAssets(String keyword);

    /** 新增或更新场地设备关联（同一场地同一资产视为一条） */
    void saveDevice(String roomId, String assetId, Integer quantity);

    /** 撤除场地设备关联（逻辑删除：rel_status 置 0） */
    void removeDevice(Long relId);
}