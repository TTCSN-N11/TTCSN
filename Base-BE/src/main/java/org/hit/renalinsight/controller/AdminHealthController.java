package org.hit.renalinsight.controller;

import org.hit.renalinsight.service.SystemHealthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/health")
public class AdminHealthController {
    private final SystemHealthService service;
    public AdminHealthController(SystemHealthService service) {this.service=service;}
    @GetMapping public ResponseEntity<SystemHealthService.SystemHealth> health() {
        return ResponseEntity.ok().header("Cache-Control","no-store").body(service.check());
    }
}
