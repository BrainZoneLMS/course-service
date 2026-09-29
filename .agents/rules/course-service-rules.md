---
trigger: always_on
---

# Quy Tắc Cục Bộ & Ngữ Cảnh Dịch Vụ Course Service (Course Service Rules)

## 1. Thông Tin Dịch Vụ & Trách Nhiệm Cốt Lõi
- **Dịch vụ:** `course-service` (LMS Course & Content Service)
- **Cổng dịch vụ (Port):** `8082`
- **Mục tiêu:** Quản trị toàn bộ danh mục khóa học (Categories), cấu trúc phân cấp (Course -> Chapter -> Lesson), tài liệu đính kèm (Attachments), cỗ máy trạng thái kiểm duyệt (Shadow Draft), và phân phối học liệu video VOD an toàn qua MinIO S3 Object Storage.
- **Loại hình dịch vụ:** Headless RESTful Backend Microservice (Java 21 LTS, Spring Boot 3.3.4+).

---

## 2. Ngăn Xếp Kỹ Thuật (Technology Baseline)
- **Ngôn ngữ & Runtime:** Java 21 LTS, tương thích Java 25 LTS.
- **Framework:** Spring Boot 3.3.4+ (chuẩn bị lộ trình Spring Boot 4.x).
- **Concurrency:** Project Loom Virtual Threads kích hoạt (`spring.threads.virtual.enabled=true`). Tuyệt đối không dùng `synchronized` bao quanh blocking I/O (dùng `ReentrantLock` nếu cần).
- **Cơ sở dữ liệu:** PostgreSQL 16 độc lập (`course_db`).
- **Connection Pool:** HikariCP `maximum-pool-size: 20-30`.
- **Database Migration:** Flyway (`src/main/resources/db/migration/V{n}__...sql`).
- **Object Storage:** MinIO S3 SDK (`lms-course-media` bucket) sinh Pre-signed URL với TTL 15-30 phút.
- **Exception Standard:** Chuẩn hóa RFC 7807 (`application/problem+json`) thông qua `GlobalExceptionHandler` kế thừa `ProblemDetail`.
- **Event-Driven Messaging:** RabbitMQ 3.12+ với Transactional Outbox Pattern (`outbox_events`).

---

## 3. Bất Biến Nghiệp Vụ Quan Trọng Cần Ghi Nhớ
1. **Course State Machine:** `DRAFT` -> `PENDING_REVIEW` -> `PUBLISHED` -> `SUSPENDED`.
2. **Shadow Draft (`BR-COURSE-04`):** Khi khóa học đã `PUBLISHED`, mọi chỉnh sửa của giảng viên phải được lưu vào bản nháp song song (`CourseDraft` với trạng thái `PENDING_UPDATE_REVIEW`), không làm gián đoạn học viên đang học bản live. Admin duyệt -> Atomic Swap sang bản live và xuất bản event `lms.course.course.updated`. Admin từ chối -> Bản nháp chuyển sang `REJECTED`, lưu tối đa 30 ngày.
3. **Điều kiện nộp duyệt (`BR-COURSE-01`):** Khóa học phải có tối thiểu 1 Chapter và 1 Lesson hợp lệ.
4. **Bảo mật Video (`BR-STREAM-01`):** Không bao giờ lộ direct link MinIO; chỉ cấp Pre-signed URL có thời hạn cho học viên hợp lệ.
5. **Ranh giới dữ liệu:** Tuyệt đối không query cross-database. Tham chiếu sang `instructor_id`, `student_id` thuần túy dưới dạng `UUID`.

---

## 4. Danh Mục Kỹ Năng Cục Bộ Sẵn Dùng (.agents/skills)
Khi thực hiện các tác vụ phát triển trong repo này, AI luôn áp dụng các kỹ năng:
- **Tầng 1 (Kỷ luật Karpathy):** `karpathy-guidelines`, `think-before-coding`, `simplicity-first`, `surgical-changes`, `goal-driven-execution`.
- **Tầng 2 (Kỹ thuật & CSDL):** `spring-microservices-architect`, `flyway-database-engineer`, `rabbitmq-event-driven`.
- **Tầng 3 (Nghiệp vụ & Kiểm thử):** `course-domain-invariants`, `spring-boot-testing`.
