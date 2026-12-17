package org.hit.renalinsight.domain.dto.response;

import java.time.Instant;

public record AuthResponse(String accessToken, String tokenType, Instant expiresAt, UserResponse user) {}
