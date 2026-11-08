# ĐẶC TẢ NGỮ CẢNH KỸ THUẬT CHI TIẾT (CONTEXT SPECIFICATION)
## Course & Content Service (`DES-SRV-02`) — LMS Microservices Platform

> **Phiên bản tài liệu:** 1.0 (Trích xuất toàn diện từ `@brainstorm`)  
> **Nguồn trích xuất chính:** [DES-SRV-02](../../brainstorm/design/services/DES-SRV-02_Course_Service.md), [DES-001](../../brainstorm/design/DES-001.md), [KABA_MICROSERVICES_HANDBOOK](../../brainstorm/handbook/KABA_MICROSERVICES_HANDBOOK.md), [02_SRS](../../brainstorm/requirements/02_SRS.md), [V1 Flyway Migration](../../brainstorm/database/migrations/course_service/V1__init_course_schema.sql), [ADR-001..009](../../brainstorm/design/adr).  
> **Mục đích:** Đóng gói trọn vẹn ranh giới, nghiệp vụ, lược đồ CSDL, hợp đồng API, sự kiện miền, tích hợp MinIO S3 và cơ chế bản nháp song song Shadow Draft cho riêng `course-service`, giúp lập trình viên và AI Agent triển khai mã nguồn độc lập, chính xác tuyệt đối mà không cần tra cứu phân tán.

---

## MỤC LỤC
1. [Tổng quan Ranh giới & Trọng tâm Dịch vụ](#1-tổng-quan-ranh-giới--trọng-tâm-dịch-vụ)
2. [Ma trận Use Cases & Luồng Nghiệp vụ Chính](#2-ma-trận-use-cases--luồng-nghiệp-vụ-chính)
3. [Quy tắc Nghiệp vụ & Bất biến Miền (Business Invariants)](#3-quy-tắc-nghiệp-vụ--bất-biến-miền-business-invariants)
4. [Thiết kế Cơ sở Dữ liệu & Flyway Schema (course_db)](#4-thiết-kế-cơ-sở-dữ-liệu--flyway-schema-course_db)
5. [Hợp đồng RESTful API (Public, Instructor, Admin & Internal)](#5-hợp-đồng-restful-api-public-instructor-admin--internal)
6. [Giao tiếp Liên Dịch vụ & MinIO S3 Storage](#6-giao-tiếp-liên-dịch-vụ--minio-s3-storage)
7. [Bảo mật, Caching Redis, Hiệu năng Loom & RFC 7807](#7-bảo-mật-caching-redis-hiệu-năng-loom--rfc-7807)
8. [Khoảng cách Hiện trạng (Gap Analysis) & Kế hoạch Lập trình Chi tiết](#8-khoảng-cách-hiện-trạng-gap-analysis--kế-hoạch-lập-trình-chi-tiết)

---

## 1. Tổng quan Ranh giới & Trọng tâm Dịch vụ

### 1.1. Phạm vi & Trách nhiệm Cốt lõi (Single Source of Truth)
**Course & Content Service** (`DES-SRV-02`) là dịch vụ trung tâm (Core Domain Service) quản lý toàn bộ nội dung học thuật, đề cương phân cấp và vòng đời kiểm duyệt khóa học trong hệ sinh thái LMS:
1. **Quản lý Cây Danh mục Khóa học (Hierarchical Categories):**
   * Quản lý cây danh mục đa cấp theo mô hình Adjacency List Pattern (`categories`), hỗ trợ icon, slug SEO và thứ tự sắp xếp.
2. **Quản lý Khóa học & Thông tin Mô tả (Course Aggregate Root):**
   * Quản lý thông tin khóa học cơ bản (`courses`): tiêu đề, mô tả, ảnh đại diện (thumbnail), video giới thiệu (trailer), cấp độ (`CourseLevel`), chế độ học (`FREE` hoặc `SEQUENTIAL`), giá bán, và thông tin dạng mảng JSONB (`what_you_will_learn`, `skills_gained`, `tools_used`, `prerequisites`).
   * Đóng vai trò Read Model tổng hợp các chỉ số: tổng số chương (`total_chapters`), tổng số bài (`total_lessons`), tổng thời lượng video (`total_duration_seconds`), số học viên ghi danh (`enrolled_count`), điểm đánh giá trung bình (`rating_avg`), và số lượt đánh giá (`rating_count`).
3. **Quản lý Đề cương 2 Cấp Chuẩn hóa (Curriculum Hierarchy):**
   * Quản lý Chương mục cấp 1 (`chapters`) và Bài học cấp 2 (`lessons`) gồm 2 phân loại: **Video** (đa nguồn MinIO hoặc YouTube) và **Reading** (nội dung Markdown).
   * Hỗ trợ gán cờ học thử miễn phí (`is_free_preview`) cho khách vãng lai và học viên chưa ghi danh.
   * Quản lý tài liệu đính kèm (`attachments`) và câu hỏi thường gặp (`course_faqs`).
4. **Quản lý Vòng đời & Quy trình Kiểm duyệt Khóa học (Course Lifecycle):**
   * Máy trạng thái khóa học: `DRAFT` $\rightarrow$ `PENDING_REVIEW` $\rightarrow$ `PUBLISHED` / `REJECTED` / `SUSPENDED`.
   * Cơ chế nộp duyệt khóa học mới theo điều kiện tiên quyết `BR-COURSE-01` và đóng băng chỉnh sửa theo `BR-COURSE-02`.
5. **Cơ chế Bản nháp Song song Shadow Draft & Atomic Swap (`BR-COURSE-04`):**
   * Cho phép Giảng viên chỉnh sửa khóa học đã xuất bản thông qua bản nháp song song (`course_drafts`) độc lập mà không ảnh hưởng tới người học hiện hành.
   * Quản lý quy trình Admin kiểm duyệt cập nhật (xem diff side-by-side) và thực thi **Atomic Swap** trong 1 Database Transaction duy nhất (bảo toàn `lesson_id` cũ, thêm bài mới, soft-delete bài gỡ bỏ, và phát hành sự kiện delta).
6. **Tích hợp Lưu trữ MinIO S3 An toàn (Data Plane Decoupling):**
   * Quản lý cấp Pre-signed URL tải lên (`PUT` - TTL 15m, giới hạn 2GB cho video và 50MB cho tài liệu) và phát thử (`GET` - TTL 15m) trực tiếp từ client lên MinIO S3 mà không nghẽn băng thông tầng ứng dụng.
7. **Xuất bản Sự kiện Miền (Domain Events Publisher per ADR-001):**
   * Xuất bản 5 sự kiện miền qua Transactional Outbox Pattern lên Topic Exchange `course.events.exchange`: `COURSE_SUBMITTED`, `COURSE_APPROVED`, `COURSE_REJECTED`, `COURSE_SUSPENDED`, `COURSE_UPDATED`.
8. **Cung cấp API Dữ liệu Nội bộ (Internal Service Provider):**
   * Cung cấp các endpoint nội bộ cho `Enrollment Service` (lấy cấu trúc đề cương, sinh URL phát video VOD), `Community Service` (kiểm tra trạng thái Publish), và BFF Gateway (tổng hợp Analytics).

### 1.2. Ranh giới Loại trừ (Out-of-Scope)
* **Không quản lý ghi danh & tiến độ học tập:** Việc ghi nhận học viên ghi danh và tiến độ hoàn thành từng bài học thuộc thẩm quyền duy nhất của **Enrollment & Progress Service** (`DES-SRV-04`).
* **Không thẩm định Single Active Stream:** Việc kiểm soát phiên phát video độc quyền chống gian lận (`BR-STREAM-01`) và chiếm khóa Redis Distributed Lock thuộc trách nhiệm của Enrollment Service. Course Service chỉ cung cấp endpoint nội bộ sinh link khi được Enrollment ủy quyền.
* **Không quản lý bài thi trắc nghiệm (Quiz):** Dữ liệu câu hỏi, đề thi quiz, tính giờ thi và chấm điểm thuộc về **Assessment Service** (`DES-SRV-05`). Course Service chỉ gọi Feign sang Assessment để lấy tóm tắt Quiz lồng vào đề cương hiển thị cho người học.
* **Không quản lý nhận xét & hỏi đáp:** Đánh giá sao (Reviews) và diễn đàn hỏi đáp theo bài học (Threaded Q&A) thuộc về **Community & Engagement Service** (`DES-SRV-03`).
* **Không gửi Email thông báo:** Notification Service (`DES-SRV-06`) tự động tiêu thụ các sự kiện RabbitMQ để gửi email/in-app notification.

### 1.3. Thông số Kỹ thuật & Cổng Dịch vụ
* **Nền tảng:** Java 21 LTS, Spring Boot 3.3.4, Spring Data JPA, Hibernate 6.x.
* **Luồng ảo (ADR-007):** Bật `spring.threads.virtual.enabled=true` (Project Loom) cho Tomcat nhúng và Task Executor.
* **Cơ sở dữ liệu:** PostgreSQL 16, CSDL `course_db`, quản lý bởi Flyway.
* **Lưu trữ Đối tượng:** MinIO S3 Client (`minio:8.5.12`), bucket `lms-courses` (hoặc `lms-course-media`).
* **Bộ nhớ đệm:** Redis 7.x (Cache-Aside cho Categories và Course Details).
* **Cổng dịch vụ:**
  * Nội bộ Docker Container: `8085/tcp` (kết nối mạng `lms-app-net`).
  * Môi trường Local Dev / Standalone: `8082` (khai báo trong `application.yml`).
* **Mạng Docker 3-tier Zero-Trust (ADR-008):**
  * `lms-app-net`: Nhận request từ API Gateway, gọi OpenFeign sang Assessment Service, kết nối Redis và RabbitMQ.
  * `lms-data-net`: Kết nối riêng biệt tới PostgreSQL `postgres_course:5432` và MinIO S3 `minio:9000`.

---

## 2. Ma trận Use Cases & Luồng Nghiệp vụ Chính

### 2.1. Danh mục Use Cases Bao phủ

| Mã Use Case | Tên Use Case | Vai trò | Trách nhiệm của Course Service |
| :--- | :--- | :--- | :--- |
| **`UC-INS-01`** | Tạo lập thông tin khóa học | `ROLE_INSTRUCTOR` | Khởi tạo khóa học ở trạng thái `DRAFT`, validate metadata, sinh SEO slug duy nhất. |
| **`UC-INS-02`** | Xây dựng đề cương phân cấp | `ROLE_INSTRUCTOR` | Quản lý chương mục (`chapters`) và bài học (`lessons`), hỗ trợ sắp xếp thứ tự và cuộn thời lượng. |
| **`UC-INS-03`** | Tải lên & Quản lý video bài giảng | `ROLE_INSTRUCTOR` | Cấp Pre-signed URL tải video lên MinIO hoặc kiểm tra gán link YouTube; cập nhật trạng thái `READY`. |
| **`UC-INS-04`** | Đính kèm tài liệu học tập | `ROLE_INSTRUCTOR` | Cấp Pre-signed URL tải tài liệu (PDF, Slide, Zip $\le 50$MB) và liên kết với bài học. |
| **`UC-INS-07`** | Gửi yêu cầu kiểm duyệt xuất bản mới | `ROLE_INSTRUCTOR` | Kiểm tra điều kiện tiên quyết `BR-COURSE-01`, chuyển `PENDING_REVIEW`, khóa sửa đổi, xuất bản `COURSE_SUBMITTED`. |
| **`UC-INS-11`** | Cập nhật khóa học & Gửi duyệt cập nhật | `ROLE_INSTRUCTOR` | Quản lý vòng đời Shadow Draft (`BR-COURSE-04`), lưu snapshot đề cương sửa đổi, gửi duyệt cập nhật. |
| **`UC-ADM-01`** | Kiểm duyệt xuất bản khóa học mới | `ROLE_ADMIN` | Thẩm định nội dung, Phê duyệt (`PUBLISHED`, xuất bản `COURSE_APPROVED`) hoặc Từ chối (`DRAFT`, kèm lý do). |
| **`UC-ADM-02`** | Kiểm duyệt yêu cầu cập nhật khóa học | `ROLE_ADMIN` | Xem so sánh Diff giữa Live và Draft, Phê duyệt (thực thi **Atomic Swap**, xuất bản `COURSE_UPDATED`) hoặc Từ chối. |
| **`UC-ADM-03`** | Tạm ẩn / Gỡ bỏ khóa học vi phạm | `ROLE_ADMIN` | Chuyển `SUSPENDED`, xóa cache Redis, xuất bản `COURSE_SUSPENDED` để hệ thống chặn ghi danh và ẩn tìm kiếm. |
| **`UC-ADM-04`** | Quản lý danh mục khóa học | `ROLE_ADMIN` | Thêm, sửa, xóa, sắp xếp cây danh mục đa cấp; bảo toàn toàn vẹn tham chiếu. |
| **`UC-GUEST-01`** | Khám phá & Tìm kiếm khóa học | `GUEST` / `STUDENT` | Cung cấp API lọc đa tiêu chí (danh mục, cấp độ, miễn phí/trả phí) và tìm kiếm toàn văn trigram. |
| **`UC-GUEST-02`** | Xem chi tiết & Học thử bài giảng | `GUEST` / `STUDENT` | Hiển thị thông tin khóa học, đề cương tổng hợp (kèm Quiz từ Assessment), cấp Pre-signed URL học thử Free Preview. |
| **`UC-INS-10`** | Xem Dashboard thống kê & Báo cáo | `ROLE_INSTRUCTOR` | **Collaborator:** Cung cấp endpoint nội bộ `GET /internal/courses/{id}/metrics` cho BFF Gateway. |
| **`UC-ADM-07`** | Xem Dashboard báo cáo toàn sàn | `ROLE_ADMIN` | **Collaborator:** Cung cấp endpoint nội bộ `GET /internal/courses/metrics` tổng hợp thống kê toàn sàn. |

---

### 2.2. Sơ đồ Tuần tự Nghiệp vụ Trọng yếu

#### Luồng 1: Giảng viên Tạo Đề cương & Tải Video lên MinIO (`UC-INS-01..03`)
```mermaid
sequenceDiagram
    autonumber
    actor Ins as Giảng viên (Instructor)
    participant GW as API Gateway
    participant CRS as Course Service (Port 8082)
    participant DB as PostgreSQL (course_db)
    participant S3 as MinIO S3 Storage

    Note over Ins,DB: 1. Khởi tạo Khóa học Nháp (UC-INS-01)
    Ins->>GW: POST /api/v1/instructor/courses (Title, CategoryId, Level, Description)
    GW->>CRS: Forward request (X-User-Id: instructorId, Role: INSTRUCTOR)
    CRS->>CRS: Validate dữ liệu, sinh SEO slug duy nhất
    CRS->>DB: INSERT INTO courses (status = 'DRAFT', instructor_id = instructorId, ...)
    DB-->>CRS: course_id (UUID)
    CRS-->>GW: 201 Created (course_id, slug, status: "DRAFT")
    GW-->>Ins: 201 Created

    Note over Ins,DB: 2. Xây dựng Đề cương Chương mục & Bài học (UC-INS-02)
    Ins->>GW: POST /api/v1/instructor/courses/{courseId}/chapters (title, sort_order)
    GW->>CRS: Forward request (Check Ownership: course.instructor_id == X-User-Id)
    CRS->>DB: INSERT INTO chapters (course_id, title, sort_order)
    DB-->>CRS: chapter_id (UUID)
    CRS-->>GW: 201 Created (chapter_id)
    GW-->>Ins: 201 Created

    Ins->>GW: POST /api/v1/instructor/chapters/{chapterId}/lessons (title, lesson_type: 'VIDEO', is_free_preview)
    GW->>CRS: Forward request
    CRS->>DB: INSERT INTO lessons (chapter_id, title, lesson_type, is_free_preview, sort_order)
    DB-->>CRS: lesson_id (UUID)
    CRS-->>GW: 201 Created (lesson_id)
    GW-->>Ins: 201 Created

    Note over Ins,S3: 3. Tải lên Video Bài giảng qua Pre-signed URL (UC-INS-03)
    Ins->>GW: POST /api/v1/instructor/lessons/{lessonId}/video/upload-url (fileName: "lesson1.mp4", fileSize)
    GW->>CRS: Forward request
    CRS->>CRS: Kiểm tra định dạng MP4/WebM, kích thước <= 2GB
    CRS->>S3: Generate Pre-signed PUT URL (bucket: lms-courses, TTL: 15m)
    S3-->>CRS: presignedUploadUrl, storageKey
    CRS-->>GW: 200 OK (presignedUploadUrl, storageKey)
    GW-->>Ins: 200 OK

    Ins->>S3: PUT /lms-courses/{storageKey} (Client tải trực tiếp lên MinIO S3)
    S3-->>Ins: 200 OK (Upload thành công)

    Ins->>GW: POST /api/v1/instructor/lessons/{lessonId}/video/confirm (storageKey, durationSeconds)
    GW->>CRS: Forward request
    CRS->>DB: UPDATE lessons SET video_source_type = 'MINIO', video_url = storageKey, video_duration_seconds = durationSeconds, video_status = 'READY' WHERE lesson_id = lessonId
    CRS->>DB: Tự động tính toán cuộn thời lượng cho chapters & courses
    CRS-->>GW: 200 OK (Video đã sẵn sàng)
    GW-->>Ins: 200 OK
```

#### Luồng 2: Học thử Bài giảng Miễn phí Free Preview (`UC-GUEST-02`)
```mermaid
sequenceDiagram
    autonumber
    actor Guest as Khách vãng lai / Học viên
    participant GW as API Gateway
    participant CRS as Course Service (Port 8082)
    participant DB as PostgreSQL (course_db)
    participant S3 as MinIO S3 Storage

    Guest->>GW: GET /api/v1/courses/{courseId}/preview-lessons/{lessonId} (Không bắt buộc JWT)
    GW->>CRS: Forward request
    CRS->>DB: SELECT * FROM lessons l JOIN chapters c ON l.chapter_id = c.chapter_id JOIN courses cs ON c.course_id = cs.course_id WHERE l.lesson_id = lessonId AND cs.course_id = courseId AND cs.status = 'PUBLISHED'
    alt Bài học không tồn tại hoặc khóa học chưa PUBLISHED
        CRS-->>GW: 404 Not Found (COURSE_NOT_FOUND)
        GW-->>Guest: 404 Not Found
    else is_free_preview == false
        CRS-->>GW: 403 Forbidden (LESSON_NOT_FREE_PREVIEW)
        GW-->>Guest: 403 Forbidden (Yêu cầu ghi danh khóa học để học tiếp)
    else is_free_preview == true (Hợp lệ)
        alt video_source_type == 'MINIO'
            CRS->>S3: Generate Pre-signed GET URL (TTL: 15m)
            S3-->>CRS: presignedPlaybackUrl
            CRS-->>GW: 200 OK (lessonType: "VIDEO", playbackUrl: presignedPlaybackUrl, isFreePreview: true)
            GW-->>Guest: 200 OK
            Guest->>S3: Phát Video trực tiếp qua link Pre-signed (Không chiếm khóa Redis Stream)
        else video_source_type == 'YOUTUBE'
            CRS-->>GW: 200 OK (lessonType: "VIDEO", youtubeUrl: video_url, isFreePreview: true)
            GW-->>Guest: 200 OK
        else lesson_type == 'READING'
            CRS-->>GW: 200 OK (lessonType: "READING", readingContent: markdownContent, isFreePreview: true)
            GW-->>Guest: 200 OK
        end
    end
```

#### Luồng 3: Nộp Duyệt & Phê duyệt Khóa học Mới (`UC-INS-07`, `UC-ADM-01`)
```mermaid
sequenceDiagram
    autonumber
    actor Ins as Giảng viên (Instructor)
    actor Adm as Quản trị viên (Admin)
    participant GW as API Gateway
    participant CRS as Course Service (Port 8082)
    participant DB as PostgreSQL (course_db)
    participant MQ as RabbitMQ (lms.events)
    participant NOT as Notification Service

    Note over Ins,CRS: Bước 1: Giảng viên nộp yêu cầu kiểm duyệt (UC-INS-07)
    Ins->>GW: POST /api/v1/instructor/courses/{id}/submit-review
    GW->>CRS: Forward request (X-User-Id, Role: INSTRUCTOR)
    CRS->>DB: SELECT * FROM courses WHERE course_id = id AND instructor_id = currentUserId
    CRS->>CRS: Kiểm tra điều kiện tối thiểu BR-COURSE-01 (>= 1 chapter, >= 1 lesson hoàn chỉnh)
    alt Không thỏa điều kiện
        CRS-->>GW: 400 Bad Request (COURSE_MISSING_REQUIREMENTS)
        GW-->>Ins: 400 Lỗi thiếu yêu cầu tiên quyết
    else Thỏa mãn
        CRS->>DB: UPDATE courses SET status = 'PENDING_REVIEW' WHERE course_id = id
        CRS->>DB: INSERT INTO outbox_events (event_type = 'COURSE_SUBMITTED', ...)
        CRS-->>GW: 200 OK (status: "PENDING_REVIEW")
        GW-->>Ins: 200 OK (Đã gửi duyệt, khóa chỉnh sửa theo BR-COURSE-02)
        CRS->>MQ: Publish COURSE_SUBMITTED
        MQ-->>NOT: Consume -> Báo Admin có khóa học mới cần duyệt
    end

    Note over Adm,CRS: Bước 2: Admin thẩm định & phê duyệt (UC-ADM-01)
    Adm->>GW: POST /api/v1/admin/courses/{id}/approve
    GW->>CRS: Forward request (Role: ADMIN)
    CRS->>DB: UPDATE courses SET status = 'PUBLISHED', published_at = CURRENT_TIMESTAMP WHERE course_id = id
    CRS->>DB: INSERT INTO outbox_events (event_type = 'COURSE_APPROVED', ...)
    CRS-->>GW: 200 OK (status: "PUBLISHED")
    GW-->>Adm: 200 OK (Đã xuất bản thành công)
    CRS->>MQ: Publish COURSE_APPROVED
    MQ-->>NOT: Consume -> Gửi thông báo chúc mừng Giảng viên
```

#### Luồng 4: Chu trình Shadow Draft — Cập nhật Khóa học Đã xuất bản (`UC-INS-11`, `UC-ADM-02`)
```mermaid
sequenceDiagram
    autonumber
    actor Ins as Giảng viên (Instructor)
    actor Adm as Quản trị viên (Admin)
    participant GW as API Gateway
    participant CRS as Course Service (Port 8082)
    participant DB as PostgreSQL (course_db)
    participant MQ as RabbitMQ (lms.events)
    participant ENR as Enrollment Service

    Note over Ins,CRS: Soạn thảo Shadow Draft & Gửi duyệt (UC-INS-11)
    Ins->>GW: POST /api/v1/instructor/courses/{id}/shadow-draft
    GW->>CRS: Khởi tạo bản nháp song song
    CRS->>DB: Snapshot Live Course -> INSERT INTO course_drafts (status: 'DRAFT_IN_PROGRESS')
    CRS-->>GW: 201 Created (Bản Published vẫn phục vụ học viên bình thường)
    GW-->>Ins: Sẵn sàng biên tập bản nháp

    Ins->>GW: PUT /api/v1/instructor/courses/{id}/shadow-draft (Nội dung đề cương mới)
    CRS->>DB: UPDATE course_drafts SET content_payload = newJsonPayload

    Ins->>GW: POST /api/v1/instructor/courses/{id}/shadow-draft/submit-review (changeSummary: "...")
    CRS->>DB: UPDATE course_drafts SET status = 'PENDING_UPDATE', submitted_at = NOW()
    CRS->>DB: INSERT INTO outbox_events (event_type = 'COURSE_SUBMITTED', ...)

    Note over Adm,ENR: Admin Duyệt Cập nhật & Atomic Swap (UC-ADM-02)
    Adm->>GW: GET /api/v1/admin/courses/{id}/shadow-draft/diff
    CRS-->>Adm: 200 OK (Hiển thị so sánh sai khác Side-by-side)

    Adm->>GW: POST /api/v1/admin/courses/{id}/shadow-draft/approve
    GW->>CRS: Forward approveUpdate
    Note over CRS,DB: Giao dịch Atomic Swap (1 Database Transaction duy nhất)
    CRS->>DB: 1. Khóa bi quan SELECT FOR UPDATE bản ghi<br/>2. Cập nhật in-place các bài cũ (bảo toàn lesson_id)<br/>3. INSERT các bài học mới (addedLessonIds)<br/>4. Soft-delete các bài bị gỡ bỏ (removedLessonIds)<br/>5. Cập nhật courses metadata & cuộn tổng thời lượng mới<br/>6. Đóng draft: status = 'APPROVED'<br/>7. INSERT outbox_events (COURSE_UPDATED kèm delta lesson IDs)
    CRS-->>GW: 200 OK (Cập nhật thành công)
    GW-->>Adm: 200 OK

    CRS->>MQ: Publish COURSE_UPDATED (courseId, addedLessonIds, removedLessonIds)
    MQ-->>ENR: Consume COURSE_UPDATED -> Tự động đồng bộ tiến độ học viên theo delta bài học
```

---

## 3. Quy tắc Nghiệp vụ & Bất biến Miền (Business Invariants)

### 3.1. Cây Danh mục Khóa học & Ràng buộc Cấu trúc
* **Mô hình Adjacency List:** Bảng `categories` có khóa ngoại tự tham chiếu `parent_id`. Danh mục gốc có `parent_id IS NULL`. Độ sâu danh mục không vượt quá 3 cấp để tránh truy vấn đệ quy phức tạp.
* **Toàn vẹn Xóa Danh mục:** CSDL áp dụng ràng buộc `ON DELETE RESTRICT`. Không thể xóa một danh mục nếu đang có khóa học tham chiếu hoặc đang chứa danh mục con (ném mã lỗi `409 Conflict` - `CATEGORY_IN_USE`).

### 3.2. Máy Trạng thái Khóa học Chính (Course Lifecycle State Machine)
* Khóa học có 5 trạng thái vòng đời chuẩn hóa: `DRAFT`, `PENDING_REVIEW`, `PUBLISHED`, `REJECTED`, `SUSPENDED`.

```mermaid
stateDiagram-v2
    [*] --> DRAFT : Giảng viên tạo mới (UC-INS-01)
    DRAFT --> PENDING_REVIEW : Nộp duyệt xuất bản (BR-COURSE-01 / UC-INS-07)
    PENDING_REVIEW --> PUBLISHED : Admin phê duyệt (UC-ADM-01)
    PENDING_REVIEW --> REJECTED : Admin từ chối kèm lý do (UC-ADM-01)
    REJECTED --> PENDING_REVIEW : Giảng viên sửa và nộp lại
    PUBLISHED --> SUSPENDED : Admin tạm ẩn vi phạm chính sách (UC-ADM-03)
    SUSPENDED --> PUBLISHED : Admin phục hồi xuất bản (UC-ADM-03)
    PUBLISHED --> [*]
```

* **Chuỗi chuyển tiếp trạng thái chuẩn hóa:**
  $$\text{DRAFT} \xrightarrow{\text{Nộp duyệt (BR-COURSE-01)}} \text{PENDING\_REVIEW} \xrightarrow{\text{Admin Duyệt}} \text{PUBLISHED}$$
  $$\text{PENDING\_REVIEW} \xrightarrow{\text{Admin Từ chối}} \text{REJECTED} \xrightarrow{\text{Sửa và Nộp lại}} \text{PENDING\_REVIEW}$$
  $$\text{PUBLISHED} \xrightarrow{\text{Admin Tạm ẩn vi phạm}} \text{SUSPENDED} \xrightarrow{\text{Admin Phục hồi}} \text{PUBLISHED}$$
* **Điều kiện Tiên quyết Nộp duyệt (`BR-COURSE-01`):** Khóa học phải có đầy đủ: tiêu đề, mô tả ngắn, mô tả chi tiết, ảnh thumbnail, tối thiểu 1 chương mục (`chapters`), và tối thiểu 1 bài học (`lessons`) hoàn chỉnh (Video MinIO trạng thái `READY`, hoặc YouTube URL hợp lệ, hoặc bài Reading $\ge 50$ từ). Nếu thiếu, ném mã lỗi `400 Bad Request` (`COURSE_MISSING_REQUIREMENTS`).
* **Đóng băng Chỉnh sửa (`BR-COURSE-02`):** Khi khóa học đang ở trạng thái `PENDING_REVIEW`, mọi thao tác sửa đổi tiêu đề, chương mục, bài học đều bị chặn (`409 Conflict` - `COURSE_LOCKED_PENDING_REVIEW`).
* **Cô lập Tìm kiếm Công khai (`BR-COURSE-03`):** Chỉ những khóa học ở trạng thái `PUBLISHED` và chưa bị xóa mềm (`deleted_at IS NULL`) mới được xuất hiện trên kết quả tìm kiếm và danh sách khóa học công khai.

### 3.3. Cơ chế Bản nháp Song song Shadow Draft & Atomic Swap (`BR-COURSE-04`)
* **Không sửa trực tiếp bản Live:** Giảng viên tuyệt đối không chỉnh sửa trực tiếp trên bản ghi `courses` đang `PUBLISHED`. Mọi cập nhật nội dung phải thông qua bản nháp song song lưu tại `course_drafts`.

```mermaid
stateDiagram-v2
    [*] --> DRAFT_IN_PROGRESS : Khởi tạo từ Live Course (UC-INS-11)
    DRAFT_IN_PROGRESS --> PENDING_UPDATE : Giảng viên nộp duyệt cập nhật (UC-INS-11)
    PENDING_UPDATE --> APPROVED : Admin phê duyệt (Atomic Swap) (UC-ADM-02)
    PENDING_UPDATE --> REJECTED : Admin từ chối kèm lý do (UC-ADM-02)
    REJECTED --> PENDING_UPDATE : Giảng viên sửa đổi và nộp lại
    REJECTED --> [*] : Hết hạn sau 30 ngày (Cronjob dọn dẹp)
    APPROVED --> [*] : Ghi đè Live Course & Phát COURSE_UPDATED
```

* **Tính Duy nhất của Active Draft:** Một khóa học chỉ được phép có tối đa 1 bản nháp hoạt động tại một thời điểm (ràng buộc bởi Partial Unique Index `uq_course_active_draft` với `status IN ('DRAFT_IN_PROGRESS', 'PENDING_UPDATE', 'REJECTED')`). Cố gắng tạo thêm bản nháp sẽ ném `409 Conflict` (`SHADOW_DRAFT_ALREADY_EXISTS`).
* **Bảo tồn Bản nháp bị Từ chối:** Khi Admin từ chối bản cập nhật (`REJECTED`), bản nháp không bị xóa mà chuyển sang lưu lý do từ chối `rejection_reason` và hạn hết hạn sau 30 ngày (`expires_at = NOW() + 30 days`). Giảng viên được phép sửa đổi tiếp ngay trên bản nháp này để nộp lại.
* **Quy trình Atomic Swap:** Khi Admin bấm Approve Update, toàn bộ thay đổi được áp dụng vào bản Live trong 1 Database Transaction duy nhất:
  1. Giữ nguyên `lesson_id` cũ cho các bài học được sửa nội dung (In-place Update) để bảo toàn tiến độ học tập và thảo luận hỏi đáp đã có.
  2. Tạo mới `lesson_id` cho các bài học mới thêm vào đề cương $\rightarrow$ gom vào danh sách `addedLessonIds`.
  3. Đánh dấu xóa mềm (`deleted_at = NOW()`) cho các bài học bị gỡ bỏ $\rightarrow$ gom vào danh sách `removedLessonIds`.
  4. Cập nhật metadata khóa học và tính lại tổng thời lượng.
  5. Đóng draft (`status = 'APPROVED'`) và ghi Outbox Event `COURSE_UPDATED` chứa đầy đủ delta IDs.

### 3.4. Đa Nguồn Video & Quy chuẩn Lưu trữ MinIO
* **Video MinIO (`MINIO`):** Hỗ trợ video định dạng `video/mp4` và `video/webm`. Giới hạn dung lượng tối đa **2GB**. Pre-signed Upload URL có thời hạn hiệu lực **15 phút**.
* **Video YouTube (`YOUTUBE`):** Trích xuất chính xác 11 ký tự Video ID qua Regex chuẩn và chuẩn hóa lưu dưới dạng `https://www.youtube.com/watch?v={videoId}`. Trạng thái chuyển `READY` tức thì.
* **Tài liệu Đính kèm (`attachments`):** Chỉ chấp nhận các định dạng học thuật (PDF, PPTX, PPT, ZIP, PNG, JPG) với dung lượng tối đa **50MB**.

---

## 4. Thiết kế Cơ sở Dữ liệu & Flyway Schema (`course_db`)

### 4.1. Sơ đồ Thực thể Quan hệ (Mermaid ERD)

```mermaid
erDiagram
    CATEGORIES ||--o{ CATEGORIES : "parent_id"
    CATEGORIES ||--o{ COURSES : "category_id"
    COURSES ||--o{ CHAPTERS : "course_id"
    CHAPTERS ||--o{ LESSONS : "chapter_id"
    LESSONS ||--o{ ATTACHMENTS : "lesson_id"
    COURSES ||--o{ COURSE_FAQS : "course_id"
    COURSES ||--o{ COURSE_DRAFTS : "course_id"

    CATEGORIES {
        uuid category_id PK
        uuid parent_id FK
        varchar name
        varchar slug UK
        text description
        varchar icon_url
        int sort_order
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
    }

    COURSES {
        uuid course_id PK
        uuid instructor_id "Logical FK -> auth_db.users"
        uuid category_id FK
        varchar title
        varchar slug UK
        varchar short_description
        text description
        varchar thumbnail_url
        varchar trailer_video_url
        numeric price
        boolean is_free
        varchar level
        varchar learning_mode
        int estimated_duration_hours
        varchar language
        jsonb what_you_will_learn
        jsonb skills_gained
        jsonb tools_used
        jsonb prerequisites
        varchar status
        timestamptz published_at
        int total_chapters
        int total_lessons
        int total_duration_seconds
        int enrolled_count
        numeric rating_avg
        int rating_count
        int version "Optimistic Lock"
        timestamptz created_at
        timestamptz updated_at
        timestamptz deleted_at
    }

    CHAPTERS {
        uuid chapter_id PK
        uuid course_id FK
        varchar title
        text description
        int sort_order
        int total_duration_seconds
        timestamptz created_at
        timestamptz updated_at
    }

    LESSONS {
        uuid lesson_id PK
        uuid chapter_id FK
        varchar title
        varchar lesson_type
        int sort_order
        boolean is_free_preview
        varchar video_source_type
        varchar video_url
        int video_duration_seconds
        varchar video_status
        text reading_content
        int reading_estimated_minutes
        timestamptz created_at
        timestamptz updated_at
    }

    ATTACHMENTS {
        uuid attachment_id PK
        uuid lesson_id FK
        varchar file_name
        varchar file_type
        bigint file_size_bytes
        varchar storage_path
        int sort_order
        timestamptz created_at
    }

    COURSE_FAQS {
        uuid faq_id PK
        uuid course_id FK
        varchar question
        text answer
        int sort_order
        timestamptz created_at
    }

    COURSE_DRAFTS {
        uuid draft_id PK
        uuid course_id FK
        uuid instructor_id "Logical FK"
        varchar status
        text change_summary
        jsonb content_payload
        text rejection_reason
        uuid reviewed_by "Logical FK"
        timestamptz reviewed_at
        timestamptz submitted_at
        timestamptz expires_at
        timestamptz created_at
        timestamptz updated_at
    }

    OUTBOX_EVENTS {
        uuid id PK
        varchar aggregate_type
        uuid aggregate_id
        varchar event_type
        jsonb payload
        varchar status
        timestamptz created_at
        timestamptz processed_at
    }

    CONSUMED_EVENTS {
        uuid event_id PK
        varchar event_type
        varchar producer
        timestamptz consumed_at
    }
```

### 4.2. Chiến lược Chỉ mục Tối ưu (Indexing Strategy)
1. **Lọc đa tiêu chí:** `CREATE INDEX idx_courses_explore_filter ON courses (category_id, status, level, is_free, price) WHERE deleted_at IS NULL;`
2. **Tìm kiếm Trigram Tiêu đề:** `CREATE INDEX idx_courses_search_trgm ON courses USING gin (title gin_trgm_ops, short_description gin_trgm_ops) WHERE status = 'PUBLISHED' AND deleted_at IS NULL;`
3. **Sắp xếp Đề cương:** `idx_chapters_course_sort (course_id, sort_order)`, `idx_lessons_chapter_sort (chapter_id, sort_order)`.
4. **Học thử Free Preview:** `CREATE INDEX idx_lessons_free_preview ON lessons (lesson_id, chapter_id) WHERE is_free_preview = true;`
5. **Duy nhất cho Active Shadow Draft:** `CREATE UNIQUE INDEX uq_course_active_draft ON course_drafts (course_id) WHERE status IN ('DRAFT_IN_PROGRESS', 'PENDING_UPDATE', 'REJECTED');`
6. **Quét Outbox Worker:** `CREATE INDEX idx_outbox_status_created ON outbox_events (status, created_at) WHERE status IN ('PENDING', 'PROCESSING');`

---

## 5. Hợp đồng RESTful API (Public, Instructor, Admin & Internal)

### 5.1. Danh mục Endpoints Phân theo Nhóm Quyền

| STT | HTTP Method | Endpoint URI | Phân quyền | Mô tả Tóm tắt | Response |
| :---: | :--- | :--- | :--- | :--- | :---: |
| 1 | `GET` | `/api/v1/categories` | Public | Lấy cây danh mục phân cấp (Redis Cache 24h) | 200 OK |
| 2 | `GET` | `/api/v1/categories/{id}` | Public | Lấy chi tiết một danh mục theo UUID | 200 OK, 404 |
| 3 | `POST`| `/api/v1/admin/categories` | `ROLE_ADMIN` | Tạo danh mục mới trong cây phân cấp | 201 Created |
| 4 | `PUT` | `/api/v1/admin/categories/{id}` | `ROLE_ADMIN` | Cập nhật thông tin danh mục, đổi danh mục cha | 200 OK, 409 |
| 5 | `DELETE`| `/api/v1/admin/categories/{id}` | `ROLE_ADMIN`| Xóa danh mục (bị chặn nếu có khóa học/con) | 204 No Content |
| 6 | `PUT` | `/api/v1/admin/categories/reorder` | `ROLE_ADMIN`| Sắp xếp lại thứ tự các danh mục | 200 OK |
| 7 | `GET` | `/api/v1/courses` | Public | Tìm kiếm, lọc khóa học đa tiêu chí | 200 OK |
| 8 | `GET` | `/api/v1/courses/{id}` | Public | Chi tiết khóa học, đề cương, trailer, FAQ | 200 OK, 404 |
| 9 | `GET` | `/api/v1/courses/{courseId}/preview-lessons/{lessonId}` | Public | Học thử bài học Free Preview | 200 OK, 403 |
| 10| `POST`| `/api/v1/instructor/courses` | `ROLE_INSTRUCTOR`| Khởi tạo khóa học nháp (`DRAFT`) | 201 Created |
| 11| `GET` | `/api/v1/instructor/courses` | `ROLE_INSTRUCTOR`| Danh sách khóa học do giảng viên sở hữu | 200 OK |
| 12| `GET` | `/api/v1/instructor/courses/{id}` | `ROLE_INSTRUCTOR`| Chi tiết khóa học để giảng viên biên tập | 200 OK, 403 |
| 13| `PUT` | `/api/v1/instructor/courses/{id}` | `ROLE_INSTRUCTOR`| Cập nhật metadata khóa học | 200 OK, 409 |
| 14| `POST`| `/api/v1/instructor/courses/{id}/chapters` | `ROLE_INSTRUCTOR`| Thêm chương mục mới vào đề cương | 201 Created |
| 15| `PUT` | `/api/v1/instructor/chapters/{id}` | `ROLE_INSTRUCTOR`| Cập nhật tiêu đề, mô tả chương mục | 200 OK |
| 16| `DELETE`| `/api/v1/instructor/chapters/{id}` | `ROLE_INSTRUCTOR`| Xóa chương mục và các bài học trực thuộc | 204 No Content |
| 17| `PUT` | `/api/v1/instructor/courses/{id}/chapters/reorder` | `ROLE_INSTRUCTOR`| Sắp xếp lại thứ tự các chương mục | 200 OK |
| 18| `POST`| `/api/v1/instructor/chapters/{id}/lessons` | `ROLE_INSTRUCTOR`| Thêm bài học mới vào chương | 201 Created |
| 19| `PUT` | `/api/v1/instructor/lessons/{id}` | `ROLE_INSTRUCTOR`| Cập nhật thông tin bài học | 200 OK |
| 20| `DELETE`| `/api/v1/instructor/lessons/{id}` | `ROLE_INSTRUCTOR`| Xóa bài học khỏi đề cương | 204 No Content |
| 21| `POST`| `/api/v1/instructor/lessons/{id}/video/upload-url` | `ROLE_INSTRUCTOR`| Lấy Pre-signed URL tải video lên MinIO | 200 OK |
| 22| `POST`| `/api/v1/instructor/lessons/{id}/video/confirm` | `ROLE_INSTRUCTOR`| Xác nhận tải video lên MinIO thành công | 200 OK |
| 23| `PUT` | `/api/v1/instructor/lessons/{id}/video/youtube` | `ROLE_INSTRUCTOR`| Gán nguồn video bài giảng từ YouTube | 200 OK |
| 24| `POST`| `/api/v1/instructor/lessons/{id}/attachments/upload-url` | `ROLE_INSTRUCTOR`| Lấy Pre-signed URL tải tài liệu đính kèm | 200 OK |
| 25| `POST`| `/api/v1/instructor/lessons/{id}/attachments` | `ROLE_INSTRUCTOR`| Lưu bản ghi tài liệu đính kèm sau tải lên | 201 Created |
| 26| `DELETE`| `/api/v1/instructor/attachments/{id}` | `ROLE_INSTRUCTOR`| Xóa tài liệu đính kèm | 204 No Content |
| 27| `POST`| `/api/v1/instructor/courses/{id}/submit-review` | `ROLE_INSTRUCTOR`| Nộp khóa học nháp chờ Admin duyệt (`BR-COURSE-01`)| 200 OK, 400 |
| 28| `POST`| `/api/v1/instructor/courses/{id}/shadow-draft` | `ROLE_INSTRUCTOR`| Tạo bản nháp Shadow Draft từ bản Published | 201 Created, 409 |
| 29| `GET` | `/api/v1/instructor/courses/{id}/shadow-draft` | `ROLE_INSTRUCTOR`| Lấy nội dung bản nháp Shadow Draft | 200 OK, 404 |
| 30| `PUT` | `/api/v1/instructor/courses/{id}/shadow-draft` | `ROLE_INSTRUCTOR`| Lưu nội dung sửa đổi vào bản nháp | 200 OK, 409 |
| 31| `DELETE`| `/api/v1/instructor/courses/{id}/shadow-draft`| `ROLE_INSTRUCTOR`| Hủy bỏ bản nháp Shadow Draft | 204 No Content |
| 32| `POST`| `/api/v1/instructor/courses/{id}/shadow-draft/submit-review` | `ROLE_INSTRUCTOR`| Nộp yêu cầu duyệt cập nhật Shadow Draft | 200 OK, 409 |
| 33| `GET` | `/api/v1/admin/courses/pending-review` | `ROLE_ADMIN` | Danh sách khóa học mới nộp chờ duyệt | 200 OK |
| 34| `POST`| `/api/v1/admin/courses/{id}/approve` | `ROLE_ADMIN` | Phê duyệt xuất bản khóa học mới | 200 OK |
| 35| `POST`| `/api/v1/admin/courses/{id}/reject` | `ROLE_ADMIN` | Từ chối xuất bản khóa học mới kèm lý do | 200 OK, 400 |
| 36| `GET` | `/api/v1/admin/courses/pending-updates` | `ROLE_ADMIN` | Danh sách yêu cầu cập nhật Shadow Draft | 200 OK |
| 37| `GET` | `/api/v1/admin/courses/{id}/shadow-draft/diff` | `ROLE_ADMIN` | Xem so sánh sai khác (Diff) Side-by-side | 200 OK |
| 38| `POST`| `/api/v1/admin/courses/{id}/shadow-draft/approve` | `ROLE_ADMIN` | Duyệt cập nhật (thực thi Atomic Swap) | 200 OK |
| 39| `POST`| `/api/v1/admin/courses/{id}/shadow-draft/reject` | `ROLE_ADMIN` | Từ chối duyệt cập nhật kèm lý do | 200 OK, 400 |
| 40| `POST`| `/api/v1/admin/courses/{id}/suspend` | `ROLE_ADMIN` | Tạm ẩn khóa học vi phạm chính sách | 200 OK, 400 |
| 41| `POST`| `/api/v1/admin/courses/{id}/unsuspend` | `ROLE_ADMIN` | Phục hồi trạng thái Published | 200 OK |
| 42| `GET` | `/internal/courses/{id}/structure` | Internal Feign | Lấy cấu trúc đề cương cho Enrollment Service | 200 OK |
| 43| `GET` | `/internal/courses/{id}/status` | Internal Feign | Kiểm tra trạng thái PUBLISHED cho Community | 200 OK |
| 44| `GET` | `/internal/lessons/{id}/video-url` | Internal Feign | Cấp link phát video sau khi Enrollment chiếm lock | 200 OK |
| 45| `GET` | `/internal/courses/metrics` | Internal Feign | Cung cấp số liệu tổng quan toàn sàn cho Admin | 200 OK |
| 46| `GET` | `/internal/courses/{id}/metrics` | Internal Feign | Cung cấp chỉ số cơ sở cho Instructor BFF Analytics | 200 OK |

---

## 6. Giao tiếp Liên Dịch vụ & MinIO S3 Storage

### 6.1. Danh mục 5 Domain Events Xuất bản qua RabbitMQ
Toàn bộ sự kiện được phát hành qua Transactional Outbox Pattern lên Topic Exchange `course.events.exchange`, tuân thủ Message Envelope 7 trường chuẩn hóa (`eventId`, `eventType`, `timestamp`, `correlationId`, `producer: "course-service"`, `version: "1.0"`, `payload`).

| Tên Sự kiện (`eventType`) | Routing Key | Thời điểm Kích hoạt | Service Tiêu thụ & Mục đích |
| :--- | :--- | :--- | :--- |
| **`COURSE_SUBMITTED`** | `course.events.submitted` | Nộp duyệt mới (`UC-INS-07`) hoặc nộp duyệt Shadow Draft (`UC-INS-11`). | **Notification:** Thông báo Admin có yêu cầu kiểm duyệt mới. |
| **`COURSE_APPROVED`** | `course.events.approved` | Admin phê duyệt xuất bản mới (`UC-ADM-01`). | **Notification:** Báo tin vui cho Giảng viên; **Search:** Cập nhật chỉ mục tìm kiếm. |
| **`COURSE_REJECTED`** | `course.events.rejected` | Admin từ chối duyệt (`UC-ADM-01` hoặc `UC-ADM-02`). | **Notification:** Gửi email kèm lý do từ chối để Giảng viên chỉnh sửa. |
| **`COURSE_SUSPENDED`** | `course.events.suspended` | Admin tạm ẩn khóa học vi phạm (`UC-ADM-03`). | **Enrollment:** Chặn đăng ký mới; **Notification:** Cảnh báo giảng viên & học viên. |
| **`COURSE_UPDATED`** | `course.events.updated` | Admin duyệt Shadow Draft & hoàn tất Atomic Swap. | **Enrollment:** Điều chỉnh tiến độ học viên theo `addedLessonIds` và `removedLessonIds`. |

### 6.2. Lời gọi Đồng bộ OpenFeign Ra Ngoài (Outbound REST Calls)
Theo sơ đồ DAG phi chu trình ([DES-001 §4.1](../DES-001.md)), Course Service **chỉ gọi đồng bộ duy nhất ra Assessment Service** để lấy tóm tắt bài kiểm tra Quiz khi dựng cấu trúc đề cương cho người học:
```java
@FeignClient(name = "assessment-service", url = "${app.services.assessment-url}")
public interface AssessmentClient {
    @GetMapping("/internal/quizzes/by-chapter/{chapterId}")
    List<QuizSummaryDto> getQuizzesByChapter(@PathVariable("chapterId") UUID chapterId);
}
```
* **Resilience4j Fail-Open:** Khi Assessment Service gặp sự cố hoặc timeout (> 2.000ms), fallback trả về danh sách rỗng `Collections.emptyList()` để màn hình chi tiết khóa học vẫn hiển thị bài học bình thường mà không bị crash giao diện.

---

## 7. Bảo mật, Caching Redis, Hiệu năng Loom & RFC 7807

### 7.1. Phân quyền Hai Lớp (Two-tier Auth) & RBAC
* **Tầng 1 (Gateway):** Giải mã JWT, lọc blacklist Redis, đẩy định danh qua Headers: `X-User-Id`, `X-User-Roles`.
* **Tầng 2 (Course Service):** Kiểm tra vai trò `@PreAuthorize("hasRole('ADMIN')")` hoặc `@PreAuthorize("hasRole('INSTRUCTOR')")`.
* **Kiểm tra Quyền Sở hữu (@CheckCourseOwnership):** Mọi thao tác sửa đổi trên khóa học, chương, bài học, tài liệu, shadow draft đều phải đối chiếu `course.instructor_id == X-User-Id`.

### 7.2. Chiến lược Caching Redis
* `courses:categories:tree`: Cache JSON cây danh mục (TTL 24h), xóa khi có thay đổi danh mục.
* `courses:details:{courseId}`: Cache JSON chi tiết khóa học (TTL 30m), xóa khi duyệt xuất bản, duyệt update hoặc suspend.
* `courses:metrics:summary`: Cache JSON số liệu tổng hợp (TTL 5m).

### 7.3. Từ điển Mã lỗi Nghiệp vụ RFC 7807 (`application/problem+json`)
* `COURSE_NOT_FOUND` (404) | `CHAPTER_NOT_FOUND` (404) | `LESSON_NOT_FOUND` (404) | `CATEGORY_NOT_FOUND` (404).
* `NOT_COURSE_OWNER` (403): Giảng viên không có quyền can thiệp khóa học của người khác.
* `LESSON_NOT_FREE_PREVIEW` (403): Bài học yêu cầu ghi danh chính thức.
* `COURSE_MISSING_REQUIREMENTS` (400): Không đủ điều kiện nộp duyệt `BR-COURSE-01`.
* `COURSE_LOCKED_PENDING_REVIEW` (409): Khóa học đang chờ duyệt, khóa sửa đổi `BR-COURSE-02`.
* `SHADOW_DRAFT_ALREADY_EXISTS` (409): Đã có bản nháp đang xử lý.
* `SHADOW_DRAFT_LOCKED` (409): Bản nháp đang chờ Admin duyệt, không được sửa.
* `CATEGORY_IN_USE` (409): Danh mục đang chứa khóa học hoặc danh mục con.
* `FILE_SIZE_EXCEEDED` (400): Video vượt 2GB hoặc tài liệu vượt 50MB.

---

## 8. Khoảng cách Hiện trạng (Gap Analysis) & Kế hoạch Lập trình Chi tiết

### 8.1. Ma trận Đối chiếu So khớp Hiện trạng (Gap Matrix)

| Nhóm Thành phần | Thiết kế Đặc tả (`DES-SRV-02`) | Hiện trạng Mã nguồn (`course-service`) | Đánh giá & Việc Cần Làm |
| :--- | :--- | :--- | :--- |
| **CSDL & Flyway** | 9 bảng CSDL, Khóa ngoại, Chỉ mục tối ưu composite/partial. | File `V1__init_course_schema.sql` đã có đầy đủ 9 bảng & indexes. | **Đã hoàn thành 100%**. |
| **Domain Entities** | 9 Thực thể JPA tương ứng với 9 bảng CSDL. | Đã có: `Course`, `Chapter`, `Lesson`, `Category`, `CourseDraft`, `CourseFaq`, `Attachment`, `OutboxEvent`, `ConsumedEvent`. | **Đã hoàn thành 100%**. |
| **Repositories** | Spring Data JPA Repositories cho tất cả thực thể. | Đã có: `CategoryRepository`, `ChapterRepository`, `CourseRepository`, `LessonRepository`. | **Thiếu:** `CourseDraftRepository`, `AttachmentRepository`, `CourseFaqRepository`, `OutboxEventRepository`. |
| **Internal Feign APIs** | 5 Internal APIs phục vụ Enrollment, Community, Admin, BFF. | Chỉ có 2 APIs cơ bản trả về mock trong `CourseInternalController`: `GET /internal/courses/{id}`, `GET /internal/lessons/{id}`. | **Thiếu 3 APIs:** `/internal/courses/{id}/structure`, `/internal/courses/{id}/status`, `/internal/lessons/{id}/video-url`. |
| **Public & Browse APIs** | Lấy cây danh mục, tìm kiếm lọc khóa học, xem chi tiết khóa học, học thử Free Preview. | Chưa có bất kỳ Public Controller nào. | **Cần bổ sung:** `CategoryPublicController`, `CoursePublicController`. |
| **Instructor APIs** | Quản lý khóa học, đề cương chương/bài, upload video MinIO, nộp duyệt `BR-COURSE-01`, Shadow Draft `BR-COURSE-04`. | Chưa có Instructor Controller nào. | **Cần bổ sung:** `InstructorCourseController`, `InstructorCurriculumController`, `InstructorMediaController`, `InstructorShadowDraftController`. |
| **Admin Moderation APIs**| Phê duyệt xuất bản mới, phê duyệt Shadow Draft (Atomic Swap), tạm ẩn khóa học, CRUD danh mục. | Chưa có Admin Controller nào. | **Cần bổ sung:** `AdminCategoryController`, `AdminCourseModerationController`. |
| **Business Services** | Xử lý nghiệp vụ Shadow Draft, Atomic Swap, MinIO presigned URL, kiểm tra sở hữu, tính cuộn thời lượng. | Chưa có package `service`. | **Cần xây dựng tầng Service hoàn chỉnh**. |
| **Outbox & RabbitMQ** | Ghi nhận sự kiện Outbox và Scheduled Worker quét phát hành lên Topic Exchange. | Đã có entity `OutboxEvent` nhưng chưa có Scheduled Worker hay cấu hình RabbitMQ. | **Cần bổ sung:** Outbox Publisher Service & RabbitMQ configuration. |

### 8.2. Kế hoạch Lập trình Tiếp theo (4 Pha Triển khai)
1. **Pha 1 — Hoàn thiện Internal APIs & Tầng Dữ liệu:**
   * Bổ sung các Repositories còn thiếu (`CourseDraftRepository`, `OutboxEventRepository`, v.v.).
   * Cài đặt hoàn chỉnh 5 Internal Endpoints trong `CourseInternalController` (truy vấn CSDL thật, cung cấp cấu trúc đề cương cho Enrollment Service).
2. **Pha 2 — Phân hệ Danh mục & Khám phá Công khai (Public Browse & Categories):**
   * Triển khai `CategoryService` và `CategoryController` (Cây phân cấp Adjacency List, Cache Redis).
   * Triển khai `CoursePublicController`: Tìm kiếm toàn văn, lọc đa tiêu chí, chi tiết khóa học và học thử Free Preview qua MinIO Pre-signed URL.
3. **Pha 3 — Phân hệ Giảng viên & Tích hợp MinIO (Instructor Studio):**
   * Triển khai CRUD Khóa học, Chương mục, Bài học, tính toán thời lượng cuộn lên.
   * Tích hợp MinIO Client SDK: Cấp Pre-signed Upload URL và xác nhận upload video/tài liệu.
   * Xử lý nộp duyệt khóa học mới theo điều kiện `BR-COURSE-01` và chuyển trạng thái `PENDING_REVIEW`.
4. **Pha 4 — Phân hệ Bản nháp Song song Shadow Draft & Admin Moderation:**
   * Triển khai động cơ Shadow Draft: Snapshot JSONB, lưu nháp, nộp duyệt cập nhật.
   * Triển khai Admin Moderation: Xem diff side-by-side, Approve/Reject, thực thi **Atomic Swap Transaction** và ghi nhận Outbox Events.
   * Cài đặt Scheduled Outbox Publisher Worker xuất bản lên RabbitMQ.
