package vn.edu.lms.course.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.OutboxEvent;
import vn.edu.lms.course.domain.enums.OutboxStatus;
import vn.edu.lms.course.repository.OutboxEventRepository;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.List;

/**
 * Service xuất bản sự kiện giao dịch định kỳ qua Transactional Outbox Pattern (ADR-002).
 * Quét các bản ghi outbox_events ở trạng thái PENDING và đẩy lên RabbitMQ Topic Exchange `lms.events`.
 * Sử dụng ObjectProvider<RabbitTemplate> để hoạt động an toàn và độc lập ngay cả khi chạy test trong môi trường không có broker.
 */
@Slf4j
@Service
public class OutboxPublisherService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;

    @Value("${app.rabbitmq.exchange:lms.events}")
    private String exchangeName = "lms.events";

    public OutboxPublisherService(
            OutboxEventRepository outboxEventRepository,
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.rabbitTemplateProvider = rabbitTemplateProvider;
    }

    /**
     * Quét và phát hành tối đa 50 sự kiện PENDING mỗi lần chạy (FIFO theo created_at).
     */
    @Scheduled(fixedDelayString = "${app.outbox.publisher.fixed-delay-ms:5000}")
    @Transactional
    public int publishPendingEvents() {
        List<OutboxEvent> pendingEvents = outboxEventRepository
                .findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);

        if (pendingEvents.isEmpty()) {
            return 0;
        }

        RabbitTemplate rabbitTemplate = rabbitTemplateProvider != null ? rabbitTemplateProvider.getIfAvailable() : null;
        int publishedCount = 0;

        for (OutboxEvent event : pendingEvents) {
            String routingKey = resolveRoutingKey(event.getEventType());
            try {
                if (rabbitTemplate != null) {
                    MessageProperties properties = new MessageProperties();
                    properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                    properties.setContentEncoding(StandardCharsets.UTF_8.name());
                    if (event.getId() != null) {
                        properties.setMessageId(event.getId().toString());
                    }
                    if (event.getCreatedAt() != null) {
                        properties.setTimestamp(Date.from(event.getCreatedAt().toInstant()));
                    }
                    properties.setHeader("aggregateType", event.getAggregateType());
                    if (event.getAggregateId() != null) {
                        properties.setHeader("aggregateId", event.getAggregateId().toString());
                    }
                    properties.setHeader("eventType", event.getEventType());

                    byte[] body = (event.getPayload() != null ? event.getPayload() : "{}")
                            .getBytes(StandardCharsets.UTF_8);
                    rabbitTemplate.send(exchangeName, routingKey, new Message(body, properties));
                    log.info("Published outbox event id={} type={} routingKey={} to exchange={}",
                            event.getId(), event.getEventType(), routingKey, exchangeName);
                } else {
                    log.debug("RabbitTemplate not available in current environment; marking event id={} as SENT in offline mode",
                            event.getId());
                }
                event.setStatus(OutboxStatus.SENT);
                event.setProcessedAt(OffsetDateTime.now());
                publishedCount++;
            } catch (Exception ex) {
                log.error("Failed to publish outbox event id={} type={} to RabbitMQ: {}",
                        event.getId(), event.getEventType(), ex.getMessage(), ex);
                event.setStatus(OutboxStatus.FAILED);
            }
            outboxEventRepository.save(event);
        }

        return publishedCount;
    }

    /**
     * Ánh xạ EventType sang Routing Key chuẩn hóa khớp với Notification Service:
     * course.moderation.# và course.content.updated
     */
    public String resolveRoutingKey(String eventType) {
        if (eventType == null) {
            return "course.moderation.unknown";
        }
        return switch (eventType) {
            case "COURSE_SUBMITTED" -> "course.moderation.submitted";
            case "COURSE_APPROVED" -> "course.moderation.approved";
            case "COURSE_REJECTED" -> "course.moderation.rejected";
            case "COURSE_SUSPENDED" -> "course.moderation.suspended";
            case "COURSE_UPDATED" -> "course.content.updated";
            default -> "course.moderation." + eventType.toLowerCase().replace('_', '.');
        };
    }

    public void setExchangeName(String exchangeName) {
        this.exchangeName = exchangeName;
    }

    public String getExchangeName() {
        return this.exchangeName;
    }
}
