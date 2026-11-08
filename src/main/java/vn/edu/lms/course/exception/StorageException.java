package vn.edu.lms.course.exception;

import lombok.Getter;

/**
 * Ngoại lệ xảy ra khi tương tác với hệ thống lưu trữ đối tượng MinIO S3 thất bại.
 */
@Getter
public class StorageException extends RuntimeException {

    private final String errorCode;

    public StorageException(String message) {
        super(message);
        this.errorCode = "STORAGE_ERROR";
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "STORAGE_ERROR";
    }
}
