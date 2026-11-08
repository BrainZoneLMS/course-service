package vn.edu.lms.course.exception;

import lombok.Getter;

/**
 * Ngoại lệ xung đột dữ liệu hoặc trạng thái tài nguyên (HTTP 409 Conflict).
 */
@Getter
public class ConflictException extends RuntimeException {

    private final String errorCode;

    public ConflictException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public static ConflictException categoryInUse(String detail) {
        return new ConflictException(CourseErrorCode.CATEGORY_IN_USE, detail);
    }
}
