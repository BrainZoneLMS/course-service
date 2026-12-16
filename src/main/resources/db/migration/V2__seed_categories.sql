-- ============================================================================
-- COURSE & CONTENT SERVICE (DES-SRV-02) — course_db
-- Flyway Migration: V2__seed_categories.sql
-- MỤC ĐÍCH: Nạp cây danh mục khóa học chuẩn 2 cấp (8 danh mục gốc + 10 danh mục con)
-- tương thích với bộ icon Google Material Symbols trên Web và dữ liệu AI Recommender.
-- ============================================================================

-- 1. 8 Danh mục gốc (parent_id = NULL)
INSERT INTO categories (category_id, parent_id, name, slug, description, icon_url, sort_order, is_active)
VALUES
    ('b0000000-0000-0000-0000-000000000001', NULL, 'Backend Engineering', 'backend-engineering',
     'Phát triển hệ thống máy chủ, RESTful API, Microservices và xử lý bất đồng bộ.', 'dns', 1, true),
    ('b0000000-0000-0000-0000-000000000002', NULL, 'Frontend Development', 'frontend-development',
     'Xây dựng giao diện web hiện đại với React, TypeScript, Tailwind CSS và tối ưu trải nghiệm.', 'web', 2, true),
    ('b0000000-0000-0000-0000-000000000003', NULL, 'Cơ sở dữ liệu', 'co-so-du-lieu',
     'Thiết kế lược đồ quan hệ, tối ưu truy vấn SQL, Indexing, Redis và lưu trữ phân tán.', 'storage', 3, true),
    ('b0000000-0000-0000-0000-000000000004', NULL, 'Trí tuệ nhân tạo', 'tri-tue-nhan-tao',
     'Học máy, khoa học dữ liệu, xử lý ngôn ngữ tự nhiên và hệ thống gợi ý thông minh.', 'psychology', 4, true),
    ('b0000000-0000-0000-0000-000000000005', NULL, 'DevOps & Hạ tầng', 'devops-ha-tang',
     'Container hóa Docker, Kubernetes, CI/CD, giám sát hệ thống và vận hành đám mây.', 'cloud_sync', 5, true),
    ('b0000000-0000-0000-0000-000000000006', NULL, 'Kiến trúc Phần mềm', 'kien-truc-phan-mem',
     'Thiết kế hướng miền (DDD), Clean Architecture, Design Patterns và hệ thống phân tán.', 'architecture', 6, true),
    ('b0000000-0000-0000-0000-000000000007', NULL, 'Lập trình Di động', 'lap-trinh-di-dong',
     'Phát triển ứng dụng đa nền tảng iOS/Android với React Native, Expo và tối ưu hiệu năng.', 'smartphone', 7, true),
    ('b0000000-0000-0000-0000-000000000008', NULL, 'An toàn thông tin & Kiểm thử', 'an-toan-thong-tin-kiem-thu',
     'Bảo mật ứng dụng web, xác thực JWT/OAuth2, kiểm thử tự động và đảm bảo chất lượng.', 'security', 8, true)
ON CONFLICT (slug) DO NOTHING;

-- 2. 10 Danh mục con (cấp 2, tra cứu parent_id theo slug để an toàn kể cả khi slug gốc đã tồn tại trước đó)
INSERT INTO categories (category_id, parent_id, name, slug, description, icon_url, sort_order, is_active)
VALUES
    ('b0000000-0000-0000-0000-000000000101',
     (SELECT category_id FROM categories WHERE slug = 'backend-engineering'),
     'Java & Spring Boot', 'java-spring-boot',
     'Java 21+, Spring Boot, Spring Cloud Gateway, JPA/Hibernate và Flyway.', 'code', 1, true),
    ('b0000000-0000-0000-0000-000000000102',
     (SELECT category_id FROM categories WHERE slug = 'backend-engineering'),
     'Node.js & Microservices', 'nodejs-microservices',
     'Kiến trúc hướng sự kiện với RabbitMQ, Outbox Pattern và API hiệu năng cao.', 'hub', 2, true),

    ('b0000000-0000-0000-0000-000000000201',
     (SELECT category_id FROM categories WHERE slug = 'frontend-development'),
     'React & TypeScript', 'react-typescript',
     'React 19, Vite, quản lý trạng thái, định tuyến và tích hợp API bảo mật.', 'javascript', 1, true),
    ('b0000000-0000-0000-0000-000000000202',
     (SELECT category_id FROM categories WHERE slug = 'frontend-development'),
     'UI/UX & Tailwind CSS', 'ui-ux-tailwind',
     'Hệ thống thiết kế giao diện, responsive layout và trải nghiệm người dùng hiện đại.', 'palette', 2, true),

    ('b0000000-0000-0000-0000-000000000301',
     (SELECT category_id FROM categories WHERE slug = 'co-so-du-lieu'),
     'PostgreSQL & SQL Tuning', 'postgresql-sql-tuning',
     'Chuẩn hóa dữ liệu, B-Tree/GIN Index, Transaction và Optimistic Locking.', 'database', 1, true),
    ('b0000000-0000-0000-0000-000000000302',
     (SELECT category_id FROM categories WHERE slug = 'co-so-du-lieu'),
     'Redis & NoSQL', 'redis-nosql',
     'Caching chiến lược, Distributed Lock, Rate Limiting và cơ sở dữ liệu phi quan hệ.', 'bolt', 2, true),

    ('b0000000-0000-0000-0000-000000000401',
     (SELECT category_id FROM categories WHERE slug = 'tri-tue-nhan-tao'),
     'Machine Learning & Python', 'machine-learning-python',
     'Python, NumPy, Scikit-learn, đánh giá mô hình và pipeline học máy thực chiến.', 'neurology', 1, true),
    ('b0000000-0000-0000-0000-000000000402',
     (SELECT category_id FROM categories WHERE slug = 'tri-tue-nhan-tao'),
     'LLM & Hệ thống Gợi ý', 'llm-he-thong-goi-y',
     'TF-IDF, Collaborative Filtering, Hybrid Recommender và tích hợp mô hình AI.', 'smart_toy', 2, true),

    ('b0000000-0000-0000-0000-000000000501',
     (SELECT category_id FROM categories WHERE slug = 'devops-ha-tang'),
     'Docker & Kubernetes', 'docker-kubernetes',
     'Docker Compose nhiều tầng mạng, bảo mật container và điều phối dịch vụ.', 'deployed_code', 1, true),
    ('b0000000-0000-0000-0000-000000000502',
     (SELECT category_id FROM categories WHERE slug = 'devops-ha-tang'),
     'CI/CD & Cloud', 'ci-cd-cloud',
     'Tự động hóa kiểm thử, đóng gói, triển khai và Object Storage MinIO/S3.', 'cloud', 2, true)
ON CONFLICT (slug) DO NOTHING;
