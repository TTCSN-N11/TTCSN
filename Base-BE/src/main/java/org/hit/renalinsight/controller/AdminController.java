package org.hit.renalinsight.controller;
import org.hit.renalinsight.service.AdminService;
import org.hit.renalinsight.domain.entity.UserType;
import org.hit.renalinsight.domain.dto.response.UserResponse;
import org.hit.renalinsight.base.PageResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
@RestController @RequestMapping("/api/admin")
public class AdminController {
    private final AdminService service;
    public AdminController(AdminService service) {this.service=service;}
    public record ReviewRequest(@NotNull Boolean approved) {}
    public record EnabledRequest(@NotNull Boolean enabled) {}
    public record TypeRequest(@NotNull UserType userType) {}
    @GetMapping("/accounts") public PageResponse<UserResponse> accounts(Authentication auth,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {return service.accounts((Long)auth.getPrincipal(),page,size);}
    @PatchMapping("/accounts/{id}/review") public UserResponse review(Authentication auth,@PathVariable Long id,@Valid @RequestBody ReviewRequest body) {return service.review((Long)auth.getPrincipal(),id,body.approved());}
    @PatchMapping("/accounts/{id}/enabled") public UserResponse enabled(Authentication auth,@PathVariable Long id,@Valid @RequestBody EnabledRequest body) {return service.enabled((Long)auth.getPrincipal(),id,body.enabled());}
    @PatchMapping("/accounts/{id}/type") public UserResponse type(Authentication auth,@PathVariable Long id,@Valid @RequestBody TypeRequest body) {return service.type((Long)auth.getPrincipal(),id,body.userType());}
    @GetMapping("/stats") public AdminService.AdminStats stats(Authentication auth,@ModelAttribute org.hit.renalinsight.domain.dto.request.PredictionFilter filter) {return service.stats((Long)auth.getPrincipal(),filter);}
}
