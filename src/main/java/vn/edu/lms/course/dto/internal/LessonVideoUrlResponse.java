package vn.edu.lms.course.dto.internal;

import lombok.Builder;
import vn.edu.lms.course.domain.enums.VideoSourceType;

import java.util.UUID;

/**
 * DTO phản hồi đường dẫn phát video bài học VOD cho enrollment-service (API-44 & BR-STREAM-01).
 */
@Builder
public record LessonVideoUrlResponse(
        UUID lessonId,
        String videoUrl,
        VideoSourceType videoSourceType,
        Long expiresInSeconds,
        Integer durationSeconds
) {}
