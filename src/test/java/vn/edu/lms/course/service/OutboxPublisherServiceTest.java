package vn.edu.lms.course.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import vn.edu.lms.course.domain.entity.OutboxEvent;
import vn.edu.lms.course.domain.enums.OutboxStatus;
import vn.edu.lms.course.repository.OutboxEventRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectProvider<RabbitTemplate> rabbitTemplateProvider;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private OutboxPublisherService publisherService;

    @BeforeEach
    void setUp() {
        publisherService = new OutboxPublisherService(outboxEventRepository, rabbitTemplateProvider);
        publisherService.setExchangeName("course.events.exchange");
    }

    @Test
    @DisplayName("OutboxPublisher: Quét sự kiện PENDING và gửi lên RabbitMQ thành công, chuyển status SENT")
    void publishPendingEvents_Success() {
        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType("COURSE")
                .aggregateId(UUID.randomUUID())
                .eventType("COURSE_APPROVED")
                .payload("{\"courseId\":\"123\"}")
                .status(OutboxStatus.PENDING)
                .createdAt(OffsetDateTime.now())
                .build();

        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        when(rabbitTemplateProvider.getIfAvailable()).thenReturn(rabbitTemplate);

        int count = publisherService.publishPendingEvents();

        assertThat(count).isEqualTo(1);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getProcessedAt()).isNotNull();

        verify(rabbitTemplate).convertAndSend(eq("course.events.exchange"), eq("course.events.approved"), eq("{\"courseId\":\"123\"}"));
        verify(outboxEventRepository).save(event);
    }

    @Test
    @DisplayName("OutboxPublisher: Lỗi khi gửi RabbitMQ thì chuyển status sang FAILED")
    void publishPendingEvents_Failure_SetsStatusFailed() {
        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType("COURSE")
                .aggregateId(UUID.randomUUID())
                .eventType("COURSE_UPDATED")
                .payload("{\"courseId\":\"456\"}")
                .status(OutboxStatus.PENDING)
                .createdAt(OffsetDateTime.now())
                .build();

        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        when(rabbitTemplateProvider.getIfAvailable()).thenReturn(rabbitTemplate);
        doThrow(new AmqpException("Broker connection timeout"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        int count = publisherService.publishPendingEvents();

        assertThat(count).isEqualTo(0);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        verify(outboxEventRepository).save(event);
    }

    @Test
    @DisplayName("OutboxPublisher: Khi không có sự kiện PENDING thì trả về 0")
    void publishPendingEvents_EmptyQueue_ReturnsZero() {
        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of());

        int count = publisherService.publishPendingEvents();

        assertThat(count).isEqualTo(0);
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    @DisplayName("OutboxPublisher: Ánh xạ chuẩn xác Routing Key từ EventType")
    void resolveRoutingKey_StandardMapping() {
        assertThat(publisherService.resolveRoutingKey("COURSE_SUBMITTED")).isEqualTo("course.events.submitted");
        assertThat(publisherService.resolveRoutingKey("COURSE_APPROVED")).isEqualTo("course.events.approved");
        assertThat(publisherService.resolveRoutingKey("COURSE_UPDATED")).isEqualTo("course.events.updated");
        assertThat(publisherService.resolveRoutingKey("COURSE_REJECTED")).isEqualTo("course.events.rejected");
        assertThat(publisherService.resolveRoutingKey("COURSE_SUSPENDED")).isEqualTo("course.events.suspended");
        assertThat(publisherService.resolveRoutingKey("CUSTOM_EVENT")).isEqualTo("course.events.custom.event");
        assertThat(publisherService.resolveRoutingKey(null)).isEqualTo("course.events.unknown");
    }
}
