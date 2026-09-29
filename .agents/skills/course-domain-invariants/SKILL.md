---
name: course-domain-invariants
description: Guards and enforces core course business invariants (Shadow Draft lifecycle BR-COURSE-04, review submission BR-COURSE-01, freezing edits BR-COURSE-02, MinIO Pre-signed video TTL, optimistic locking).
license: MIT
---

# Course Domain Invariants — Kỹ Năng Bảo Vệ Bất Biến Nghiệp Vụ Khóa Học

> Chuyên gia kiểm soát tính toàn vẹn nghiệp vụ cho `course-service`, loại bỏ triệt để tình trạng AI suy đoán sai quy tắc kinh doanh hoặc tạo ra logic mâu thuẫn với thiết kế hệ thống.

---

## 1. Trụ Cột Quy Tắc Nghiệp Vụ Bất Biến Khóa Học

### 1.1. Điều Kiện Nộp Duyệt Khóa Học Mới (`BR-COURSE-01`)
- Khóa học chỉ được chuyển trạng thái từ `DRAFT` sang `PENDING_REVIEW` khi thỏa mãn đồng thời:
  1. Có tối thiểu **01 Section (Chương mục)**.
  2. Có tối thiểu **01 Lesson (Bài học)** có nội dung hợp lệ (Video URL/Key hoặc Markdown Reading text).
  3. Đầy đủ siêu dữ liệu: Tiêu đề (`title`), Mô tả (`description`), Danh mục (`categoryId`).
- Nếu vi phạm $\rightarrow$ Ném `BusinessRuleViolationException("BR-COURSE-01", "Khóa học phải có ít nhất 1 chương và 1 bài học hợp lệ trước khi gửi duyệt")`.

### 1.2. Đóng Băng Chỉnh Sửa Khi Chờ Duyệt (`BR-COURSE-02`)
- Khi khóa học ở trạng thái `PENDING_REVIEW` hoặc bản nháp ở trạng thái `PENDING_UPDATE_REVIEW`, toàn bộ thao tác sửa đổi đề cương, thay video, xóa bài học của Giảng viên bị **khóa hoàn toàn (Read-Only)**.

### 1.3. Ranh Giới Khóa Học Công Khai (`BR-COURSE-03`)
- Chỉ các khóa học có trạng thái `PUBLISHED` mới xuất hiện trên danh mục tìm kiếm công khai cho Học viên và cho phép ghi danh.
- Khóa học ở trạng thái `DRAFT`, `PENDING_REVIEW`, hoặc `SUSPENDED` phải bị ẩn khỏi API công khai của học viên/khách vãng lai.

### 1.4. Cơ Chế Shadow Draft — Duyệt Cập Nhật Khóa Học Đã Xuất Bản (`BR-COURSE-04`)
- Khi khóa học đã `PUBLISHED`, Giảng viên muốn sửa đổi nội dung:
  1. **Không sửa trực tiếp trên bản live:** Mọi chỉnh sửa được ghi nhận vào bản nháp song song `CourseDraft` với trạng thái `PENDING_UPDATE_REVIEW`.
  2. **Tính liên tục:** Khóa học `PUBLISHED` gốc vẫn phục vụ học viên đang học bình thường mà không bị gián đoạn.
  3. **Phê duyệt (Admin Approve):** Thực hiện **Atomic Swap** ghi đè các thay đổi từ `CourseDraft` vào bản `PUBLISHED` đang chạy, đồng thời tạo Outbox event `lms.course.course.updated` (kèm danh sách delta lesson IDs bị sửa/thêm).
  4. **Từ chối (Admin Reject):** Bản `PUBLISHED` giữ nguyên; bản `CourseDraft` **không bị xóa** mà chuyển sang `REJECTED` (lưu lý do từ chối của Admin) để Giảng viên sửa lại và nộp tiếp. Bản nháp này chỉ bị dọn dẹp nếu quá 30 ngày không nộp lại.

### 1.5. Bảo Mật Học Liệu Video VOD MinIO
- Tuyệt đối không trả về URL trực tiếp tới MinIO bucket. Bắt buộc tạo **Pre-signed URL có thời hạn ngắn (Dynamic TTL từ 15 - 30 phút)** thông qua S3 Client và chỉ cấp khi có request hợp lệ.

---

## 2. Checklist Kiểm Tra Bất Biến Nghiệp Vụ Trước Khi Nghiệm Thu
- [ ] Logic có tôn trọng cỗ máy trạng thái `CourseStatus` (`DRAFT`, `PENDING_REVIEW`, `PUBLISHED`, `SUSPENDED`) không?
- [ ] Khóa học có bị đóng băng chỉnh sửa khi đang trong trạng thái chờ duyệt không?
- [ ] Chỉnh sửa trên khóa học đã xuất bản có được ghi nhận vào `CourseDraft` (Shadow Draft) không?
- [ ] Phê duyệt cập nhật có thực hiện Atomic Swap và xuất bản event `lms.course.course.updated` không?
- [ ] Video URL trả về có phải là MinIO Pre-signed URL với TTL có hạn không?
