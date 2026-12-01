package com.ustb.asset.common.selfcheck.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.common.selfcheck.service.SelfCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 系统自审查接口
 * <p>
 * 在用户提交申请之前调用，一次性返回所有可发现的问题，
 * 避免「提交 → 被打回 → 改 → 再提交」的往返。
 * <p>
 * 所有接口均为只读查询，不写数据库。
 */
@RestController
@RequestMapping("/api/selfcheck")
@RequiredArgsConstructor
public class SelfCheckController {

    private final SelfCheckService selfCheckService;

    /**
     * 场地借用预检。
     */
    @PostMapping("/venue")
    public Result<Map<String, Object>> venue(@RequestBody Map<String, Object> body) {
        String roomId = str(body.get("roomId"));
        String empId = str(body.get("empId"));
        LocalDate date = date(body.get("borrowDate"));
        String ts = str(body.get("timeStart"));
        String te = str(body.get("timeEnd"));
        Integer num = integer(body.get("personNum"));

        List<SelfCheckService.Issue> issues =
                selfCheckService.checkVenue(roomId, empId, date, ts, te, num);
        return Result.success(selfCheckService.result(issues));
    }

    /**
     * 设备借用预检。
     */
    @PostMapping("/asset")
    public Result<Map<String, Object>> asset(@RequestBody Map<String, Object> body) {
        String assetId = str(body.get("assetId"));
        String empId = str(body.get("empId"));
        LocalDate borrow = date(body.get("borrowDate"));
        LocalDate due = date(body.get("dueDate"));
        boolean offsite = Boolean.TRUE.equals(body.get("offsite"));

        List<SelfCheckService.Issue> issues =
                selfCheckService.checkAsset(assetId, empId, borrow, due, offsite);
        return Result.success(selfCheckService.result(issues));
    }

    /**
     * 工位 / 用房分配预检。
     *
     * @param kind job=工位，office=用房
     */
    @PostMapping("/assign")
    public Result<Map<String, Object>> assign(@RequestParam String kind,
                                              @RequestBody Map<String, Object> body) {
        String roomId = str(body.get("roomId"));
        String empId = str(body.get("empId"));
        boolean isJob = !"office".equalsIgnoreCase(kind);

        List<SelfCheckService.Issue> issues =
                selfCheckService.checkAssign(roomId, empId, isJob);
        return Result.success(selfCheckService.result(issues));
    }

    // ---------------- 参数转换 ----------------

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private Integer integer(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.valueOf(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDate date(Object o) {
        if (o == null) return null;
        try {
            return LocalDate.parse(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }
}