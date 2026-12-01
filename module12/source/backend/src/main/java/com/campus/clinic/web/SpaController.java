package com.campus.clinic.web;

import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SpaController {

    private final Resource index;

    public SpaController(@Value("${clinic.spa-index:file:./dist/index.html}") Resource index) {
        this.index = index;
    }

    @GetMapping({"/", "/student", "/student/{page}", "/staff", "/staff/{page}", "/workspace", "/workspace/{page}",
        "/pharmacy", "/health", "/operations"})
    public ResponseEntity<Resource> index() {
        if (!index.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
            .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
            .header("Cache-Control", "no-store")
            .body(index);
    }
}
