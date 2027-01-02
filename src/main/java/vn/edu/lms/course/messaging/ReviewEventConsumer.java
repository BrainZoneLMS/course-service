package vn.edu.lms.course.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.client.CommunityClient;
import vn.edu.lms.course.domain.entity.ConsumedEvent;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.dto.internal.CommunityRatingBreakdownResponse;
import vn.edu.lms.course.repository.ConsumedEventRepository;
import vn.edu.lms.course.repository.CourseRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Consumer idempotent lắng nghe sự kiện đánh giá từ community-service (community.review.posted)
 * và đồng bộ rating_avg, rating_count vào bảng courses.
 * Bắt buộc gắn @Lazy(false) vì course-service đang bật spring.main.lazy-initialization: true.
 */
@Slf4j
@Component
@Lazy(false)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.rabbitmq.consumer.enabled", havingValue = "true", matchIfMissing = true)
public class ReviewEventConsumer {

    private static final String DEFAULT_EVENT_TYPE = "COURSE_REVIEWED";
    private static final String PRODUCER_COMMUNITY = "community-service";

    private final CourseRepository courseRepository;
    private final ConsumedEventRepository consumedEventRepository;
    private final CommunityClient communityClient;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = "${app.rabbitmq.consumer.review-queue:course.review.events.queue}")
    @Transactional
    public void handleReviewEvent(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            log.warn("Received empty review event message; ignoring.");
            return;
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawMessage);
        } catch (Exception ex) {
            log.warn("Invalid JSON in review event message; ignoring to prevent poison-message loop: {}", ex.getMessage());
            return;
        }

        UUID eventId = parseUuidOrNull(root.path("eventId").asText(null));
        if (eventId != null && consumedEventRepository.existsById(eventId)) {
            log.debug("Duplicate review event id={} already consumed; skipping.", eventId);
            return;
        }

        String courseIdRaw = root.path("payload").path("courseId").asText(null);
        if (courseIdRaw == null || courseIdRaw.isBlank()) {
            courseIdRaw = root.path("courseId").asText(null);
        }
        UUID courseId = parseUuidOrNull(courseIdRaw);
        if (courseId == null) {
            log.warn("Review event missing valid courseId (eventId={}); ignoring.", eventId);
            return;
        }

        CommunityRatingBreakdownResponse breakdown = communityClient.getCourseRatingBreakdown(courseId);
        if (breakdown == null) {
            throw new IllegalStateException("CommunityService returned null breakdown for courseId=" + courseId);
        }

        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId).orElse(null);
        if (course != null) {
            BigDecimal avg = breakdown.ratingAvg() != null
                    ? BigDecimal.valueOf(breakdown.ratingAvg()).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            int count = breakdown.totalReviews() != null ? breakdown.totalReviews().intValue() : 0;
            course.setRatingAvg(avg);
            course.setRatingCount(count);
            courseRepository.save(course);
            log.info("Synced rating for courseId={}: ratingAvg={}, ratingCount={}", courseId, avg, count);
        } else {
            log.warn("Course {} not found or soft-deleted when syncing review event {}", courseId, eventId);
        }

        if (eventId != null) {
            String eventType = root.path("eventType").asText(DEFAULT_EVENT_TYPE);
            if (eventType == null || eventType.isBlank()) {
                eventType = DEFAULT_EVENT_TYPE;
            }
            consumedEventRepository.save(ConsumedEvent.builder()
                    .eventId(eventId)
                    .eventType(eventType)
                    .producer(PRODUCER_COMMUNITY)
                    .build());
        }
    }

    private UUID parseUuidOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
