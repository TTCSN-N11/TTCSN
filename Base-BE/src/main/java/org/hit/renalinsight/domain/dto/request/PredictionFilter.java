package org.hit.renalinsight.domain.dto.request;

import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.hit.renalinsight.exception.ApiException;
import org.springframework.http.HttpStatus;

/** UTC interval: from inclusive, to exclusive. Empty fields mean no filter. */
public record PredictionFilter(Long patientId, String patientCode,
    @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) Instant from,
    @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) Instant to,
    String outcome, String status) {
    public PredictionFilter {
        patientCode=clean(patientCode); outcome=clean(outcome); status=clean(status);
        if(from!=null && to!=null && !from.isBefore(to)) throw bad("from must be before to");
        if(outcome!=null && !java.util.Set.of("CKD_RISK","NORMAL").contains(outcome)) throw bad("Invalid outcome");
        if(status!=null && !java.util.Set.of("COMPLETED","FAILED","PENDING").contains(status)) throw bad("Invalid status");
        if(patientId!=null && patientId<1) throw bad("Invalid patientId");
        if(patientCode!=null && patientCode.length()>80) throw bad("Patient code is too long");
    }
    public static PredictionFilter all() { return new PredictionFilter(null,null,null,null,null,null); }
    private static String clean(String value) {return value==null || value.isBlank()?null:value.strip();}
    private static ApiException bad(String message) {return new ApiException(HttpStatus.BAD_REQUEST,message);}
}
