package com.lab.reservation.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "分页响应体")
public class PageResult<T> {

    @Schema(description = "数据记录列表")
    private List<T> records;
    @Schema(description = "总记录数", example = "100")
    private long total;
    @Schema(description = "当前页码", example = "1")
    private long page;
    @Schema(description = "每页数量", example = "10")
    private long size;
    @Schema(description = "总页数", example = "10")
    private long pages;

    public PageResult(List<T> records, long total, long page, long size, long pages) {
        this.records = records;
        this.total = total;
        this.page = page;
        this.size = size;
        this.pages = pages;
    }
}
