package org.hit.renalinsight.domain.dto.response;
public record BatchRowResponse(int row,PredictionResponse prediction,String error,String expectedOutcome,Double accuracy) {}
