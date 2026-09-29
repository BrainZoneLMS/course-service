-- ============================================================================
-- COURSE & CONTENT SERVICE (DES-SRV-02) — course_db
-- Flyway Migration: V1__init_course_schema.sql
-- Target Database: PostgreSQL 16
-- Principles: Database-per-service (ADR-006), Shadow Draft (BR-COURSE-04), Outbox (ADR-002)
-- ============================================================================

-- Bật các tiện ích mở rộng bắt buộc
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
CREATE EXTENSION IF NOT EXISTS "pg_trgm";

-- ----------------------------------------------------------------------------
-- 1. CÂY DANH MỤC PHÂN CẤP (Adjacency List Pattern)
-- ----------------------------------------------------------------------------
CREATE TABLE categories (
    category_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_id UUID REFERENCES categories(category_id) ON DELETE RESTRICT,
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(120) NOT NULL UNIQUE,
    description TEXT,
    icon_url VARCHAR(255),
    sort_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE categories IS 'Cây danh mục phân cấp Adjacency List Pattern';
COMMENT ON COLUMN categories.category_id IS 'Khóa chính UUID';
COMMENT ON COLUMN categories.parent_id IS 'Khóa ngoại tự tham chiếu (NULL nếu là danh mục gốc)';
COMMENT ON COLUMN categories.slug IS 'Đường dẫn SEO duy nhất';

-- ----------------------------------------------------------------------------
-- 2. KHÓA HỌC (Aggregate Root & Read Model)
-- ----------------------------------------------------------------------------
CREATE TABLE courses (
    course_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    instructor_id UUID NOT NULL, -- Logical reference -> auth_db.users(id)
    category_id UUID NOT NULL REFERENCES categories(category_id) ON DELETE RESTRICT,
    title VARCHAR(255) NOT NULL,
    slug VARCHAR(280) NOT NULL UNIQUE,
    short_description VARCHAR(500),
    description TEXT,
    thumbnail_url VARCHAR(255),
    trailer_video_url VARCHAR(500),
    price NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    is_free BOOLEAN NOT NULL DEFAULT true,
    level VARCHAR(20) NOT NULL CHECK (level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'ALL_LEVELS')),
    learning_mode VARCHAR(20) NOT NULL DEFAULT 'FREE' CHECK (learning_mode IN ('FREE', 'SEQUENTIAL')),
    estimated_duration_hours INT,
    language VARCHAR(10) NOT NULL DEFAULT 'vi',
    what_you_will_learn JSONB,
    skills_gained JSONB,
    tools_used JSONB,
    prerequisites JSONB,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'PENDING_REVIEW', 'PUBLISHED', 'SUSPENDED', 'REJECTED')),
    published_at TIMESTAMPTZ,
    total_chapters INT NOT NULL DEFAULT 0,
    total_lessons INT NOT NULL DEFAULT 0,
    total_duration_seconds INT NOT NULL DEFAULT 0,
    enrolled_count INT NOT NULL DEFAULT 0,
    rating_avg NUMERIC(3, 2) NOT NULL DEFAULT 0.00,
    rating_count INT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0, -- Khóa lạc quan Optimistic Locking chống Lost Update
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ
);

COMMENT ON TABLE courses IS 'Thực thể gốc Aggregate Root & Read Model Khóa học';
COMMENT ON COLUMN courses.instructor_id IS 'Logical FK -> auth_db.users (Giảng viên sở hữu)';
COMMENT ON COLUMN courses.status IS 'Trạng thái vòng đời: DRAFT, PENDING_REVIEW, PUBLISHED, SUSPENDED, REJECTED';
COMMENT ON COLUMN courses.version IS 'Optimistic Locking version';

-- ----------------------------------------------------------------------------
-- 3. CHƯƠNG MỤC ĐỀ CƯƠNG CẤP 1
-- ----------------------------------------------------------------------------
CREATE TABLE chapters (
    chapter_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id UUID NOT NULL REFERENCES courses(course_id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    sort_order INT NOT NULL DEFAULT 1,
    total_duration_seconds INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE chapters IS 'Chương mục đề cương cấp 1';
COMMENT ON COLUMN chapters.course_id IS 'Khóa ngoại nội bộ tham chiếu courses(course_id)';

-- ----------------------------------------------------------------------------
-- 4. BÀI HỌC ĐỀ CƯƠNG CẤP 2 (Video / Reading)
-- ----------------------------------------------------------------------------
CREATE TABLE lessons (
    lesson_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    chapter_id UUID NOT NULL REFERENCES chapters(chapter_id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    lesson_type VARCHAR(20) NOT NULL CHECK (lesson_type IN ('VIDEO', 'READING')),
    sort_order INT NOT NULL DEFAULT 1,
    is_free_preview BOOLEAN NOT NULL DEFAULT false,
    video_source_type VARCHAR(20) CHECK (video_source_type IN ('MINIO', 'YOUTUBE')),
    video_url VARCHAR(500),
    video_duration_seconds INT NOT NULL DEFAULT 0,
    video_status VARCHAR(20) CHECK (video_status IN ('PENDING_UPLOAD', 'READY', 'FAILED')),
    reading_content TEXT,
    reading_estimated_minutes INT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lessons IS 'Bài học đa nguồn Video/Reading cấp 2';
COMMENT ON COLUMN lessons.chapter_id IS 'Khóa ngoại nội bộ tham chiếu chapters(chapter_id)';
COMMENT ON COLUMN lessons.is_free_preview IS 'Cờ cho phép học viên học thử không cần ghi danh';

-- ----------------------------------------------------------------------------
-- 5. TÀI LIỆU ĐÍNH KÈM (Attachments)
-- ----------------------------------------------------------------------------
CREATE TABLE attachments (
    attachment_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lesson_id UUID NOT NULL REFERENCES lessons(lesson_id) ON DELETE CASCADE,
    file_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(100),
    file_size_bytes BIGINT,
    storage_path VARCHAR(500) NOT NULL,
    sort_order INT NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE attachments IS 'Tài liệu học tập đính kèm theo bài học';
COMMENT ON COLUMN attachments.storage_path IS 'Đường dẫn định danh MinIO S3 object key';

-- ----------------------------------------------------------------------------
-- 6. CÂU HỎI THƯỜNG GẶP (FAQs)
-- ----------------------------------------------------------------------------
CREATE TABLE course_faqs (
    faq_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id UUID NOT NULL REFERENCES courses(course_id) ON DELETE CASCADE,
    question VARCHAR(500) NOT NULL,
    answer TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE course_faqs IS 'Câu hỏi thường gặp của khóa học';

-- ----------------------------------------------------------------------------
-- 7. BẢN NHÁP SONG SONG (Shadow Draft — BR-COURSE-04)
-- ----------------------------------------------------------------------------
CREATE TABLE course_drafts (
    draft_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id UUID NOT NULL REFERENCES courses(course_id) ON DELETE CASCADE,
    instructor_id UUID NOT NULL, -- Logical FK -> auth_db.users
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT_IN_PROGRESS' CHECK (status IN ('DRAFT_IN_PROGRESS', 'PENDING_UPDATE', 'APPROVED', 'REJECTED')),
    change_summary TEXT,
    content_payload JSONB NOT NULL,
    rejection_reason TEXT,
    reviewed_by UUID, -- Logical FK -> auth_db.users (Admin)
    reviewed_at TIMESTAMPTZ,
    submitted_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE course_drafts IS 'Bản nháp song song Shadow Draft & Atomic Swap (BR-COURSE-04)';
COMMENT ON COLUMN course_drafts.content_payload IS 'Snapshot toàn bộ đề cương sửa đổi mới định dạng JSONB';

-- ----------------------------------------------------------------------------
-- 8. TRANSACTIONAL OUTBOX (ADR-002)
-- ----------------------------------------------------------------------------
CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(50) NOT NULL DEFAULT 'COURSE',
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ
);

COMMENT ON TABLE outbox_events IS 'Transactional Outbox Pattern xuất bản Domain Events (ADR-002)';

-- ----------------------------------------------------------------------------
-- 9. IDEMPOTENT CONSUMER (ADR-001)
-- ----------------------------------------------------------------------------
CREATE TABLE consumed_events (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    producer VARCHAR(50) NOT NULL,
    consumed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE consumed_events IS 'Idempotent Consumer Pattern chống xử lý trùng lặp (ADR-001)';

-- ============================================================================
-- CHIẾN LƯỢC CHỈ MỤC TỐI ƯU (INDEXING STRATEGY)
-- ============================================================================

-- 1. Chỉ mục Khám phá & Lọc Đa tiêu chí (Composite Filtering Index)
CREATE INDEX idx_courses_explore_filter 
ON courses (category_id, status, level, is_free, price) 
WHERE deleted_at IS NULL;

-- 2. Chỉ mục Tìm kiếm Toàn văn / Trigram (Full-Text Search Index)
CREATE INDEX idx_courses_search_trgm 
ON courses USING gin (title gin_trgm_ops, short_description gin_trgm_ops) 
WHERE status = 'PUBLISHED' AND deleted_at IS NULL;

-- 3. Chỉ mục Đề cương Phân cấp & Sắp xếp (Curriculum Hierarchy Indexes)
CREATE INDEX idx_chapters_course_sort ON chapters (course_id, sort_order);
CREATE INDEX idx_lessons_chapter_sort ON lessons (chapter_id, sort_order);
CREATE INDEX idx_attachments_lesson_sort ON attachments (lesson_id, sort_order);

-- 4. Chỉ mục Cục bộ Bài học Học thử (Partial Index for Free Preview)
CREATE INDEX idx_lessons_free_preview 
ON lessons (lesson_id, chapter_id) 
WHERE is_free_preview = true;

-- 5. Chỉ mục Giảng viên & Thao tác Quản trị (Instructor Ownership Index)
CREATE INDEX idx_courses_instructor_status 
ON courses (instructor_id, status) 
WHERE deleted_at IS NULL;

-- 6. Chỉ mục Duy nhất cho Active Shadow Draft (BR-COURSE-04)
CREATE UNIQUE INDEX uq_course_active_draft 
ON course_drafts (course_id) 
WHERE status IN ('DRAFT_IN_PROGRESS', 'PENDING_UPDATE', 'REJECTED');

-- 7. Chỉ mục Tìm kiếm Bản nháp Giảng viên & Admin Moderation
CREATE INDEX idx_course_drafts_lookup 
ON course_drafts (course_id, status, instructor_id);

-- 8. Chỉ mục Dọn dẹp Bản nháp Hết hạn (Expired Draft Cleanup Index)
CREATE INDEX idx_course_drafts_expired 
ON course_drafts (expires_at) 
WHERE status = 'REJECTED';

-- 9. Chỉ mục Quét Bản ghi Outbox (Transactional Outbox Poller Index)
CREATE INDEX idx_outbox_status_created 
ON outbox_events (status, created_at) 
WHERE status IN ('PENDING', 'PROCESSING');
