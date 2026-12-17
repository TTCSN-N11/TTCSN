package org.hit.renalinsight.domain.dto.request;
import jakarta.validation.constraints.*;
import org.hit.renalinsight.domain.entity.UserType;
public record RegisterRequest(
    @NotBlank @Email @Size(max=255) String email,
    @NotBlank @Size(min=8,max=72)
    @Pattern(regexp="(?s)^(?=.*[A-Z])(?=.*[0-9]).*$", message="Password must contain an uppercase letter and a digit") String password,
    @NotBlank @Size(max=120) String fullName,
    UserType userType
) {
    @AssertTrue(message="Password must be at most 72 UTF-8 bytes")
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isPasswordByteLengthValid() {return password==null || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=72;}
    @Override public String toString() {return "RegisterRequest[credentials redacted]";}
}
