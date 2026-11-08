package vn.edu.lms.course.exception;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Trình xử lý ngoại lệ toàn cục chuẩn hóa theo RFC 7807 (Problem Details for HTTP APIs).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String BASE_ERROR_URI = "https://lms.edu.vn/errors/";

    /**
     * Xử lý lỗi không tìm thấy tài nguyên (HTTP 404 Not Found).
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        log.warn("Resource not found: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "not-found"));
        problem.setTitle("Resource Not Found");
        problem.setProperty("errorCode", ex.getErrorCode());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi từ chối quyền truy cập hoặc không phải chủ sở hữu khóa học (HTTP 403 Forbidden).
     */
    @ExceptionHandler(NotCourseOwnerException.class)
    public ProblemDetail handleNotCourseOwner(NotCourseOwnerException ex, HttpServletRequest request) {
        log.warn("Access denied: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "forbidden"));
        problem.setTitle("Forbidden");
        problem.setProperty("errorCode", ex.getErrorCode());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi trùng lặp bản nháp song song (HTTP 409 Conflict - BR-COURSE-04).
     */
    @ExceptionHandler(ShadowDraftAlreadyExistsException.class)
    public ProblemDetail handleShadowDraftAlreadyExists(ShadowDraftAlreadyExistsException ex, HttpServletRequest request) {
        log.warn("Shadow draft conflict: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "conflict"));
        problem.setTitle("Conflict");
        problem.setProperty("errorCode", ex.getErrorCode());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý xung đột khóa lạc quan Optimistic Locking (HTTP 409 Conflict - ADR-006).
     */
    @ExceptionHandler({OptimisticLockingFailureException.class, ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    public ProblemDetail handleOptimisticLockConflict(Exception ex, HttpServletRequest request) {
        log.warn("Optimistic lock conflict detected on path: {}", request.getRequestURI(), ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Dữ liệu đã bị thay đổi bởi phiên làm việc khác trong lúc bạn thao tác. Vui lòng tải lại và thử lại."
        );
        problem.setType(URI.create(BASE_ERROR_URI + "optimistic-lock-conflict"));
        problem.setTitle("Optimistic Lock Conflict");
        problem.setProperty("errorCode", CourseErrorCode.OPTIMISTIC_LOCK_CONFLICT);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý vi phạm quy tắc nghiệp vụ bất biến (HTTP 422 Unprocessable Entity - BR-COURSE-01 -> BR-COURSE-04).
     */
    @ExceptionHandler(BusinessRuleViolationException.class)
    public ProblemDetail handleBusinessRuleViolation(BusinessRuleViolationException ex, HttpServletRequest request) {
        log.warn("Business rule violation [{}] : {} | Path: {}", ex.getRuleCode(), ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "business-rule-violation"));
        problem.setTitle("Business Rule Violation");
        problem.setProperty("errorCode", CourseErrorCode.BUSINESS_RULE_VIOLATION);
        problem.setProperty("ruleCode", ex.getRuleCode());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi tệp tin tải lên không đúng MIME type (HTTP 400 Bad Request).
     */
    @ExceptionHandler(InvalidFileException.class)
    public ProblemDetail handleInvalidFile(InvalidFileException ex, HttpServletRequest request) {
        log.warn("Invalid file format: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "invalid-file-type"));
        problem.setTitle("Invalid File Type");
        problem.setProperty("errorCode", ex.getErrorCode());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi khi thao tác với MinIO Object Storage (HTTP 500 Internal Server Error).
     */
    @ExceptionHandler(StorageException.class)
    public ProblemDetail handleStorageException(StorageException ex, HttpServletRequest request) {
        log.error("MinIO storage exception on path {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "storage-error"));
        problem.setTitle("Storage Error");
        problem.setProperty("errorCode", ex.getErrorCode());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi kiểm tra hợp lệ dữ liệu đầu vào (HTTP 400 Bad Request).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        log.warn("Validation failed on path: {}", request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Dữ liệu gửi lên không vượt qua các kiểm tra ràng buộc đầu vào"
        );
        problem.setType(URI.create(BASE_ERROR_URI + "validation-failed"));
        problem.setTitle("Validation Failed");
        problem.setProperty("errorCode", CourseErrorCode.VALIDATION_FAILED);

        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }
        problem.setProperty("errors", fieldErrors);

        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý tất cả các ngoại lệ hệ thống không mong muốn khác (HTTP 500 Internal Server Error).
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneralException(Exception ex, HttpServletRequest request) {
        log.error("Unhandled unexpected exception on path {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Đã có lỗi hệ thống xảy ra. Vui lòng liên hệ quản trị viên."
        );
        problem.setType(URI.create(BASE_ERROR_URI + "internal-server-error"));
        problem.setTitle("Internal Server Error");
        problem.setProperty("errorCode", CourseErrorCode.INTERNAL_SERVER_ERROR);
        problem.setProperty("errorDetail", ex.getMessage());
        attachCommonProperties(problem, request);
        return problem;
    }

    private void attachCommonProperties(ProblemDetail problem, HttpServletRequest request) {
        problem.setProperty("timestamp", Instant.now());
        problem.setProperty("path", request.getRequestURI());
    }
}
