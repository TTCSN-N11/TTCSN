package org.hit.renalinsight.domain.dto.response;

import java.util.List;

public record PredictionInputsResponse(List<String> fields, List<String> requiredFields) {}
