package vn.edu.lms.course.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình topology RabbitMQ cho Course Service để tiêu thụ sự kiện đánh giá từ Community Service.
 */
@Configuration
@ConditionalOnProperty(name = "app.rabbitmq.consumer.enabled", havingValue = "true", matchIfMissing = true)
public class CourseRabbitMqConfig {

    public static final String LMS_EVENTS_EXCHANGE = "lms.events";
    public static final String COURSE_REVIEW_EVENTS_QUEUE = "course.review.events.queue";
    public static final String RK_REVIEW_POSTED = "community.review.posted";

    @Bean
    public TopicExchange lmsEventsExchange() {
        return new TopicExchange(LMS_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue courseReviewEventsQueue() {
        return QueueBuilder.durable(COURSE_REVIEW_EVENTS_QUEUE).build();
    }

    @Bean
    public Binding reviewPostedBinding(Queue courseReviewEventsQueue, TopicExchange lmsEventsExchange) {
        return BindingBuilder.bind(courseReviewEventsQueue)
                .to(lmsEventsExchange)
                .with(RK_REVIEW_POSTED);
    }
}
