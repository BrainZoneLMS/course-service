package vn.edu.lms.course.exception;

import lombok.Getter;

import java.util.UUID;

/**
 * Ngoại lệ khi người dùng cố gắng thao tác trên khóa học không thuộc quyền sở hữu của mình (HTTP 403).
 */
@Getter
public class NotCourseOwnerException extends RuntimeException {

    private final String errorCode;

    public NotCourseOwnerException(String message) {
        super(message);
        this.errorCode = CourseErrorCode.NOT_COURSE_OWNER;
    }

    public NotCourseOwnerException(UUID instructorId, UUID courseId) {
        super(String.format("Giảng viên %s không có quyền sở hữu hoặc chỉnh sửa khóa học %s", instructorId, courseId));
        this.errorCode = CourseErrorCode.NOT_COURSE_OWNER;
    }
}
