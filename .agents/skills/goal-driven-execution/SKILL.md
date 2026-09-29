---
name: goal-driven-execution
description: Transforms implementation tasks into verifiable goals with explicit success criteria and iterative verification loops. Trigger for multi-step implementations, test-first development, and regression verification.
license: MIT
---

# Goal-Driven Execution — Kỹ Năng Thực Thi Hướng Mục Tiêu & Vòng Lặp Kiểm Chứng

> Trụ cột số 4 trong bộ nguyên tắc Andrej Karpathy: **"Xác lập tiêu chuẩn thành công. Lặp vòng kiểm thử cho tới khi được chứng minh."**

---

## 1. Mục Đích & Vai Trò (Purpose & Role)

Kỹ năng này giải quyết căn bệnh "tuyên bố xong nhưng chạy thì lỗi" của AI. Thay vì đưa ra những đoạn mã nguồn chưa từng được chạy thử và khẳng định suông là "đã hoàn thành xuất sắc", `goal-driven-execution` yêu cầu:
1. Mọi tác vụ phải được chuyển thành mục tiêu có **tiêu chí kiểm chứng rõ ràng (Verifiable Success Criteria)**.
2. AI tự thiết lập vòng lặp: Viết test $\rightarrow$ Chạy test kiểm chứng thất bại $\rightarrow$ Viết code tối giản $\rightarrow$ Chạy test đạt màu xanh.
3. Không bao giờ tuyên bố hoàn tất nếu thiếu bằng chứng kiểm thử thực tế từ lệnh chạy Maven.

---

## 2. Quy Tắc Chuyển Đổi Nhiệm Vụ (Task Transformation)

Biến các yêu cầu mệnh lệnh mơ hồ thành mục tiêu có thể kiểm chứng được:

| Thay vì yêu cầu chung chung... | Hãy chuyển thành mục tiêu có kiểm chứng... |
| :--- | :--- |
| "Thêm validate cho tiêu đề khóa học" | "Viết unit test cho tiêu đề rỗng hoặc quá dài ném `BusinessRuleViolationException` (HTTP 422); viết validation và chạy `mvn test` đạt 100% pass." |
| "Sửa bug Shadow Draft swap" | "Viết test kiểm chứng khi Admin approve thì dữ liệu từ `CourseDraft` được swap nguyên tử sang `Course`; chạy test kiểm chứng." |
| "Refactor lại tầng truy vấn bài học" | "Chạy `mvn test` trước khi sửa $\rightarrow$ Tiến hành refactor $\rightarrow$ Chạy lại `mvn test` để đảm bảo 100% test suite vẫn xanh." |

---

## 3. Quy Trình Thực Thi Đa Bước (Step-by-Step Execution Loop)

Với các nhiệm vụ phức tạp nhiều bước, AI bắt buộc phải lập kế hoạch theo mẫu:

```text
1. [Bước 1: Hành động] ──► Kiểm chứng: [Lệnh thực thi / Assertion cụ thể]
2. [Bước 2: Hành động] ──► Kiểm chứng: [Lệnh thực thi / Assertion cụ thể]
3. [Bước 3: Hành động] ──► Kiểm chứng: [Lệnh thực thi / Assertion cụ thể]
```

### Vòng Lặp Tự Động Hội Tụ:
1. **Xác định Tiêu chí Thành công:** Test case nào chứng minh code chạy đúng?
2. **Chạy lệnh kiểm tra ban đầu:** Chứng minh test fail (hoặc tái hiện được bug).
3. **Viết lượng code tối thiểu để pass:** Triệt tiêu over-engineering.
4. **Chạy lại kiểm chứng:** Chạy `mvn test` hoặc lệnh cụ thể.
5. **Đưa ra bằng chứng:** Trích dẫn output lệnh chạy thành công.

---

## 4. Tiêu Chuẩn "Định Nghĩa Hoàn Thành" (Definition of Done)
- [ ] Có lệnh kiểm chứng cụ thể (`mvn test`, MockMvc test runner, hoặc curl test).
- [ ] Lệnh kiểm chứng đã được thực thi và trả về kết quả thành công (Exit code 0, Green tests).
- [ ] Phản hồi gửi tới người dùng có đính kèm trích dẫn output kiểm chứng thực tế.
