package vn.edu.lms.course.dto.internal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * DTO hứng payload tối thiểu từ auth-service (GET /internal/users/{userId}).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthUserApiResponse(
        boolean success,
        AuthUserData data
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AuthUserData(
            UUID userId,
            String email,
            String fullName,
            String userName,
            String avatarUrl
    ) {}
}
