---
name: flyway-database-engineer
description: Specialized in PostgreSQL course_db architecture, Flyway versioned migrations, partial indexing, schema integrity, and optimistic locking in Course Service.
license: MIT
---

# Flyway Database Engineer — Kỹ Năng Thiết Kế Cơ Sở Dữ Liệu PostgreSQL & Flyway (Course Service)

> Chuyên gia thiết kế lược đồ dữ liệu và quản trị migration phiên bản qua **Flyway** trên **PostgreSQL 16** cho `course_db`.

---

## 1. Nguyên Tắc Bất Di Bất Dịch: Database-per-service (`course_db`)

1. **CSDL Độc Lập Hoàn Toàn:**
   - CSDL của service: `course_db`.
   - Các bảng cốt lõi: `categories`, `courses`, `chapters`, `lessons`, `attachments`, `course_drafts`, `course_faqs`, `outbox_events`, `consumed_events`.
2. **Không Cross-Database Foreign Keys:**
   - Trường tham chiếu đến Giảng viên (`instructor_id`) là kiểu dữ liệu `UUID` thuần túy, không tạo Foreign Key vật lý sang database của auth-service.
3. **Optimistic Locking:**
   - Bảng `courses` và `course_drafts` sử dụng trường `version INT NOT NULL DEFAULT 0` kèm annotation `@Version` trong JPA Entity để chống ghi đè dữ liệu (lost updates) khi nhiều admin/giảng viên cùng thao tác.

---

## 2. Chuẩn Mực Quản Trị Migration Phiên Bản Qua Flyway

Mọi thay đổi cấu trúc bảng CSDL phải được viết thành script SQL lưu tại:
`src/main/resources/db/migration/`

### Quy ước Đặt tên Script:
- `V1__init_course_schema.sql`: Khởi tạo bảng, khóa chính, khóa ngoại nội bộ, indexes.
- `V2__seed_initial_categories.sql`: Dữ liệu danh mục gốc (Backend, Frontend, DevOps, AI/ML).
- `V3__add_{feature}_columns.sql`: Thêm cột mới theo yêu cầu tính năng.

### Mẫu Thiết Kế Chỉ Mục Tối Ưu (Partial Indexing):
```sql
-- Partial Index: Tăng tốc độ tối đa cho API tìm kiếm khóa học công khai
CREATE INDEX idx_courses_published ON courses (status) WHERE status = 'PUBLISHED';

-- Foreign Key nội bộ giữa Chapter và Course
CREATE INDEX idx_chapters_course_id ON chapters (course_id);

-- Foreign Key nội bộ giữa Lesson và Chapter
CREATE INDEX idx_lessons_chapter_id ON lessons (chapter_id);
```

---

## 3. Quy Tắc Viết SQL Script Flyway An Toàn
1. **Không sửa đổi file migration đã chạy (Immutable Scripts):**
   - Một khi file `V{n}__...sql` đã được commit và chạy trên môi trường test/staging, tuyệt đối không sửa nội dung file đó. Mọi thay đổi phải tạo file `V{n+1}__...sql` mới.
2. **Sử dụng lệnh an toàn (Idempotent DDL):**
   - Sử dụng `CREATE EXTENSION IF NOT EXISTS "pgcrypto";`
   - Sử dụng `CREATE TABLE IF NOT EXISTS ...` hoặc kiểm tra điều kiện an toàn khi cần.
