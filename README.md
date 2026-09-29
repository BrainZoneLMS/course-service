# Course & Content Service (LMS Microservices)

Dịch vụ quản trị Danh mục Khóa học, Đề cương Bài giảng đa nguồn (Video VOD / Reading), Bản nháp song song Shadow Draft & Tích hợp MinIO S3 Object Storage thuộc kiến trúc Microservices LMS.

## 1. Thông số Kỹ thuật & Công nghệ
- **Cổng dịch vụ (Server Port):** `8082`
- **Nền tảng:** Java 21 LTS, Spring Boot 3.3.4, Project Loom Virtual Threads (`spring.threads.virtual.enabled=true`)
- **Cơ sở dữ liệu:** PostgreSQL 16 (`course_db`)
- **Quản lý Migration:** Flyway V1 (`db/migration/V1__init_course_schema.sql`)
- **Lưu trữ đối tượng (Object Storage):** MinIO S3 SDK (`lms-course-media`)
- **Giám sát & Độ tin cậy:** Spring Boot Actuator, RFC 7807 Problem Details

## 2. Cấu trúc Thư mục Dự án
```text
course-service/
├── .github/workflows/ci.yml       # GitHub Actions CI pipeline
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
│   │       └── db/migration/      # Flyway SQL script V1
│   └── test/                      # Unit & MockMvc Integration Tests
├── Dockerfile                     # Multi-stage Dockerfile (Temurin 21)
├── pom.xml                        # Maven configuration
└── README.md
```

## 3. Hướng dẫn Khởi chạy Cục bộ (Local Development)

### 3.1. Yêu cầu Tiên quyết
- JDK 21 LTS cài đặt trên máy
- Apache Maven 3.9+
- PostgreSQL 16 đang chạy tại cổng `5432` với database `course_db`
- MinIO đang chạy tại cổng `9000` (hoặc thông qua mock profile trong test)

### 3.2. Lệnh Biên dịch & Chạy Test
```bash
# Kiểm tra và chạy toàn bộ unit & integration tests
mvn clean test

# Đóng gói file JAR
mvn package -DskipTests
```

### 3.3. Khởi chạy Ứng dụng
```bash
mvn spring-boot:run
```

Hoặc qua Docker:
```bash
docker build -t lms-course-service:1.0.0 .
docker run -p 8082:8082 lms-course-service:1.0.0
```

## 4. Danh sách Endpoints Chính

| Phương thức | Endpoint | Mô tả |
| :--- | :--- | :--- |
| `GET` | `/actuator/health` | Kiểm tra sức khỏe container (Actuator Health) |
| `GET` | `/api/v1/courses/ping` | Ping kiểm tra kết nối CSDL và MinIO S3 |
| `GET` | `/internal/courses/{id}` | Feign endpoint: Lấy thông tin khóa học (tự động fallback mock nếu chưa có ID) |
| `GET` | `/internal/lessons/{id}` | Feign endpoint: Lấy thông tin bài học (tự động fallback mock nếu chưa có ID) |
