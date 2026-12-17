package org.hit.renalinsight.service.ai;

public record AiPrediction(String outcome) {
    public AiPrediction {
        if (!"CKD_RISK".equals(outcome) && !"NORMAL".equals(outcome)) {
            throw new IllegalArgumentException("AI outcome must be CKD_RISK or NORMAL");
        }
    }
}
