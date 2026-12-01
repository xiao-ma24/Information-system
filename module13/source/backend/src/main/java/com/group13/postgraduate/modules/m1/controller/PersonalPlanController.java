package com.group13.postgraduate.modules.m1.controller;
import java.util.*;
import jakarta.validation.Valid;
import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.RegisteredTrainingScheme;
import com.group13.postgraduate.modules.m1.service.PersonalPlanService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m1/training-plans")
public class PersonalPlanController {
    private final PersonalPlanService plans;
    public PersonalPlanController(PersonalPlanService plans) {this.plans=plans;}
    @GetMapping("/students") public ApiResponse<List<Map<String,Object>>> students(){return ApiResponse.ok(plans.students());}
    @PutMapping("/students/{id}/context") public ApiResponse<Void> context(@PathVariable String id,@Valid @RequestBody PersonalPlanRequest.Context input){plans.context(id,input);return ApiResponse.ok(null);}
    @GetMapping("/schemes") public ApiResponse<List<RegisteredTrainingScheme>> schemes(@RequestParam(required=false) String studentId){return ApiResponse.ok(plans.schemes(studentId));}
    @PostMapping("/schemes") public ApiResponse<RegisteredTrainingScheme> register(@Valid @RequestBody SchemeDefinition input){return ApiResponse.ok(plans.register(input));}
    @GetMapping public ApiResponse<List<Map<String,Object>>> list(@RequestParam(required=false) String studentId){return ApiResponse.ok(plans.list(studentId));}
    @GetMapping("/{id}") public ApiResponse<Map<String,Object>> detail(@PathVariable String id){return ApiResponse.ok(plans.detail(id));}
    @PostMapping public ApiResponse<Map<String,Object>> create(@Valid @RequestBody PersonalPlanRequest.Create input){return ApiResponse.ok(plans.create(input));}
    @PutMapping("/{id}") public ApiResponse<Map<String,Object>> save(@PathVariable String id,@Valid @RequestBody PersonalPlanRequest input){return ApiResponse.ok(plans.save(id,input));}
    @PostMapping("/{id}/{action:submit|approve|teacher-return|confirm|admin-return|cancel}")
    public ApiResponse<Map<String,Object>> act(@PathVariable String id,@PathVariable String action,@Valid @RequestBody PersonalPlanRequest.Action input){return ApiResponse.ok(plans.act(id,action,input));}
}
