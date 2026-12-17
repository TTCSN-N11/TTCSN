package org.hit.renalinsight.domain.dto.response;

import java.time.LocalDate;
import java.util.List;

public record PredictionSummaryResponse(long total, long completed, long failed, long ckdRisk, long normal, Double riskPercentage,
    List<UsageDay> dailyUsage) {
    public record UsageDay(LocalDate date,long requests) {}
}
