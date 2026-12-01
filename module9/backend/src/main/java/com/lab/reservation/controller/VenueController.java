package com.lab.reservation.controller;
import com.lab.reservation.common.Result;
import com.lab.reservation.entity.LabClosure;
import com.lab.reservation.service.VenueService;
import com.lab.reservation.vo.*;
import lombok.*;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;
import javax.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
@RestController @RequiredArgsConstructor
public class VenueController {
    private final VenueService venues;
    @GetMapping("/labs/{id}/availability") public Result<AvailabilityVO> availability(@PathVariable Long id,
            @RequestParam String date,@RequestParam String startTime,@RequestParam String endTime) {
        return Result.success(venues.availability(id,date,startTime,endTime));
    }
    @GetMapping("/labs/{id}/slots") public Result<List<TimeSlotVO>> slots(@PathVariable Long id,@RequestParam String date) {
        return Result.success(venues.slots(id,date));
    }
    @GetMapping("/labs/{id}/calendar") public Result<List<java.util.Map<String,Object>>> calendar(@PathVariable Long id,
            @RequestParam String dateFrom,@RequestParam String dateTo) {
        return Result.success(venues.calendar(id,dateFrom,dateTo));
    }
    @Data public static class ClosureRequest {
        @NotNull private LocalDateTime startAt;
        @NotNull private LocalDateTime endAt;
        @NotBlank @Size(max=500) private String reason;
    }
    @PostMapping("/labs/{id}/closures") public Result<LabClosure> close(@PathVariable Long id,@Valid @RequestBody ClosureRequest r) {
        return Result.success(venues.createClosure(id,r.getStartAt(),r.getEndAt(),r.getReason()));
    }
    @PostMapping("/lab-closures/{id}/cancel") public Result<Void> cancel(@PathVariable Long id) {
        venues.cancelClosure(id);return Result.success();
    }
}
