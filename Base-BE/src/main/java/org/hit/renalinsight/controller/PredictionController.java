package org.hit.renalinsight.controller;
import org.hit.renalinsight.service.*;
import org.hit.renalinsight.base.PageResponse;
import org.hit.renalinsight.domain.dto.request.PredictionRequest;
import org.hit.renalinsight.domain.dto.request.PredictionFilter;
import org.hit.renalinsight.domain.dto.response.*;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
@RestController @RequestMapping("/api/predictions")
public class PredictionController {
    private final PredictionService service;private final BatchService batch;
    public PredictionController(PredictionService service,BatchService batch) {this.service=service;this.batch=batch;}
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public PredictionResponse predict(Authentication auth,@Valid @RequestBody PredictionRequest request) {return service.predict((Long)auth.getPrincipal(),request);}
    @PostMapping(value="/batch",consumes="multipart/form-data")
    public List<BatchRowResponse> batch(Authentication auth,@RequestPart("file") MultipartFile file) {return batch.process((Long)auth.getPrincipal(),file);}
    @GetMapping public PageResponse<PredictionResponse> history(Authentication auth,@ModelAttribute PredictionFilter filter,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {return service.history((Long)auth.getPrincipal(),filter,page,size);}
    @GetMapping(value="/export",produces="text/csv")
    public org.springframework.http.ResponseEntity<byte[]> export(Authentication auth,@ModelAttribute PredictionFilter filter) {
        return org.springframework.http.ResponseEntity.ok()
            .header("Content-Disposition","attachment; filename=screening-history.csv")
            .header("Cache-Control","no-store")
            .contentType(org.springframework.http.MediaType.parseMediaType("text/csv;charset=UTF-8"))
            .body(service.exportCsv((Long)auth.getPrincipal(),filter));
    }
    @GetMapping("/inputs") public PredictionInputsResponse inputs(Authentication auth) {return service.inputs((Long)auth.getPrincipal());}
    @GetMapping("/{id}") public PredictionResponse detail(Authentication auth,@PathVariable Long id) {return service.detail((Long)auth.getPrincipal(),id);}
    @GetMapping("/statistics") public PredictionSummaryResponse statistics(Authentication auth,@ModelAttribute PredictionFilter filter) {return service.statistics((Long)auth.getPrincipal(),filter);}
    @GetMapping("/summary") public PredictionSummaryResponse summary(Authentication auth,@ModelAttribute PredictionFilter filter) {return service.summary((Long)auth.getPrincipal(),filter);}
}
