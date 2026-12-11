package vn.edu.lms.course.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import vn.edu.lms.course.client.AuthClient;
import vn.edu.lms.course.domain.entity.OutboxEvent;
import vn.edu.lms.course.domain.enums.OutboxStatus;
import vn.edu.lms.course.dto.internal.AuthUserApiResponse;
import vn.edu.lms.course.repository.OutboxEventRepository;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Helper chuẩn hóa DomainEventEnvelope và làm giàu thông tin giảng viên (email, tên)
 * trước khi ghi vào bảng outbox_events để notification-service gửi thông báo & email.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CourseOutboxEventHelper {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<AuthClient> authClientProvider;

    public void emitCourseEvent(
            UUID courseId,
            UUID instructorId,
            String courseTitle,
            String eventType,
            Map<String, Object> payload
    ) {
        Map<String, Object> enrichedPayload = new LinkedHashMap<>();
        if (courseId != null) {
            enrichedPayload.put("courseId", courseId);
        }
        if (courseTitle != null && !courseTitle.isBlank()) {
            enrichedPayload.put("courseTitle", courseTitle);
        }
        if (instructorId != null) {
            enrichedPayload.put("instructorId", instructorId);
        }
        if (payload != null) {
            enrichedPayload.putAll(payload);
        }

        enrichInstructorProfile(instructorId, enrichedPayload);

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", UUID.randomUUID().toString());
        envelope.put("eventType", eventType);
        envelope.put("timestamp", OffsetDateTime.now().toString());
        envelope.put("correlationId", UUID.randomUUID().toString());
        envelope.put("producer", "course-service");
        envelope.put("version", "1.0");
        envelope.put("payload", enrichedPayload);

        try {
            String envelopeJson = objectMapper.writeValueAsString(envelope);
            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .aggregateType("COURSE")
                    .aggregateId(courseId)
                    .eventType(eventType)
                    .payload(envelopeJson)
                    .status(OutboxStatus.PENDING)
                    .build();
            outboxEventRepository.save(outboxEvent);
            log.debug("Emitted outbox event: type={}, aggregateId={}", eventType, courseId);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Lỗi tuần tự hóa OutboxEvent payload", e);
        }
    }

    private void enrichInstructorProfile(UUID instructorId, Map<String, Object> payload) {
        if (instructorId == null || authClientProvider == null) {
            return;
        }
        AuthClient authClient = authClientProvider.getIfAvailable();
        if (authClient == null) {
            return;
        }

        try {
            AuthUserApiResponse response = authClient.getUserById(instructorId);
            AuthUserApiResponse.AuthUserData user = response != null ? response.data() : null;
            if (user == null) {
                return;
            }

            if (isNonBlank(user.email()) && !payload.containsKey("instructorEmail")) {
                payload.put("instructorEmail", user.email().trim());
            }
            String displayName = firstNonBlank(user.fullName(), user.userName(), user.email());
            if (displayName != null && !payload.containsKey("instructorName")) {
                payload.put("instructorName", displayName);
            }
        } catch (Exception ex) {
            // Fail-open: không để lỗi tra cứu auth-service làm rollback nghiệp vụ duyệt khóa học
            log.warn("Không thể tra cứu thông tin giảng viên {} từ auth-service: {}", instructorId, ex.getMessage());
        }
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (isNonBlank(candidate)) {
                return candidate.trim();
            }
        }
        return null;
    }
}
