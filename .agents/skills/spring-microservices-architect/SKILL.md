---
name: spring-microservices-architect
description: Specialized in designing and coding Java 21 LTS and Spring Boot microservices for Course Service utilizing Virtual Threads (Loom), MinIO S3 SDK, HikariCP tuning, OpenFeign internal endpoints, and RFC 7807 problem details.
license: MIT
---

# Spring Microservices Architect — Kỹ Năng Thiết Kế & Lập Trình Course Service (Spring Boot / Java 21)

> Chuyên gia kiến trúc và lập trình backend cho `course-service` (Port 8082), bám sát các quyết định kiến trúc phân tán, tích hợp MinIO Object Storage, và chuẩn hóa API doanh nghiệp.

---

## 1. Ngăn Xếp Công Nghệ Chuẩn (Technology Baseline)

- **Ngôn ngữ & Runtime:** Java 21 LTS (sẵn sàng tương thích Java 25 LTS).
- **Framework:** Spring Boot 3.3.4+ (sẵn sàng lộ trình Spring Boot 4.x).
- **Concurrency Model:** Virtual Threads (Project Loom) kích hoạt toàn diện:
  ```yaml
  spring:
    threads:
      virtual:
        enabled: true
  ```
- **Object Storage:** MinIO S3 Java SDK (`io.minio:minio:8.5.12`) để upload video học liệu và sinh Pre-signed URL.
- **Exception Format:** Chuẩn hóa RFC 7807 (`application/problem+json`) thông qua `GlobalExceptionHandler`.
- **Inter-service Feign API:** Cung cấp `/internal/courses/{id}` và `/internal/lessons/{id}` cho các service khác gọi sang.

---

## 2. Quy Tắc Kỹ Thuật Bắt Buộc Trong Course Service

### 2.1. Cấu Hình & Tối Ưu Virtual Threads (Project Loom)
1. **Tránh Thread Pinning:**
   - Tuyệt đối không dùng `synchronized` bao quanh blocking I/O (truy vấn DB `course_db`, gọi MinIO SDK upload/download file).
   - Dùng `java.util.concurrent.locks.ReentrantLock` nếu cần đồng bộ hóa tài nguyên in-memory.
2. **Cấu hình HikariCP Pool Size:**
   - Khống chế connection pool: `maximum-pool-size: 20` đến `30` để tránh cạn kiệt tài nguyên PostgreSQL khi có hàng ngàn Virtual Threads đồng thời.

### 2.2. Tích Hợp MinIO S3 Object Storage An Toàn
1. **Cấu hình MinioClient Bean:**
   ```java
   @Bean
   public MinioClient minioClient() {
       return MinioClient.builder()
           .endpoint(minioUrl)
           .credentials(accessKey, secretKey)
           .build();
   }
   ```
2. **Sinh Pre-signed URL với TTL ngắn:**
   - Tuyệt đối không public trực tiếp đường link MinIO.
   - Luôn sinh link tạm thời qua `GetPresignedObjectUrlArgs` với thời hạn từ 15 đến 30 phút.

### 2.3. Chuẩn Hóa Lỗi Theo RFC 7807 (`GlobalExceptionHandler`)
Mọi ngoại lệ nghiệp vụ (`ResourceNotFoundException`, `BusinessRuleViolationException`) phải trả về `ProblemDetail`:

```java
@ExceptionHandler(BusinessRuleViolationException.class)
public ProblemDetail handleBusinessViolation(BusinessRuleViolationException ex, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
    problem.setType(URI.create("https://lms.edu.vn/errors/business-rule-violation"));
    problem.setTitle("Business Rule Violation");
    problem.setProperty("ruleCode", ex.getRuleCode()); // ví dụ: BR-COURSE-01
    problem.setProperty("timestamp", Instant.now());
    problem.setProperty("path", request.getRequestURI());
    return problem;
}
```

### 2.4. Thiết Kế Endpoints Cung Cấp Cho Service Khác (/internal/...)
- Các endpoint trong `CourseInternalController` (`/internal/courses/{id}`, `/internal/lessons/{id}`) phục vụ OpenFeign call từ `community-service` và `enrollment-service`.
- Cần tối ưu response gọn nhẹ (`CourseInternalResponse`, `LessonInternalResponse`), không trả về các quan hệ lồng nhau quá sâu để giảm payload size.
