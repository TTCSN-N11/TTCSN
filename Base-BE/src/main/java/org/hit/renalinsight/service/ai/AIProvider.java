package org.hit.renalinsight.service.ai;

import org.hit.renalinsight.domain.dto.request.PredictionRequest;

public interface AIProvider {
    AiPrediction predict(PredictionRequest request);
}
