package com.lab.reservation.controller;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.entity.RescheduleRequest;
import com.lab.reservation.service.RescheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;
import javax.validation.Valid;
import javax.validation.constraints.*;
@RestController @RequiredArgsConstructor @Validated
public class RescheduleController {
    private final RescheduleService changes;
    @PostMapping("/reservations/{id}/reschedules") public Result<RescheduleRequest> submit(@PathVariable Long id,@Valid @RequestBody RescheduleDTO.Create body) {return Result.success(changes.submit(id,body));}
    @PostMapping("/reschedules/{id}/review") public Result<Void> review(@PathVariable Long id,@Valid @RequestBody RescheduleDTO.Review body) {changes.review(id,body);return Result.success();}
    @PostMapping("/reschedules/{id}/withdraw") public Result<Void> withdraw(@PathVariable Long id) {changes.withdraw(id);return Result.success();}
    @GetMapping("/reschedules") public Result<PageResult<RescheduleRequest>> list(@RequestParam(required=false) Long reservationId,
            @RequestParam(defaultValue="1") @Min(1) int page,@RequestParam(defaultValue="10") @Min(1) @Max(100) int size) {
        return Result.success(changes.list(reservationId,page,size));
    }
}
