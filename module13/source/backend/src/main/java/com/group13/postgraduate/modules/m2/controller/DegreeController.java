package com.group13.postgraduate.modules.m2.controller;

import java.util.*;
import java.nio.charset.StandardCharsets;
import org.springframework.http.*;
import org.springframework.web.multipart.MultipartFile;
import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m2.service.*;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m2/cases")
public class DegreeController {
    private final DegreeService service;
    public DegreeController(DegreeService service) { this.service = service; }

    @GetMapping public ApiResponse<?> list() { return ApiResponse.ok(service.list()); }
    @GetMapping("/handled") public ApiResponse<?> handled() { return ApiResponse.ok(service.handled()); }
    @GetMapping("/advisor") public ApiResponse<?> advisor() { return ApiResponse.ok(service.myAdvisor()); }
    @GetMapping("/draft") public ApiResponse<?> draft(@RequestParam String scope) {
        return ApiResponse.ok(service.draft(scope,null));
    }
    @PutMapping("/draft") public ApiResponse<?> saveDraft(@RequestParam String scope,@RequestBody Map<String,String> fields) {
        return ApiResponse.ok(service.draft(scope,fields));
    }
    @GetMapping("/{id}") public ApiResponse<?> detail(@PathVariable String id) { return ApiResponse.ok(service.detail(id)); }
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<?> create(@RequestPart("data") Map<String,String> data,@RequestPart("file") MultipartFile file,
            @RequestPart(value="supplement",required=false) List<MultipartFile> supplement) {
        return ApiResponse.ok(service.create(data,file,supplement==null ? List.of() : supplement));
    }
    @GetMapping("/{id}/files/{fileId}")
    public ResponseEntity<byte[]> download(@PathVariable String id,@PathVariable String fileId) {
        var file=service.download(id,fileId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.name(),StandardCharsets.UTF_8).build().toString())
            .contentType(MediaType.parseMediaType(file.type())).body(file.bytes());
    }
    @PostMapping(value="/{id}/{step}",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<?> submit(@PathVariable String id,@PathVariable DegreeStep step,
            @RequestPart("data") Map<String,String> data,@RequestPart("file") MultipartFile file,
            @RequestPart(value="supplement",required=false) List<MultipartFile> supplement) {
        service.act(id,step,data,file,supplement==null ? List.of() : supplement);
        return ApiResponse.ok(null);
    }
    @PostMapping(value="/{id}/{step}",consumes=MediaType.APPLICATION_JSON_VALUE) public ApiResponse<?> act(@PathVariable String id, @PathVariable DegreeStep step,
            @RequestBody Map<String,String> data) {
        service.act(id, step, data,null,List.of());
        return ApiResponse.ok(null);
    }
}
