package com.group13.postgraduate.modules.m1.controller;

import java.util.*;
import java.nio.charset.StandardCharsets;
import jakarta.validation.Valid;
import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m1.model.dto.ProgressRequest;
import com.group13.postgraduate.modules.m1.model.entity.StudentReference;
import com.group13.postgraduate.modules.m1.service.TrainingProgressService;
import com.group13.postgraduate.modules.m1.repository.JdbcTrainingProgressRepository.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m1/progress")
public class TrainingProgressController {
    private final TrainingProgressService service;
    public TrainingProgressController(TrainingProgressService service){this.service=service;}
    @GetMapping("/students") public ApiResponse<List<StudentReference>> students(){return ApiResponse.ok(service.students());}
    @GetMapping public ApiResponse<List<Check>> list(@RequestParam(required=false) String studentId){return ApiResponse.ok(service.list(studentId));}
    @GetMapping("/students/{id}") public ApiResponse<Map<String,Object>> overview(@PathVariable String id){return ApiResponse.ok(service.overview(id));}
    @PostMapping("/students/{id}/rules") public ApiResponse<Rule> rule(@PathVariable String id,@Valid @RequestBody ProgressRequest.Rule input){return ApiResponse.ok(service.rule(id,input));}
    @PostMapping("/students/{id}/course-evidence") public ApiResponse<Void> evidence(@PathVariable String id,@Valid @RequestBody ProgressRequest.Evidence input){service.evidence(id,input);return ApiResponse.ok(null);}
    @PostMapping("/students/{id}/checks") public ApiResponse<Map<String,Object>> create(@PathVariable String id,@Valid @RequestBody ProgressRequest.Create input){return ApiResponse.ok(service.create(id,input));}
    @GetMapping("/checks/{id}") public ApiResponse<Map<String,Object>> detail(@PathVariable String id){return ApiResponse.ok(service.detail(id));}
    @GetMapping("/checks/{id}/summary") public ApiResponse<Map<String,Object>> summary(@PathVariable String id){return ApiResponse.ok(service.summary(id));}
    @PostMapping("/checks/{id}/publish") public ApiResponse<Map<String,Object>> review(@PathVariable String id,@Valid @RequestBody ProgressRequest.Review input){return ApiResponse.ok(service.review(id,input));}
    @PostMapping("/checks/{id}/send-degree") public ApiResponse<Handoff> send(@PathVariable String id,@Valid @RequestBody ProgressRequest.Send input){return ApiResponse.ok(service.sendToDegree(id,input));}
    @PostMapping("/checks/{id}/corrections") public ApiResponse<Map<String,Object>> correction(@PathVariable String id,@Valid @RequestBody ProgressRequest.Correction input){return ApiResponse.ok(service.correction(id,input));}
    @PostMapping("/checks/{id}/corrections/{cid}/{action:submit|withdraw|guide|accept|return}")
    public ApiResponse<Map<String,Object>> action(@PathVariable String id,@PathVariable String cid,@PathVariable String action,@Valid @RequestBody ProgressRequest.Action input){return ApiResponse.ok(service.correctionAction(id,cid,action,input));}
    @PostMapping(value="/checks/{id}/corrections/{cid}/materials",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Material> upload(@PathVariable String id,@PathVariable String cid,@RequestParam MultipartFile file){return ApiResponse.ok(service.upload(id,cid,file));}
    @GetMapping("/checks/{id}/corrections/{cid}/materials/{mid}")
    public ResponseEntity<byte[]> download(@PathVariable String id,@PathVariable String cid,@PathVariable String mid){
        var f=service.download(id,cid,mid);return ResponseEntity.ok().contentType(MediaType.parseMediaType(f.metadata().mediaType()))
            .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(f.metadata().fileName(),StandardCharsets.UTF_8).build().toString())
            .header("X-Content-Type-Options","nosniff").header(HttpHeaders.CACHE_CONTROL,"no-store").body(f.bytes());
    }
}
