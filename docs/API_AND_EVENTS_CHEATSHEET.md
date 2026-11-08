# COURSE & CONTENT SERVICE — API & EVENTS CHEATSHEET
## Bản Tra Cứu Nhanh Cho Lập Trình Viên & AI Subagents

> **Base URL:** `/api/v1` (Public qua API Gateway) | `/internal` (Nội bộ giữa các microservices qua `lms-app-net`)  
> **Server Port:** `8085` (Container) / `8082` (Local Dev)  
> **Gateway Headers:** `X-User-Id: <UUID>`, `X-User-Roles: ROLE_STUDENT | ROLE_INSTRUCTOR | ROLE_ADMIN`  
> **RFC 7807 Format:** `application/problem+json`

---

## 1. Danh Mục REST APIs Tra Cứu Nhanh

### 1.1. Phân hệ Danh mục (Categories)
| # | Method | Endpoint URI | Role yêu cầu | Request Body tóm tắt | Mã HTTP |
|---|:---|:---|:---|:---|:---:|
| 1 | `GET` | `/api/v1/categories` | Public | *(None)* | 200 OK |
| 2 | `GET` | `/api/v1/categories/{id}` | Public | *(None)* | 200 OK |
| 3 | `POST` | `/api/v1/admin/categories` | `ROLE_ADMIN` | `name`, `parentId`, `description`, `iconUrl` | 201 Created |
| 4 | `PUT` | `/api/v1/admin/categories/{id}` | `ROLE_ADMIN` | `name`, `parentId`, `description`, `iconUrl`, `isActive` | 200 OK |
| 5 | `DELETE`| `/api/v1/admin/categories/{id}` | `ROLE_ADMIN` | *(None)* (Chặn nếu có khóa học liên kết) | 204 No Content |
| 6 | `PUT` | `/api/v1/admin/categories/reorder` | `ROLE_ADMIN` | `orderedCategoryIds: [UUID]` | 200 OK |

### 1.2. Phân hệ Khám phá & Khóa học Công khai (Public Browse & Preview)
| # | Method | Endpoint URI | Role yêu cầu | Request Body tóm tắt | Mã HTTP |
|---|:---|:---|:---|:---|:---:|
| 7 | `GET` | `/api/v1/courses` | Public | Query: `keyword`, `categoryId`, `level`, `isFree`, `page`, `size` | 200 OK |
| 8 | `GET` | `/api/v1/courses/{id}` | Public | *(None)* (Bao gồm đề cương và Quiz từ Assessment) | 200 OK |
| 9 | `GET` | `/api/v1/courses/{courseId}/preview-lessons/{lessonId}` | Public | *(None)* (Cấp Pre-signed URL nếu `is_free_preview = true`) | 200 OK |

### 1.3. Phân hệ Giảng viên Biên tập (Instructor Studio)
| # | Method | Endpoint URI | Role yêu cầu | Request Body tóm tắt | Mã HTTP |
|---|:---|:---|:---|:---|:---:|
| 10| `POST` | `/api/v1/instructor/courses` | `ROLE_INSTRUCTOR` | `title`, `categoryId`, `level`, `description`, `shortDescription` | 201 Created |
| 11| `GET` | `/api/v1/instructor/courses` | `ROLE_INSTRUCTOR` | Query: `status`, `page`, `size` | 200 OK |
| 12| `GET` | `/api/v1/instructor/courses/{id}` | `ROLE_INSTRUCTOR` | *(None)* (Yêu cầu xác thực chủ sở hữu) | 200 OK |
| 13| `PUT` | `/api/v1/instructor/courses/{id}` | `ROLE_INSTRUCTOR` | `title`, `categoryId`, `price`, `description`, JSONB details | 200 OK |
| 14| `POST` | `/api/v1/instructor/courses/{id}/chapters` | `ROLE_INSTRUCTOR` | `title`, `description`, `sortOrder` | 201 Created |
| 15| `PUT` | `/api/v1/instructor/chapters/{id}` | `ROLE_INSTRUCTOR` | `title`, `description` | 200 OK |
| 16| `DELETE`| `/api/v1/instructor/chapters/{id}` | `ROLE_INSTRUCTOR` | Query: `confirmCascade=true` | 204 No Content |
| 17| `PUT` | `/api/v1/instructor/courses/{id}/chapters/reorder` | `ROLE_INSTRUCTOR` | `orderedChapterIds: [UUID]` | 200 OK |
| 18| `POST` | `/api/v1/instructor/chapters/{id}/lessons` | `ROLE_INSTRUCTOR` | `title`, `lessonType`, `isFreePreview`, `sortOrder` | 201 Created |
| 19| `PUT` | `/api/v1/instructor/lessons/{id}` | `ROLE_INSTRUCTOR` | `title`, `isFreePreview`, `readingContent` | 200 OK |
| 20| `DELETE`| `/api/v1/instructor/lessons/{id}` | `ROLE_INSTRUCTOR` | *(None)* | 204 No Content |
| 21| `POST` | `/api/v1/instructor/lessons/{id}/video/upload-url` | `ROLE_INSTRUCTOR` | `fileName`, `fileSizeBytes` | 200 OK |
| 22| `POST` | `/api/v1/instructor/lessons/{id}/video/confirm` | `ROLE_INSTRUCTOR` | `storageKey`, `durationSeconds` | 200 OK |
| 23| `PUT` | `/api/v1/instructor/lessons/{id}/video/youtube` | `ROLE_INSTRUCTOR` | `youtubeUrl`, `durationSeconds` | 200 OK |
| 24| `POST` | `/api/v1/instructor/lessons/{id}/attachments/upload-url` | `ROLE_INSTRUCTOR` | `fileName`, `fileSizeBytes`, `fileType` | 200 OK |
| 25| `POST` | `/api/v1/instructor/lessons/{id}/attachments` | `ROLE_INSTRUCTOR` | `fileName`, `fileType`, `fileSizeBytes`, `storagePath` | 201 Created |
| 26| `DELETE`| `/api/v1/instructor/attachments/{id}` | `ROLE_INSTRUCTOR` | *(None)* | 204 No Content |
| 27| `POST` | `/api/v1/instructor/courses/{id}/submit-review` | `ROLE_INSTRUCTOR` | *(None)* (Kiểm tra điều kiện `BR-COURSE-01`) | 200 OK |
| 28| `POST` | `/api/v1/instructor/courses/{id}/shadow-draft` | `ROLE_INSTRUCTOR` | *(None)* (Khởi tạo bản nháp song song `BR-COURSE-04`) | 201 Created |
| 29| `GET` | `/api/v1/instructor/courses/{id}/shadow-draft` | `ROLE_INSTRUCTOR` | *(None)* | 200 OK |
| 30| `PUT` | `/api/v1/instructor/courses/{id}/shadow-draft` | `ROLE_INSTRUCTOR` | `contentPayload: JSONB` (Nội dung đề cương mới) | 200 OK |
| 31| `DELETE`| `/api/v1/instructor/courses/{id}/shadow-draft` | `ROLE_INSTRUCTOR` | *(None)* | 204 No Content |
| 32| `POST` | `/api/v1/instructor/courses/{id}/shadow-draft/submit-review` | `ROLE_INSTRUCTOR` | `changeSummary: "..."` | 200 OK |

### 1.4. Phân hệ Quản trị Viên Kiểm duyệt (Admin Moderation)
| # | Method | Endpoint URI | Role yêu cầu | Request Body tóm tắt | Mã HTTP |
|---|:---|:---|:---|:---|:---:|
| 33| `GET` | `/api/v1/admin/courses/pending-review` | `ROLE_ADMIN` | Query: `page`, `size` | 200 OK |
| 34| `POST` | `/api/v1/admin/courses/{id}/approve` | `ROLE_ADMIN` | *(None)* | 200 OK |
| 35| `POST` | `/api/v1/admin/courses/{id}/reject` | `ROLE_ADMIN` | `reason: "..."` (Bắt buộc) | 200 OK |
| 36| `GET` | `/api/v1/admin/courses/pending-updates` | `ROLE_ADMIN` | Query: `page`, `size` | 200 OK |
| 37| `GET` | `/api/v1/admin/courses/{id}/shadow-draft/diff` | `ROLE_ADMIN` | *(None)* (So sánh Live vs Draft) | 200 OK |
| 38| `POST` | `/api/v1/admin/courses/{id}/shadow-draft/approve` | `ROLE_ADMIN` | *(None)* (Thực thi Atomic Swap) | 200 OK |
| 39| `POST` | `/api/v1/admin/courses/{id}/shadow-draft/reject` | `ROLE_ADMIN` | `reason: "..."` (Bắt buộc) | 200 OK |
| 40| `POST` | `/api/v1/admin/courses/{id}/suspend` | `ROLE_ADMIN` | `reason: "..."` (Bắt buộc) | 200 OK |
| 41| `POST` | `/api/v1/admin/courses/{id}/unsuspend` | `ROLE_ADMIN` | *(None)* | 200 OK |

### 1.5. Phân hệ Nội bộ Liên Dịch vụ (Internal OpenFeign)
| # | Method | Endpoint URI | Service gọi | Mục đích Cung cấp Dữ liệu | Mã HTTP |
|---|:---|:---|:---|:---|:---:|
| 42| `GET` | `/internal/courses/{id}/structure` | `enrollment-service` | Lấy đề cương để tạo cây tiến độ khi học viên ghi danh | 200 OK |
| 43| `GET` | `/internal/courses/{id}/status` | `community-service` | Kiểm tra trạng thái PUBLISHED trước khi cho đánh giá | 200 OK |
| 44| `GET` | `/internal/lessons/{id}/video-url` | `enrollment-service` | Sinh Pre-signed URL sau khi chiếm Single Active Stream lock | 200 OK |
| 45| `GET` | `/internal/courses/{id}` | All Services | Siêu dữ liệu cơ bản (title, instructorId, price, status) | 200 OK |
| 46| `GET` | `/internal/lessons/{id}` | All Services | Siêu dữ liệu bài học (title, type, chapterId, duration) | 200 OK |
| 47| `GET` | `/internal/courses/metrics` | `admin-service` / BFF | Tổng hợp số lượng khóa học toàn sàn theo trạng thái | 200 OK |
| 48| `GET` | `/internal/courses/{id}/metrics` | BFF Gateway | Số liệu cơ sở phục vụ Instructor Analytics BFF | 200 OK |

---

## 2. Chi Tiết Payloads Mẫu

### 2.1. Khởi tạo Khóa học Nháp (`POST /api/v1/instructor/courses`)
* **Request:**
  ```json
  {
    "title": "Lập trình Microservices toàn diện với Spring Boot 4 & Java 21",
    "categoryId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "level": "INTERMEDIATE",
    "learningMode": "FREE",
    "shortDescription": "Khóa học thực chiến xây dựng hệ sinh thái 6 microservices chuẩn production.",
    "description": "# Giới thiệu\nKhóa học hướng dẫn từ kiến trúc Clean/Hexagonal đến Docker và RabbitMQ.",
    "price": 499000.00,
    "isFree": false,
    "language": "vi",
    "whatYouWillLearn": [
      "Làm chủ Java 21 Virtual Threads & Spring Boot 3.3",
      "Triển khai Transactional Outbox Pattern với RabbitMQ",
      "Thiết kế CSDL cô lập Database-per-service"
    ],
    "skillsGained": ["Spring Boot", "RabbitMQ", "PostgreSQL", "Docker"],
    "toolsUsed": ["IntelliJ IDEA", "Docker Desktop", "Postman", "MinIO"],
    "prerequisites": ["Nắm chắc Java Core OOP", "Có kiến thức cơ bản về REST API"]
  }
  ```
* **Response (201 Created):**
  ```json
  {
    "success": true,
    "data": {
      "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
      "title": "Lập trình Microservices toàn diện với Spring Boot 4 & Java 21",
      "slug": "lap-trinh-microservices-toan-dien-voi-spring-boot-4-java-21",
      "status": "DRAFT",
      "instructorId": "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
      "createdAt": "2026-10-28T10:00:00Z"
    }
  }
  ```

### 2.2. Xin Pre-signed URL Tải Video MinIO (`POST /api/v1/instructor/lessons/{id}/video/upload-url`)
* **Request:**
  ```json
  {
    "fileName": "ch1_lesson1_intro.mp4",
    "fileSizeBytes": 154200000
  }
  ```
* **Response (200 OK):**
  ```json
  {
    "success": true,
    "data": {
      "presignedUploadUrl": "http://minio:9000/lms-courses/courses/9b1deb4d.../lessons/7e1a2b3c.../video_1729000000.mp4?X-Amz-Algorithm=AWS4-HMAC-SHA256&...",
      "storageKey": "courses/9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d/lessons/7e1a2b3c-4d5e-6f7a-8b9c-0d1e2f3a4b5d/video_1729000000.mp4",
      "expiresInSeconds": 900
    }
  }
  ```

### 2.3. Cung cấp Đề cương cho Enrollment (`GET /internal/courses/{id}/structure`)
* **Response (200 OK):**
  ```json
  {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "title": "Lập trình Microservices toàn diện",
    "learningMode": "FREE",
    "totalChapters": 1,
    "totalLessons": 2,
    "totalDurationSeconds": 1800,
    "chapters": [
      {
        "chapterId": "8f1a2b3c-4d5e-6f7a-8b9c-0d1e2f3a4b5c",
        "title": "Chương 1: Kiến trúc Cốt lõi",
        "sortOrder": 1,
        "lessons": [
          {
            "lessonId": "7e1a2b3c-4d5e-6f7a-8b9c-0d1e2f3a4b5d",
            "title": "Bài 1: Phân rã Monolith thành 6 Vi dịch vụ",
            "lessonType": "VIDEO",
            "sortOrder": 1,
            "durationSeconds": 900,
            "isFreePreview": true
          },
          {
            "lessonId": "6d1a2b3c-4d5e-6f7a-8b9c-0d1e2f3a4b5e",
            "title": "Bài 2: Thiết lập Docker Compose 3-tier Network",
            "lessonType": "READING",
            "sortOrder": 2,
            "durationSeconds": 900,
            "isFreePreview": false
          }
        ]
      }
    ]
  }
  ```

---

## 3. Mẫu Payload 5 Sự Kiện RabbitMQ Outbox

Tất cả các sự kiện xuất bản lên Topic Exchange `course.events.exchange` với Message Envelope 7 trường chuẩn hóa:

### 3.1. `COURSE_SUBMITTED` (`course.events.submitted`)
```json
{
  "eventId": "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
  "eventType": "COURSE_SUBMITTED",
  "timestamp": "2026-10-28T10:15:00Z",
  "correlationId": "8f7e6d5c-4b3a-210f-edcb-a98765432100",
  "producer": "course-service",
  "version": "1.0",
  "payload": {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "title": "Lập trình Microservices toàn diện với Spring Boot 4 & Java 21",
    "instructorId": "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
    "instructorEmail": "instructor@lms.edu.vn",
    "submissionType": "INITIAL_CREATION",
    "totalChapters": 3,
    "totalLessons": 12,
    "totalDurationSeconds": 7200
  }
}
```

### 3.2. `COURSE_APPROVED` (`course.events.approved`)
```json
{
  "eventId": "2b3c4d5e-6f7a-8b9c-0d1e-2f3a4b5c6d7e",
  "eventType": "COURSE_APPROVED",
  "timestamp": "2026-10-28T10:30:00Z",
  "correlationId": "9a8b7c6d-5e4f-3a2b-1c0d-e9f8a7b6c5d4",
  "producer": "course-service",
  "version": "1.0",
  "payload": {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "title": "Lập trình Microservices toàn diện với Spring Boot 4 & Java 21",
    "slug": "lap-trinh-microservices-toan-dien-voi-spring-boot-4-java-21",
    "instructorId": "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
    "instructorEmail": "instructor@lms.edu.vn",
    "approvedBy": "admin-super-uuid",
    "publishedAt": "2026-10-28T10:30:00Z",
    "price": 499000.00
  }
}
```

### 3.3. `COURSE_UPDATED` (`course.events.updated` — Mang Delta Lesson IDs cho Enrollment)
```json
{
  "eventId": "3c4d5e6f-7a8b-9c0d-1e2f-3a4b5c6d7e8f",
  "eventType": "COURSE_UPDATED",
  "timestamp": "2026-10-28T10:45:00Z",
  "correlationId": "1b2c3d4e-5f6a-7b8c-9d0e-1f2a3b4c5d6e",
  "producer": "course-service",
  "version": "1.0",
  "payload": {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "courseTitle": "Lập trình Microservices toàn diện với Spring Boot 4 & Java 21",
    "instructorId": "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
    "changeSummary": "Bổ sung Chương 4 về Transactional Outbox Pattern, cập nhật video bài 2 và gỡ bài cũ.",
    "newTotalLessons": 13,
    "newTotalDurationSeconds": 8100,
    "addedLessonIds": [
      "e5f6a7b8-c9d0-1e2f-3a4b-5c6d7e8f9a0b"
    ],
    "removedLessonIds": [
      "3b2a1c0d-9e8f-7a6b-5c4d-3e2f1a0b9c8d"
    ]
  }
}
```

### 3.4. `COURSE_REJECTED` (`course.events.rejected`)
```json
{
  "eventId": "4d5e6f7a-8b9c-0d1e-2f3a-4b5c6d7e8f9a",
  "eventType": "COURSE_REJECTED",
  "timestamp": "2026-10-28T10:50:00Z",
  "correlationId": "2c3d4e5f-6a7b-8c9d-0e1f-2a3b4c5d6e7f",
  "producer": "course-service",
  "version": "1.0",
  "payload": {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "title": "Lập trình Microservices toàn diện",
    "instructorId": "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
    "rejectionReason": "Nội dung video bài 1 chất lượng âm thanh bị rè, đề nghị thu âm lại trước khi xuất bản.",
    "rejectedBy": "admin-super-uuid"
  }
}
```

### 3.5. `COURSE_SUSPENDED` (`course.events.suspended`)
```json
{
  "eventId": "5e6f7a8b-9c0d-1e2f-3a4b-5c6d7e8f9a0b",
  "eventType": "COURSE_SUSPENDED",
  "timestamp": "2026-10-28T10:55:00Z",
  "correlationId": "3d4e5f6a-7b8c-9d0e-1f2a-3b4c5d6e7f8a",
  "producer": "course-service",
  "version": "1.0",
  "payload": {
    "courseId": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
    "courseTitle": "Lập trình Microservices toàn diện",
    "instructorId": "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
    "reason": "Khóa học bị khiếu nại bản quyền tài liệu đính kèm theo công văn DMCA số 12/2026.",
    "suspendedBy": "admin-super-uuid"
  }
}
```

---

## 4. Từ Điển Mã Lỗi RFC 7807 (`application/problem+json`)

Khi có lỗi xảy ra, Course Service trả về Response Body tuân thủ chuẩn RFC 7807 với cấu trúc mẫu:

```json
{
  "type": "https://api.lms.com/errors/courses/shadow-draft-already-exists",
  "title": "Conflict",
  "status": 409,
  "detail": "Khóa học đã tồn tại một bản nháp song song đang xử lý với ID b1a2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c60.",
  "instance": "/api/v1/instructor/courses/9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d/shadow-draft",
  "errorCode": "SHADOW_DRAFT_ALREADY_EXISTS",
  "timestamp": "2026-10-28T11:00:00Z"
}
```

### Bảng Tra Cứu Toàn Bộ Mã Lỗi:

| Mã Lỗi (`errorCode`) | HTTP Status | Nguyên nhân Kích hoạt |
| :--- | :---: | :--- |
| `COURSE_NOT_FOUND` | 404 Not Found | ID khóa học không tồn tại hoặc chưa `PUBLISHED` khi truy cập công khai. |
| `CHAPTER_NOT_FOUND` | 404 Not Found | Chương mục không tồn tại hoặc không thuộc khóa học. |
| `LESSON_NOT_FOUND` | 404 Not Found | Bài học không tồn tại hoặc không thuộc chương mục. |
| `CATEGORY_NOT_FOUND` | 404 Not Found | Danh mục không tồn tại trong CSDL. |
| `NOT_COURSE_OWNER` | 403 Forbidden | Giảng viên không có quyền chỉnh sửa khóa học của người khác. |
| `LESSON_NOT_FREE_PREVIEW` | 403 Forbidden | Học viên chưa ghi danh yêu cầu học bài không có cờ Free Preview. |
| `COURSE_MISSING_REQUIREMENTS` | 400 Bad Request | Khóa học chưa đủ điều kiện tiên quyết `BR-COURSE-01` khi nộp duyệt. |
| `COURSE_LOCKED_PENDING_REVIEW`| 409 Conflict | Đề cương bị khóa chỉnh sửa vì đang chờ Admin duyệt (`BR-COURSE-02`). |
| `SHADOW_DRAFT_ALREADY_EXISTS` | 409 Conflict | Đã tồn tại bản nháp song song `BR-COURSE-04` chưa hoàn tất. |
| `SHADOW_DRAFT_NOT_FOUND` | 404 Not Found | Không tìm thấy bản nháp song song của khóa học này. |
| `SHADOW_DRAFT_LOCKED` | 409 Conflict | Bản nháp đang `PENDING_UPDATE` chờ Admin duyệt, không thể sửa tiếp. |
| `CATEGORY_IN_USE` | 409 Conflict | Danh mục đang chứa khóa học hoặc danh mục con, không thể xóa. |
| `INVALID_VIDEO_SOURCE` | 400 Bad Request | Định dạng video MinIO không hỗ trợ hoặc link YouTube không trích xuất được Video ID. |
| `FILE_SIZE_EXCEEDED` | 400 Bad Request | Video vượt quá 2GB hoặc tài liệu bổ trợ vượt quá 50MB. |
| `REJECTION_REASON_REQUIRED` | 400 Bad Request | Quản trị viên thiếu lý do từ chối kiểm duyệt bắt buộc. |
| `SUSPENSION_REASON_REQUIRED` | 400 Bad Request | Quản trị viên thiếu lý do tạm ẩn khóa học vi phạm. |
