package org.hit.renalinsight.domain.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PredictionRequest(
    @NotNull @DecimalMin("20") @DecimalMax("200") BigDecimal bp,
    @NotNull BigDecimal sg,
    @NotNull @Min(0) @Max(5) Integer al,
    @NotNull @Min(0) @Max(5) Integer su,
    @NotNull @Pattern(regexp = "normal|abnormal") String rbc,
    @NotNull @DecimalMin("0") @DecimalMax("500") BigDecimal bu,
    @NotNull @DecimalMin("0") @DecimalMax("50") BigDecimal sc,
    @NotNull @DecimalMin("100") @DecimalMax("180") BigDecimal sod,
    @NotNull @DecimalMin("1") @DecimalMax("10") BigDecimal pot,
    @NotNull @DecimalMin("0") @DecimalMax("25") BigDecimal hemo,
    @JsonAlias("wbcc") @NotNull @DecimalMin("0") @DecimalMax("100000") BigDecimal wc,
    @JsonAlias("rbcc") @NotNull @DecimalMin("0") @DecimalMax("10") BigDecimal rc,
    @NotNull @Pattern(regexp = "yes|no") String htn,
    Long patientId
) {
    public static final List<String> FEATURES = List.of(
        "bp", "sg", "al", "su", "rbc", "bu", "sc", "sod", "pot", "hemo", "wc", "rc", "htn"
    );
    private static final List<BigDecimal> SPECIFIC_GRAVITIES =
        List.of("1.005", "1.010", "1.015", "1.020", "1.025").stream().map(BigDecimal::new).toList();

    public PredictionRequest {
        rbc = normalizeCategory(rbc);
        htn = normalizeCategory(htn);
        if ("true".equals(htn)) htn = "yes";
        if ("false".equals(htn)) htn = "no";
    }

    private static String normalizeCategory(String value) {
        return value == null || value.isBlank() ? null : value.strip().toLowerCase(Locale.ROOT);
    }

    @AssertTrue(message = "sg must be 1.005, 1.010, 1.015, 1.020 or 1.025")
    @JsonIgnore
    public boolean isSpecificGravityValid() {
        return sg == null || SPECIFIC_GRAVITIES.stream().anyMatch(value -> value.compareTo(sg) == 0);
    }

    public Map<String, Object> clinicalFeatures() {
        Map<String, Object> features = new LinkedHashMap<>();
        features.put("bp", bp);
        features.put("sg", sg);
        features.put("al", al);
        features.put("su", su);
        features.put("rbc", rbc);
        features.put("bu", bu);
        features.put("sc", sc);
        features.put("sod", sod);
        features.put("pot", pot);
        features.put("hemo", hemo);
        features.put("wc", wc);
        features.put("rc", rc);
        features.put("htn", htn);
        return features;
    }
}
