package org.hit.renalinsight.domain.dto.request;
import jakarta.validation.constraints.*;
public record PatientRequest(@NotBlank @Size(max=80) @Pattern(regexp="[A-Za-z0-9_-]+") String patientCode,
                             Long patientAccountId) {}
