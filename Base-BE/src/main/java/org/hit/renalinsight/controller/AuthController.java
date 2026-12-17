package org.hit.renalinsight.controller;
import org.hit.renalinsight.service.AuthService;

import org.hit.renalinsight.domain.dto.request.*;
import org.hit.renalinsight.domain.dto.response.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;
    public AuthController(AuthService service) { this.service = service; }

    @io.swagger.v3.oas.annotations.security.SecurityRequirements
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) { return service.register(request); }

    @io.swagger.v3.oas.annotations.security.SecurityRequirements
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) { return service.login(request); }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) { return service.current((Long) authentication.getPrincipal()); }
}
