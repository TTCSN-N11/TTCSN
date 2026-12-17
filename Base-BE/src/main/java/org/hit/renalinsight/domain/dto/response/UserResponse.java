package org.hit.renalinsight.domain.dto.response;
import java.time.Instant;
import org.hit.renalinsight.domain.entity.*;
public record UserResponse(Long id, String email, String fullName, Role role, UserType userType,
                           UserType requestedUserType, boolean enabled, Instant createdAt) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(),user.getEmail(),user.getFullName(),user.getRole(),
            user.getUserType(),user.getRequestedUserType(),user.isEnabled(),user.getCreatedAt());
    }
}
