package vn.edu.lms.course.exception;

import lombok.Getter;

/**
 * Ngoại lệ khi người dùng không đủ quyền thực hiện hành động (HTTP 403 Forbidden).
 */
@Getter
public class AccessDeniedException extends RuntimeException {

    private final String errorCode;

    public AccessDeniedException(String message) {
        super(message);
        this.errorCode = CourseErrorCode.ACCESS_DENIED;
    }

    public AccessDeniedException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
