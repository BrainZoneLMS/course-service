package vn.edu.lms.course.config;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.api.OpenApiResourceNotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import vn.edu.lms.course.exception.CourseErrorCode;

import java.net.URI;
import java.time.Instant;

/**
 * Bộ xử lý ngoại lệ dành riêng cho hệ sinh thái SpringDoc OpenAPI.
 * Đảm bảo ngoại lệ OpenApiResourceNotFoundException (khi client gọi grouped docs không tồn tại)
 * trả về mã phản hồi HTTP 404 Not Found theo chuẩn RFC 7807 thay vì lỗi hệ thống HTTP 500.
 *
 * Tính chất không xâm lấn (Non-invasive Architecture):
 * 1. basePackages = "org.springdoc": Chỉ tác động lên các Controller thuộc org.springdoc,
 *    tuyệt đối không can thiệp hay ảnh hưởng đến các Controller nghiệp vụ Course Service.
 * 2. @Order(Ordered.HIGHEST_PRECEDENCE): Được Spring MVC ưu tiên thẩm định trước
 *    GlobalExceptionHandler (@Order mặc định LOWEST_PRECEDENCE), ngăn chặn rò rỉ vào catch-all Exception.class.
 * 3. 0 diffs trên GlobalExceptionHandler.java và các tầng nghiệp vụ service/domain/repository.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "org.springdoc")
public class OpenApiExceptionHandler {

    private static final String BASE_ERROR_URI = "https://lms.edu.vn/errors/";

    /**
     * Xử lý ngoại lệ nhóm tài liệu OpenAPI không tồn tại (HTTP 404 Not Found).
     *
     * @param ex Ngoại lệ OpenApiResourceNotFoundException được ném bởi SpringDoc
     * @param request Yêu cầu HTTP hiện tại
     * @return RFC 7807 ProblemDetail với HTTP Status 404 và mã lỗi RESOURCE_NOT_FOUND
     */
    @ExceptionHandler(OpenApiResourceNotFoundException.class)
    public ProblemDetail handleOpenApiResourceNotFound(
            OpenApiResourceNotFoundException ex,
            HttpServletRequest request
    ) {
        log.warn("OpenAPI resource not found: {} | Path: {}", ex.getMessage(), request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                ex.getMessage()
        );
        problem.setType(URI.create(BASE_ERROR_URI + "not-found"));
        problem.setTitle("OpenAPI Resource Not Found");
        problem.setProperty("errorCode", CourseErrorCode.RESOURCE_NOT_FOUND);
        problem.setProperty("timestamp", Instant.now());
        problem.setProperty("path", request.getRequestURI());
        return problem;
    }
}
