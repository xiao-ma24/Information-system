package com.lab.reservation.controller.teaching;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.Result;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.teaching.TeachingDTO;
import com.lab.reservation.entity.RescheduleRequest;
import com.lab.reservation.service.teaching.TeachingService;
import com.lab.reservation.vo.teaching.TeachingCourseVO;
import com.lab.reservation.vo.teaching.AvailableTeachingLab;
import com.lab.reservation.vo.teaching.TeachingSessionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;

@Tag(name = "教学排课", description = "教学课程维护、单次/批量排课、课次查询、改期与取消")
@Validated
@RestController
@RequestMapping("/teaching")
@RequiredArgsConstructor
public class TeachingController {

    private final TeachingService teachingService;

    @Operation(summary = "创建课程", description = "教师只能创建自己的课程；管理员可指定教师代建")
    @PostMapping("/courses")
    public Result<TeachingCourseVO> createCourse(@Valid @RequestBody TeachingDTO.CourseCreate request) {
        return Result.success(teachingService.createCourse(request));
    }

    @Operation(summary = "分页查询课程", description = "教师仅查看本人课程；管理员可查看全部")
    @GetMapping("/courses")
    public Result<PageResult<TeachingCourseVO>> listCourses(
            @Parameter(description = "学期") @RequestParam(required = false) String semester,
            @Parameter(description = "状态 active/inactive") @RequestParam(required = false) String status,
            @Parameter(description = "课程代码或名称关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "教师ID（管理员筛选）") @RequestParam(required = false) Long teacherId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        TeachingDTO.CourseQuery query = new TeachingDTO.CourseQuery();
        query.setSemester(semester);
        query.setStatus(status);
        query.setKeyword(keyword);
        query.setTeacherId(teacherId);
        query.setPage(page);
        query.setSize(size);
        return Result.success(teachingService.listCourses(query));
    }

    @Operation(summary = "课程详情")
    @GetMapping("/courses/{id}")
    public Result<TeachingCourseVO> getCourse(@PathVariable Long id) {
        return Result.success(teachingService.getCourse(id));
    }

    @Operation(summary = "更新课程")
    @PutMapping("/courses/{id}")
    public Result<TeachingCourseVO> updateCourse(@PathVariable Long id,
                                                 @Valid @RequestBody TeachingDTO.CourseUpdate request) {
        return Result.success(teachingService.updateCourse(id, request));
    }

    @Operation(summary = "停用课程", description = "存在有效课次时返回 6004；停用后保留全部历史课次")
    @PostMapping("/courses/{id}/deactivate")
    public Result<TeachingCourseVO> deactivateCourse(@PathVariable Long id) {
        return Result.success(teachingService.deactivateCourse(id));
    }

    @Operation(summary = "恢复启用课程")
    @PostMapping("/courses/{id}/activate")
    public Result<TeachingCourseVO> activateCourse(@PathVariable Long id) {
        return Result.success(teachingService.activateCourse(id));
    }

    @Operation(summary = "单次排课", description = "固定 sourceType=teaching，自动生成 approved 根预约并绑定课次")
    @PostMapping("/courses/{id}/sessions")
    public Result<TeachingSessionVO> createSession(@PathVariable Long id,
                                                   @Valid @RequestBody TeachingDTO.SessionCreate request) {
        return Result.success(teachingService.createSession(id, request));
    }

    @Operation(summary = "批量排课（1-16课次）", description = "同一事务写入，任一课次冲突或非法则整批回滚")
    @PostMapping("/courses/{id}/session-batches")
    public Result<List<TeachingSessionVO>> createSessionBatch(
            @PathVariable Long id,
            @RequestBody TeachingDTO.SessionBatchCreate request) {
        return Result.success(teachingService.createSessionBatch(id, request));
    }

    @Operation(summary = "分页查询课次", description = "按课程、学期、周次、日期范围筛选；始终展示根预约最新安排")
    @GetMapping("/sessions")
    public Result<PageResult<TeachingSessionVO>> listSessions(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String semester,
            @RequestParam(required = false) Integer weekNo,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        TeachingDTO.SessionQuery query = new TeachingDTO.SessionQuery();
        query.setCourseId(courseId);
        query.setSemester(semester);
        query.setWeekNo(weekNo);
        query.setDateFrom(dateFrom);
        query.setDateTo(dateTo);
        query.setStatus(status);
        query.setPage(page);
        query.setSize(size);
        return Result.success(teachingService.listSessions(query));
    }

    @Operation(summary = "课次详情")
    @GetMapping("/sessions/{id}")
    public Result<TeachingSessionVO> getSession(@PathVariable Long id) {
        return Result.success(teachingService.getSession(id));
    }

    @Operation(summary = "申请课次改期（调课）", description = "校验课程归属后转调公共 RescheduleService.submit")
    @PostMapping("/sessions/{id}/reschedules")
    public Result<RescheduleRequest> submitReschedule(@PathVariable Long id,
                                                      @Valid @RequestBody RescheduleDTO.Create request) {
        return Result.success(teachingService.submitReschedule(id, request));
    }

    @GetMapping("/sessions/{id}/available-labs")
    public Result<List<AvailableTeachingLab>> availableLabs(@PathVariable Long id, @RequestParam String date,
            @RequestParam String startTime, @RequestParam String endTime) {
        return Result.success(teachingService.availableLabs(id, date, startTime, endTime));
    }

    @Operation(summary = "管理员停课", description = "调用公共取消并遵守最少提前取消时限，保留历史课次记录")
    @PostMapping("/sessions/{id}/cancel")
    public Result<Void> cancelSession(@PathVariable Long id, @Valid @RequestBody TeachingDTO.Cancellation request) {
        teachingService.cancelSession(id, request.getReason());
        return Result.success();
    }
}
