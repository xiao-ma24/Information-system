package com.ustb.logistics.module.schedule;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@Service
public class ScheduleService {

    private static final List<String> SHIFTS = List.of("早班", "中班", "晚班");

    private final ScheduleRepository repo;

    public ScheduleService(ScheduleRepository repo) {
        this.repo = repo;
    }

    public PageResult<Map<String, Object>> list(String dateFrom, String dateTo, Long personId,
                                                Integer status, String deptScope,
                                                Integer page, Integer size) {
        int p = (page == null || page < 1) ? 1 : page;
        int s = (size == null || size < 1 || size > 100) ? 20 : size;
        long total = repo.count(dateFrom, dateTo, personId, status, deptScope);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : repo.page(dateFrom, dateTo, personId, status, deptScope, (p - 1) * s, s);
        return PageResult.of(rows, total, p, s);
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> row = repo.findById(id);
        if (row == null) {
            throw new BizException(404, "排班记录不存在：" + id);
        }
        return row;
    }

    @Transactional
    public Map<String, Object> create(Long personId, String workDate, String shiftType,
                                      String startTime, String endTime, String workArea, Long creatorId) {
        if (personId == null) {
            throw new BizException("被排班人员不能为空");
        }
        if (workDate == null || workDate.isBlank()) {
            throw new BizException("排班日期不能为空");
        }
        if (shiftType == null || !SHIFTS.contains(shiftType)) {
            throw new BizException("班次只能是：" + String.join(" / ", SHIFTS));
        }
        if (startTime == null || endTime == null) {
            throw new BizException("开始时间和结束时间不能为空");
        }
        LocalDate date;
        LocalTime start;
        LocalTime end;
        try {
            date = LocalDate.parse(workDate);
            start = LocalTime.parse(startTime);
            end = LocalTime.parse(endTime);
        } catch (DateTimeParseException e) {
            throw new BizException("排班日期或时间格式不正确");
        }
        if (!start.isBefore(end)) {
            throw new BizException("结束时间必须晚于开始时间");
        }
        if (!repo.lockPerson(personId)) {
            throw new BizException("被排班人员不存在");
        }
        if (repo.exists(personId, workDate, shiftType)) {
            throw new BizException(409, "该人员当天已有同名班次");
        }
        var overlaps = repo.findOverlapping(personId, date, start, end);
        if (!overlaps.isEmpty()) {
            var conflict = overlaps.get(0);
            throw new BizException(409, "与已有" + conflict.get("shift_type") + "（"
                    + conflict.get("start_time") + "–" + conflict.get("end_time") + "）时间重叠");
        }
        repo.insert(personId, workDate, shiftType, startTime, endTime, workArea, creatorId);
        Long id = repo.findIdByPersonDateShift(personId, workDate, shiftType);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> changeStatus(Long id, Integer status) {
        var row = detail(id);
        if (status == null || (status != 1 && status != 2)) {
            throw new BizException("排班只能确认或取消");
        }
        int current = ((Number) row.get("schedule_status")).intValue();
        if (current == status) {
            return row;
        }
        if (current == 2) {
            throw new BizException(409, "已取消的排班不能恢复");
        }
        if (repo.updateStatus(id, current, status) == 0) {
            throw new BizException(409, "排班状态已变化，请刷新后重试");
        }
        return detail(id);
    }

    @Transactional
    public void delete(Long id) {
        detail(id);
        repo.delete(id);
    }

    public List<Map<String, Object>> dailySummary(String dateFrom, String dateTo, String deptScope) {
        return repo.dailySummary(dateFrom, dateTo, deptScope);
    }

    public List<Map<String, Object>> workload(String dateFrom, String dateTo, String deptScope) {
        return repo.workload(dateFrom, dateTo, deptScope);
    }
}
