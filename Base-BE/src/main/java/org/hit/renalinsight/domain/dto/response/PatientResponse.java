package org.hit.renalinsight.domain.dto.response;
import org.hit.renalinsight.domain.entity.PatientRecord;
import java.time.Instant;
public record PatientResponse(Long id,String patientCode,Long patientAccountId,boolean selfAssessment,Instant createdAt) {
    public static PatientResponse from(PatientRecord p) {
        return new PatientResponse(p.getId(),p.getPatientCode(),p.getPatientAccountId(),p.isSelfAssessment(),p.getCreatedAt());
    }
}
