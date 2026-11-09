package vn.edu.lms.course.dto.internal;

import lombok.Builder;
import vn.edu.lms.course.domain.enums.CourseStatus;

import java.util.UUID;

/**
 * DTO phản hồi trạng thái xuất bản và ghi danh của khóa học cho community-service (API-43).
 */
@Builder
public record CourseStatusResponse(
        UUID courseId,
        String title,
        CourseStatus status,
        UUID instructorId,
        Boolean isEnrollable,
        Boolean isPublished
) {}
