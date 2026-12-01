package com.lab.reservation.controller;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.ResourceDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.service.*;
import com.lab.reservation.vo.LabVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;
@RestController @RequiredArgsConstructor
public class ResourceController {
    private final ResourceService resources;
    private final EquipmentStateService states;
    @GetMapping("/labs/search") public Result<PageResult<LabVO>> search(@Valid ResourceDTO.Query query) {return Result.success(resources.search(query));}
    @GetMapping("/equipment/{id}/config") public Result<EquipmentConfig> config(@PathVariable Long id) {return Result.success(resources.get(id));}
    @PutMapping("/equipment/{id}/config") public Result<EquipmentConfig> config(@PathVariable Long id,@Valid @RequestBody ResourceDTO.Config body) {return Result.success(resources.configure(id,body));}
    @DeleteMapping("/equipment/{id}/config") public Result<Void> delete(@PathVariable Long id) {resources.deleteConfig(id);return Result.success();}
    @PostMapping("/equipment/{id}/state") public Result<EquipmentStateRecord> state(@PathVariable Long id,@Valid @RequestBody ResourceDTO.State body) {return Result.success(states.transition(id,body.getStatus(),body.getReason()));}
}
