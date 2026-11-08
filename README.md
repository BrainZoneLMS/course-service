# Course & Content Service (LMS Microservices)

Dịch vụ quản trị Cây danh mục phân cấp (Categories), Đề cương khóa học (Chapters & Lessons), Video bài giảng đa nguồn (MinIO S3 & YouTube), Bài học học thử miễn phí (Free Preview), Cơ chế Bản nháp song song (Shadow Draft & Atomic Swap per `BR-COURSE-04`), và Giao tiếp liên dịch vụ qua OpenFeign & RabbitMQ Outbox thuộc kiến trúc Microservices LMS.

## 1. Thông số Kỹ thuật & Công nghệ
- **Cổng dịch vụ (Server Port):** `8082` (Local Dev) / `8085` (Docker Container)
- **Nền tảng:** Java 21 LTS, Spring Boot 3.3.4, Project Loom Virtual Threads (`spring.threads.virtual.enabled=true`)
- **Lưu trữ Đối tượng (Object Storage):** MinIO Java SDK 8.5.12, bucket `lms-courses` (hoặc `lms-course-media`)
- **Cơ sở dữ liệu:** PostgreSQL 16 (`course_db`)
- **Quản lý Migration:** Flyway V1 (`db/migration/V1__init_course_schema.sql`)
- **Bộ nhớ đệm:** Redis 7.x (Cache-Aside cho Danh mục & Chi tiết Khóa học)
- **Truyền thông Bất đồng bộ:** RabbitMQ Topic Exchange `course.events.exchange` (Transactional Outbox Pattern per ADR-002)
- **Giám sát & Độ tin cậy:** Spring Boot Actuator, RFC 7807 Problem Details, Resilience4j Circuit Breaker

## 2. Tài liệu Ngữ cảnh & Đặc tả Kỹ thuật
* **[CONTEXT_SPECIFICATION.md](docs/CONTEXT_SPECIFICATION.md):** Bản đặc tả ngữ cảnh toàn diện trích xuất từ `@brainstorm` (Ranh giới, 12 Use Cases chính, Bất biến nghiệp vụ, ERD CSDL 9 bảng, Hợp đồng API, RabbitMQ Outbox Events, Lưu trữ MinIO S3, Shadow Draft Atomic Swap và Gap Analysis).
* **[API_AND_EVENTS_CHEATSHEET.md](docs/API_AND_EVENTS_CHEATSHEET.md):** Bản tra cứu nhanh toàn bộ 48 endpoints (Public, Instructor Studio, Admin Moderation, Internal OpenFeign), Request/Response Payloads JSON mẫu, 5 sự kiện RabbitMQ Domain Events, và từ điển mã lỗi RFC 7807.

## 3. Cấu trúc Thư mục Dự án
```text
course-service/
├── .github/workflows/ci.yml       # GitHub Actions CI pipeline
├── docs/                          # Hồ sơ ngữ cảnh kỹ thuật độc lập
│   ├── CONTEXT_SPECIFICATION.md   # Đặc tả kiến trúc, nghiệp vụ & Gap Analysis chi tiết
│   └── API_AND_EVENTS_CHEATSHEET.md # Tra cứu nhanh REST APIs, Outbox Events & RFC 7807
├── src/
│   ├── main/
│   │   ├── java/vn/edu/lms/course/
│   │   │   ├── config/            # MinioConfig (MinioClient Bean)
│   │   │   ├── controller/        # PingController, CourseInternalController
│   │   │   ├── domain/            # Entities (Course, Chapter, Lesson, Attachment, ...)
│   │   │   ├── dto/               # Internal Response DTOs
│   │   │   ├── exception/         # RFC 7807 GlobalExceptionHandler
│   │   │   └── repository/        # Spring Data JPA Repositories
│   │   └── resources/
│   │       ├── application.yml    # Cấu hình chính (Port 8082, course_db, MinIO)
│   │       └── db/migration/      # Flyway SQL script V1__init_course_schema.sql
│   └── test/                      # Unit & MockMvc Integration Tests
├── Dockerfile                     # Multi-stage Dockerfile (Temurin 21)
├── pom.xml                        # Maven configuration
└── README.md
```

## 4. Hướng dẫn Khởi chạy Cục bộ (Local Development)

### 4.1. Yêu cầu Tiên quyết
- JDK 21 LTS cài đặt trên máy
- Apache Maven 3.9+
- PostgreSQL 16 đang chạy tại cổng `5432` với database `course_db`
- MinIO đang chạy tại cổng `9000` (Console cổng `9001`) với bucket `lms-courses`

### 4.2. Lệnh Biên dịch & Chạy Test
```bash
# Kiểm tra và chạy toàn bộ unit & integration tests
mvn clean test

# Đóng gói file JAR
mvn package -DskipTests
```

### 4.3. Khởi chạy Ứng dụng
```bash
mvn spring-boot:run
```

Hoặc qua Docker:
```bash
docker build -t lms-course-service:1.0.0 .
docker run -p 8082:8082 lms-course-service:1.0.0
```

## 5. Danh sách Endpoints Chính

| Phương thức | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/actuator/health` | Kiểm tra sức khỏe container (Actuator Health) |
| `GET` | `/api/v1/courses/ping` | Ping kiểm tra kết nối CSDL và MinIO S3 |
| `GET` | `/internal/courses/{id}` | Feign endpoint: Lấy thông tin khóa học (tự động fallback mock nếu chưa có ID) |
| `GET` | `/internal/lessons/{id}` | Feign endpoint: Lấy thông tin bài học (tự động fallback mock nếu chưa có ID) |
| `GET` | `/internal/courses/{id}/structure` | Feign endpoint: Cung cấp đề cương cho `enrollment-service` |
| `GET` | `/internal/courses/{id}/status` | Feign endpoint: Kiểm tra trạng thái PUBLISHED cho `community-service` |
