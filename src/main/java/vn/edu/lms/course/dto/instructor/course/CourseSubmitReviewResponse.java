package vn.edu.lms.course.dto.instructor.course;

import vn.edu.lms.course.domain.enums.CourseStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CourseSubmitReviewResponse(
        UUID courseId,
        String title,
        CourseStatus status,
        OffsetDateTime submittedAt,
        String message
) {}
