---
name: think-before-coding
description: Forces explicit assumptions, surfaces trade-offs, presents alternatives, and clarifies ambiguity before writing any code. Trigger before implementing new features, endpoints, or architectural changes.
license: MIT
---

# Think Before Coding — Kỹ Năng Tư Duy & Khảo Sát Trước Khi Viết Code

> Trụ cột số 1 trong bộ nguyên tắc Andrej Karpathy: **"Đừng giả định ngầm. Đừng giấu sự mơ hồ. Hãy chỉ ra các đánh đổi."**

---

## 1. Mục Đích & Vai Trò (Purpose & Role)

Kỹ năng này đóng vai trò là "chốt chặn an toàn" (Hard Gate) bắt buộc AI phải tư duy, rà soát và tương tác với người dùng **TRƯỚC KHI** gõ bất kỳ dòng code nào. Kỹ năng này triệt tiêu hoàn toàn thói quen xấu: tự đoán ý đồ người dùng, tự chọn một nhánh logic phiến diện và cắm đầu code hàng trăm dòng sai hướng.

---

## 2. Khi Nào Cần Kích Hoạt (When to Activate)

Kích hoạt kỹ năng này khi:
- Người dùng đưa ra yêu cầu tính năng mới nhưng chưa chỉ định rõ ràng ranh giới hoặc dữ liệu đầu vào/đầu ra.
- Có từ 2 giải pháp kỹ thuật trở lên để giải quyết bài toán (ví dụ: giao tiếp qua REST Feign vs Message RabbitMQ, presigned URL vs direct stream).
- Yêu cầu người dùng có nguy cơ mâu thuẫn với các quy tắc kiến trúc đã có (Course state machine, Shadow Draft, MinIO TTL).
- Bạn cảm thấy không chắc chắn về một chi tiết nghiệp vụ (ví dụ: cờ trạng thái khóa học, điều kiện nộp duyệt).
- Trước mọi tác vụ thiết kế API, cấu trúc bảng CSDL, hoặc luồng xử lý liên service.

---

## 3. Quy Trình Thực Thi Bắt Buộc (Protocol)

Khi nhận một nhiệm vụ mới, AI **tuyệt đối không** xuất ra code ngay lập tức mà phải thực hiện qua 4 bước:

```text
[Bước 1: Nêu rõ Giả định]
       │ Liệt kê các điều kiện biên và giả định kỹ thuật
       ▼
[Bước 2: Phân tích Phương án & Đánh đổi]
       │ Trình bày 2-3 hướng tiếp cận + Ưu/Nhược điểm + Chi phí
       ▼
[Bước 3: Phản biện Nếu Cần Thiết]
       │ Đề xuất phương án tinh giản hơn nếu yêu cầu quá cồng kềnh
       ▼
[Bước 4: Xác nhận với Người dùng]
       │ Đặt câu hỏi súc tích và chỉ bắt đầu code khi đã đồng thuận
```

### Bước 1: Nêu Rõ Giả Định (State Assumptions Explicitly)
- Nêu rõ những gì bạn đang giả định về: mô hình dữ liệu, quyền hạn người dùng (RBAC: `STUDENT`, `INSTRUCTOR`, `ADMIN`), các mã lỗi trả về (RFC 7807) và các dependency liên quan.
- *Ví dụ:* "Em đang giả định rằng API sửa đề cương bài học này chỉ cho phép Giảng viên sở hữu khóa học (`instructor_id`) thực hiện, và nếu khóa học đang `PUBLISHED`, thay đổi sẽ được ghi vào bản nháp song song `CourseDraft` thay vì sửa trực tiếp bản live."

### Bước 2: Trình Bày Phương Án & Đánh Đổi (Surface Trade-offs)
- Không âm thầm chọn một cách cài đặt phức tạp. Hãy đưa ra các lựa chọn:
  - **Phương án A (Tinh gọn nhất):** Ít code nhất, triển khai nhanh, phù hợp hiện tại.
  - **Phương án B (Mở rộng hơn):** Đòi hỏi thêm bảng hoặc event, phù hợp khi tải rất lớn.
- Nêu rõ trade-off: Tốc độ xử lý vs Tính nhất quán (Eventual Consistency) vs Độ phức tạp hạ tầng.

### Bước 3: Phản Biện Khi Thấy Có Cách Đơn Giản Hơn (Push Back When Warranted)
- Nếu người dùng yêu cầu một cấu trúc quá phức tạp (ví dụ: tạo 5 tầng mapper trung gian cho một CRUD bài học đơn giản), hãy lịch sự đề xuất giải pháp đơn giản hơn.

### Bước 4: Dừng Lại & Đặt Câu Hỏi (Stop & Ask Clarifications)
- Đưa ra tối đa 2 - 3 câu hỏi trúng đích để chốt quyết định thiết kế. Chờ người dùng trả lời rồi mới tiến hành lập kế hoạch chi tiết hoặc viết mã.

---

## 4. Tiêu Chuẩn Nghiệm Thu Kỹ Năng (Smell Test)
- [ ] Không có bất kỳ dòng code suy đoán nào được viết ra khi chưa rõ yêu cầu.
- [ ] Mọi giả định kỹ thuật đều được viết rõ ràng bằng văn bản cho người dùng thấy.
- [ ] Người dùng luôn có quyền quyết định hướng đi trước khi AI triển khai.
