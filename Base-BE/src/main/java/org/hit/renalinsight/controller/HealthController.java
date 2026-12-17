package org.hit.renalinsight.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.*;

@io.swagger.v3.oas.annotations.security.SecurityRequirements
@RestController
@RequestMapping("/api/health")
public class HealthController {
    @GetMapping public Map<String, String> health() { return Map.of("status", "UP", "service", "renal-insight-backend"); }
}
