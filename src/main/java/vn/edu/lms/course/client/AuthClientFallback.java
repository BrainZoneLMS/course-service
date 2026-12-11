package vn.edu.lms.course.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vn.edu.lms.course.dto.internal.AuthUserApiResponse;

import java.util.UUID;

/**
 * Fallback fail-open cho AuthClient khi auth-service bị lỗi hoặc timeout.
 */
@Slf4j
@Component
public class AuthClientFallback implements AuthClient {

    @Override
    public AuthUserApiResponse getUserById(UUID userId) {
        log.warn("AuthClient fallback triggered for userId: {}. Emitting event without enriched email.", userId);
        return new AuthUserApiResponse(false, null);
    }
}
