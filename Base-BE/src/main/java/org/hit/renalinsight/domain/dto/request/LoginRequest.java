package org.hit.renalinsight.domain.dto.request;

import jakarta.validation.constraints.*;

public record LoginRequest(
    @NotBlank @Email String email,
    @NotBlank String password
) {
    @Override public String toString() {return "LoginRequest[credentials redacted]";}
}
