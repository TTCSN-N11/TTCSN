package org.hit.renalinsight.domain.dto.response;

import java.time.Instant;
import java.util.Map;

public record PredictionResponse(
    Long id, Long patientId, String patientCode, String status, String outcome,
    String failureReason, Instant createdAt, Map<String, Object> measurements, String disclaimer
) {}
