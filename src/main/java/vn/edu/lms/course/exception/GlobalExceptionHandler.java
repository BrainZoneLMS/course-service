package vn.edu.lms.course.exception;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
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
     * Xử lý lỗi không đủ quyền hạn truy cập (HTTP 403 Forbidden).
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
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
     * Xử lý lỗi xung đột dữ liệu tài nguyên (HTTP 409 Conflict - ví dụ: CATEGORY_IN_USE).
     */
    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflictException(ConflictException ex, HttpServletRequest request) {
        log.warn("Resource conflict: {} | Path: {}", ex.getMessage(), request.getRequestURI());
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
        problem.setProperty("errorCode", ex.getErrorCode() != null ? ex.getErrorCode() : CourseErrorCode.BUSINESS_RULE_VIOLATION);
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
     * Xử lý lỗi không tìm thấy endpoint hoặc tài nguyên tĩnh (HTTP 404 Not Found).
     */
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ProblemDetail handleNoResourceFound(org.springframework.web.servlet.resource.NoResourceFoundException ex, HttpServletRequest request) {
        log.warn("No route or static resource found: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Không tìm thấy endpoint hoặc tài nguyên: " + request.getRequestURI());
        problem.setType(URI.create(BASE_ERROR_URI + "not-found"));
        problem.setTitle("Endpoint Not Found");
        problem.setProperty("errorCode", CourseErrorCode.RESOURCE_NOT_FOUND);
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi không hỗ trợ phương thức HTTP (HTTP 405 Method Not Allowed).
     */
    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public ProblemDetail handleMethodNotAllowed(org.springframework.web.HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        log.warn("Method not supported: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.METHOD_NOT_ALLOWED, ex.getMessage());
        problem.setType(URI.create(BASE_ERROR_URI + "method-not-allowed"));
        problem.setTitle("Method Not Allowed");
        problem.setProperty("errorCode", "METHOD_NOT_ALLOWED");
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi không hỗ trợ định dạng truyền thông (HTTP 406 Not Acceptable).
     */
    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotAcceptableException.class)
    public ProblemDetail handleMediaTypeNotAcceptable(org.springframework.web.HttpMediaTypeNotAcceptableException ex, HttpServletRequest request) {
        log.warn("Media type not acceptable: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_ACCEPTABLE, "Định dạng Accept không được hỗ trợ. Chỉ hỗ trợ application/json.");
        problem.setType(URI.create(BASE_ERROR_URI + "not-acceptable"));
        problem.setTitle("Not Acceptable");
        problem.setProperty("errorCode", "NOT_ACCEPTABLE");
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi định dạng JSON hoặc dữ liệu payload không thể đọc (HTTP 400 Bad Request).
     */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ProblemDetail handleHttpMessageNotReadable(org.springframework.http.converter.HttpMessageNotReadableException ex, HttpServletRequest request) {
        log.warn("Malformed JSON payload on path {}: {}", request.getRequestURI(), ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Định dạng payload JSON không hợp lệ hoặc sai kiểu dữ liệu."
        );
        problem.setType(URI.create(BASE_ERROR_URI + "bad-request"));
        problem.setTitle("Malformed JSON Request");
        problem.setProperty("errorCode", CourseErrorCode.VALIDATION_FAILED);
        problem.setProperty("errorDetail", ex.getMessage());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi sai định dạng tham số đường dẫn hoặc query param (HTTP 400 Bad Request).
     */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleMethodArgumentTypeMismatch(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException ex,
            HttpServletRequest request
    ) {
        log.warn("Parameter type mismatch on path {}: parameter '{}' with value '{}'",
                request.getRequestURI(), ex.getName(), ex.getValue());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                String.format("Tham số '%s' có giá trị không hợp lệ: '%s'", ex.getName(), ex.getValue())
        );
        problem.setType(URI.create(BASE_ERROR_URI + "bad-request"));
        problem.setTitle("Validation Failed");
        problem.setProperty("errorCode", CourseErrorCode.VALIDATION_FAILED);
        problem.setProperty("errorDetail", ex.getMessage());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi đối số không hợp lệ hoặc vi phạm ràng buộc validation (HTTP 400 Bad Request).
     */
    @ExceptionHandler({
            IllegalArgumentException.class,
            jakarta.validation.ConstraintViolationException.class,
            org.springframework.web.method.annotation.HandlerMethodValidationException.class
    })
    public ProblemDetail handleIllegalArgumentAndValidation(Exception ex, HttpServletRequest request) {
        log.warn("Validation or bad argument on path {}: {}", request.getRequestURI(), ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                ex.getMessage() != null ? ex.getMessage() : "Dữ liệu yêu cầu không hợp lệ"
        );
        problem.setType(URI.create(BASE_ERROR_URI + "bad-request"));
        problem.setTitle("Validation Failed");
        problem.setProperty("errorCode", CourseErrorCode.VALIDATION_FAILED);
        problem.setProperty("errorDetail", ex.getMessage());
        attachCommonProperties(problem, request);
        return problem;
    }

    /**
     * Xử lý lỗi thuộc tính sắp xếp hoặc truy vấn không tồn tại trong thực thể dữ liệu (HTTP 400 Bad Request).
     * Ngăn chặn ngoại lệ PropertyReferenceException của Spring Data JPA làm rò rỉ mã lỗi HTTP 500 ra phía client.
     */
    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail handlePropertyReferenceException(
            PropertyReferenceException ex,
            HttpServletRequest request
    ) {
        log.warn("Invalid sort property '{}' on path {}: {}",
                ex.getPropertyName(), request.getRequestURI(), ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                String.format("Thuộc tính sắp xếp '%s' không hợp lệ hoặc không tồn tại.", ex.getPropertyName())
        );
        problem.setType(URI.create(BASE_ERROR_URI + "bad-request"));
        problem.setTitle("Validation Failed");
        problem.setProperty("errorCode", CourseErrorCode.VALIDATION_FAILED);
        problem.setProperty("invalidProperty", ex.getPropertyName());
        problem.setProperty("errorDetail", ex.getMessage());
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
