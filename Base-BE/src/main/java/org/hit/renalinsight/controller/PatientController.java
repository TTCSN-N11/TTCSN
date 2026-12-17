package org.hit.renalinsight.controller;
import org.hit.renalinsight.service.PatientService;
import org.hit.renalinsight.domain.dto.request.PatientRequest;
import org.hit.renalinsight.domain.dto.response.PatientResponse;
import org.hit.renalinsight.base.PageResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
@RestController @RequestMapping("/api/patients")
public class PatientController {
    private final PatientService service;
    public PatientController(PatientService service) {this.service=service;}
    @GetMapping public PageResponse<PatientResponse> list(Authentication auth,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {return service.list((Long)auth.getPrincipal(),page,size);}
    @GetMapping("/{id}") public PatientResponse get(Authentication auth,@PathVariable Long id) {return PatientResponse.from(service.readable((Long)auth.getPrincipal(),id));}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public PatientResponse create(Authentication auth,@Valid @RequestBody PatientRequest request) {return service.create((Long)auth.getPrincipal(),request);}
}
