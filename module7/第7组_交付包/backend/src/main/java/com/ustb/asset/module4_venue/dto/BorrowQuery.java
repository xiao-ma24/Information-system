package com.ustb.asset.module4_venue.dto;

import lombok.Data;

/**
 * 借用记录查询条件
 */
@Data
public class BorrowQuery {

    /** 场地编号 */
    private String roomId;

    /** 申请人工号 */
    private String empId;

    /** 借用日期 */
    private String borrowDate;

    /** 审核状态：0待审 1通过 2退回 */
    private String auditStatus;

    /** 页码，从 1 开始 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 10;
}