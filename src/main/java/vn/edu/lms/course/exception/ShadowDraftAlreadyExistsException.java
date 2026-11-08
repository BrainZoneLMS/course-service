package vn.edu.lms.course.exception;

import lombok.Getter;

import java.util.UUID;

/**
 * Ngoại lệ khi khóa học đã có một bản nháp hoạt động (Active Shadow Draft) đang tồn tại (HTTP 409).
 * Tôn trọng ràng buộc Unique Index uq_course_active_draft (BR-COURSE-04).
 */
@Getter
public class ShadowDraftAlreadyExistsException extends RuntimeException {

    private final String errorCode;

    public ShadowDraftAlreadyExistsException(String message) {
        super(message);
        this.errorCode = CourseErrorCode.SHADOW_DRAFT_ALREADY_EXISTS;
    }

    public ShadowDraftAlreadyExistsException(UUID courseId) {
        super(String.format("Khóa học %s đã có một bản nháp sửa đổi đang hoạt động hoặc chờ duyệt", courseId));
        this.errorCode = CourseErrorCode.SHADOW_DRAFT_ALREADY_EXISTS;
    }
}
