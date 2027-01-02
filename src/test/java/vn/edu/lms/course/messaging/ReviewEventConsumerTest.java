package vn.edu.lms.course.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.edu.lms.course.client.CommunityClient;
import vn.edu.lms.course.domain.entity.ConsumedEvent;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.dto.internal.CommunityRatingBreakdownResponse;
import vn.edu.lms.course.repository.ConsumedEventRepository;
import vn.edu.lms.course.repository.CourseRepository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewEventConsumerTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private ConsumedEventRepository consumedEventRepository;

    @Mock
    private CommunityClient communityClient;

    private ReviewEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new ReviewEventConsumer(
                courseRepository,
                consumedEventRepository,
                communityClient,
                new ObjectMapper()
        );
    }

    @Test
    void handleReviewEvent_created_updatesCourseRatingAndSavesConsumedEvent() {
        UUID eventId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        Course course = Course.builder()
                .courseId(courseId)
                .ratingAvg(BigDecimal.ZERO)
                .ratingCount(0)
                .build();

        String json = """
                {
                  "eventId": "%s",
                  "eventType": "COURSE_REVIEWED",
                  "payload": {
                    "courseId": "%s",
                    "action": "CREATED",
                    "rating": 5
                  }
                }
                """.formatted(eventId, courseId);

        when(consumedEventRepository.existsById(eventId)).thenReturn(false);
        when(communityClient.getCourseRatingBreakdown(courseId))
                .thenReturn(new CommunityRatingBreakdownResponse(courseId, 4.5, 2L));
        when(courseRepository.findByCourseIdAndDeletedAtIsNull(courseId))
                .thenReturn(Optional.of(course));

        consumer.handleReviewEvent(json);

        assertEquals(new BigDecimal("4.50"), course.getRatingAvg());
        assertEquals(2, course.getRatingCount());
        verify(courseRepository).save(course);

        ArgumentCaptor<ConsumedEvent> consumedCaptor = ArgumentCaptor.forClass(ConsumedEvent.class);
        verify(consumedEventRepository).save(consumedCaptor.capture());
        assertEquals(eventId, consumedCaptor.getValue().getEventId());
        assertEquals("COURSE_REVIEWED", consumedCaptor.getValue().getEventType());
        assertEquals("community-service", consumedCaptor.getValue().getProducer());
    }

    @Test
    void handleReviewEvent_duplicateEventId_skipsProcessing() {
        UUID eventId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        String json = """
                {
                  "eventId": "%s",
                  "eventType": "COURSE_REVIEWED",
                  "payload": { "courseId": "%s" }
                }
                """.formatted(eventId, courseId);

        when(consumedEventRepository.existsById(eventId)).thenReturn(true);

        consumer.handleReviewEvent(json);

        verify(communityClient, never()).getCourseRatingBreakdown(any());
        verify(courseRepository, never()).save(any());
        verify(consumedEventRepository, never()).save(any());
    }

    @Test
    void handleReviewEvent_deletedAllReviews_resetsRatingToZero() {
        UUID eventId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        Course course = Course.builder()
                .courseId(courseId)
                .ratingAvg(new BigDecimal("5.00"))
                .ratingCount(1)
                .build();

        String json = """
                {
                  "eventId": "%s",
                  "eventType": "COURSE_REVIEWED",
                  "payload": {
                    "courseId": "%s",
                    "action": "DELETED"
                  }
                }
                """.formatted(eventId, courseId);

        when(consumedEventRepository.existsById(eventId)).thenReturn(false);
        when(communityClient.getCourseRatingBreakdown(courseId))
                .thenReturn(new CommunityRatingBreakdownResponse(courseId, 0.0, 0L));
        when(courseRepository.findByCourseIdAndDeletedAtIsNull(courseId))
                .thenReturn(Optional.of(course));

        consumer.handleReviewEvent(json);

        assertEquals(new BigDecimal("0.00"), course.getRatingAvg());
        assertEquals(0, course.getRatingCount());
        verify(courseRepository).save(course);
        verify(consumedEventRepository).save(any(ConsumedEvent.class));
    }

    @Test
    void handleReviewEvent_missingCourseId_ignoresSafely() {
        String json = """
                {
                  "eventId": "%s",
                  "eventType": "COURSE_REVIEWED",
                  "payload": {}
                }
                """.formatted(UUID.randomUUID());

        assertDoesNotThrow(() -> consumer.handleReviewEvent(json));

        verify(communityClient, never()).getCourseRatingBreakdown(any());
        verify(courseRepository, never()).save(any());
        verify(consumedEventRepository, never()).save(any());
    }
}
