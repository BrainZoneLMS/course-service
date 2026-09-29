---
name: rabbitmq-event-driven
description: Specialized in RabbitMQ event-driven messaging, standard event naming (lms.course.course.*), message envelopes, Transactional Outbox pattern, and idempotent consumption for Course Service.
license: MIT
---

# RabbitMQ Event-Driven — Kỹ Năng Thiết Kế & Lập Trình Sự Kiện RabbitMQ (Course Service)

> Chuyên gia truyền thông bất đồng bộ và nhất quán dữ liệu phân tán (Eventual Consistency) qua **RabbitMQ 3.12+** cho `course-service`.

---

## 1. Quy Ước Đặt Tên Event & Routing Key Chuẩn Hóa

Cấu trúc Routing Key chuẩn:
$$\mathbf{lms.\langle domain \rangle.\langle entity \rangle.\langle action \rangle}$$

### Danh mục Sự kiện Chính Do Course Service Phát Sinh:
| Routing Key | Tên Sự Kiện | Thời Điểm Kích Hoạt | Mục Đích |
| :--- | :--- | :--- | :--- |
| `lms.course.course.published` | `COURSE_PUBLISHED` | Admin duyệt khóa học mới từ `PENDING_REVIEW` sang `PUBLISHED` | Đồng bộ danh mục tìm kiếm, thông báo cho học viên quan tâm |
| `lms.course.course.updated` | `COURSE_UPDATED` | Admin phê duyệt cập nhật Shadow Draft sang bản live | Cập nhật lại cây đề cương ở Enrollment Service, thông báo bài học mới |
| `lms.course.course.suspended` | `COURSE_SUSPENDED` | Khóa học bị tạm ngưng hoặc ẩn | Đóng ghi danh mới |

---

## 2. Cấu Trúc Message Envelope Chuẩn (Event Envelope)

Mọi payload sự kiện phải tuân theo nguyên tắc **Event-Carried State Transfer (ECST)**:

```json
{
  "eventId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "eventType": "COURSE_PUBLISHED",
  "routingKey": "lms.course.course.published",
  "aggregateId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "timestamp": "2026-09-30T04:00:00Z",
  "version": "1.0",
  "producer": "course-service",
  "payload": {
    "courseId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "title": "Lập trình Microservices với Java 21",
    "instructorId": "a1b2c3d4-e5f6-7890-1234-56789abcdef0",
    "categoryId": "c1d2e3f4-a5b6-7890-1234-56789abcdef1",
    "totalLessons": 24,
    "deltaLessonIds": []
  }
}
```

---

## 3. Transactional Outbox Pattern — Chống Mất Sự Kiện

1. **Tuyệt đối không gọi `rabbitTemplate.convertAndSend()` trực tiếp bên trong `@Transactional` của business logic:**
   - Nếu commit DB thành công nhưng RabbitMQ bị ngắt kết nối $\rightarrow$ Mất sự kiện vĩnh viễn.
   - Nếu RabbitMQ gửi thành công nhưng DB commit thất bại $\rightarrow$ Tạo ra "Ghost Message" sai lệch dữ liệu toàn hệ thống.
2. **Quy trình chuẩn qua Outbox:**
   - Trong cùng transaction cập nhật trạng thái Course $\rightarrow$ Ghi một bản ghi vào bảng `outbox_events` (status = `PENDING`).
   - Một background worker (hoặc scheduled job / CDC) đọc các sự kiện `PENDING`, gửi lên RabbitMQ Topic Exchange `lms.events`, và đánh dấu `PUBLISHED`.
3. **Bảng `consumed_events`:**
   - Dùng để kiểm tra `eventId` khi nhận sự kiện từ service khác, đảm bảo Idempotent Consumer (chống xử lý 2 lần).
