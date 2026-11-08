package vn.edu.lms.course.exception;

import lombok.Getter;

/**
 * Ngoại lệ xảy ra khi định dạng tệp tin hoặc MIME type không hợp lệ.
 */
@Getter
public class InvalidFileException extends RuntimeException {

    private final String errorCode;

    public InvalidFileException(String message) {
        super(message);
        this.errorCode = "INVALID_FILE_TYPE";
    }
}
