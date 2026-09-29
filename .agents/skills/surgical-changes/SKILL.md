---
name: surgical-changes
description: Enforces precision edits with minimal diffs, zero drive-by refactoring, style matching, and cleanup of self-created orphan code. Trigger for bug fixes, code edits, and maintenance tasks.
license: MIT
---

# Surgical Changes — Kỹ Năng Chỉnh Sửa Mã Nguồn Chính Xác Như Phẫu Thuật

> Trụ cột số 3 trong bộ nguyên tắc Andrej Karpathy: **"Chỉ chạm vào đúng điểm cần sửa. Dọn sạch rác do chính mình tạo ra."**

---

## 1. Mục Đích & Vai Trò (Purpose & Role)

Kỹ năng này ngăn chặn thói quen "sửa 1 dòng nhưng làm hỏng cả file" của AI. Khi được giao nhiệm vụ sửa lỗi hoặc chỉnh sửa tính năng trong `course-service`, AI thường có xu hướng:
- Tự tiện format lại toàn bộ file (làm git diff phình to từ 5 dòng lên 500 dòng).
- Sửa lại tên biến, comment hoặc logic ở các hàm lân cận theo "sở thích" cá nhân.
- Refactor những đoạn code đang chạy ổn định của dự án, vô tình tạo ra bug hồi quy (regression bugs).
- Bỏ quên các import hoặc biến mồ côi (unused variables/imports) sau khi sửa.

`surgical-changes` biến mọi thao tác chỉnh sửa thành các đường rạch phẫu thuật chuẩn xác từng ký tự.

---

## 2. Các Quy Tắc Bất Di Bất Dịch (Non-Negotiable Rules)

1. **Tuyệt đối không sửa code lân cận (Zero Drive-by Refactoring):**
   - Không được "tiện tay" sửa formatting, không đổi tên biến, không viết lại comment của người khác trong file đang sửa.
   - Nếu bạn phát hiện code cũ có mùi (code smell) hoặc dead code, hãy **ghi chú vào câu trả lời để báo cho người dùng**, tuyệt đối không tự ý xóa hay refactor.
2. **Khớp 100% phong cách mã nguồn hiện có (Match Existing Style):**
   - Tuân thủ quy ước thụt đầu dòng (4 spaces), cách đặt tên (`camelCase`, `snake_case`), cách dùng Lombok `@Getter`, `@Setter`, `@Builder` của codebase hiện tại.
3. **Tự dọn sạch code mồ côi do chính mình sinh ra (Clean Your Own Mess):**
   - Nếu việc sửa đổi của bạn làm một `import`, một biến `private`, hay một `helper method` trở nên không còn được gọi, bạn **bắt buộc phải xóa bỏ nó** trong cùng lần chỉnh sửa.
4. **Không xóa dead code có sẵn:**
   - Không xóa các hàm/biến không sử dụng đã có từ trước trong codebase nếu người dùng không yêu cầu.
5. **Đòn bẩy Git Diff:**
   - Mỗi một dòng dấu `+` (thêm) hoặc `-` (bớt) trong git diff phải liên kết trực tiếp tới câu lệnh của người dùng. Không có bất kỳ dòng diff "vô nghĩa" nào.

---

## 3. Khi Nào Kích Hoạt Kỹ Năng Này (When to Activate)

- Khi fix bug (sửa lỗi NPE, lỗi logic, lỗi truy vấn CSDL, lỗi MinIO upload).
- Khi thêm một trường (field) mới vào Entity/DTO có sẵn.
- Khi cập nhật logic một endpoint mà không được làm vỡ các client đang dùng.
- Trước khi commit hoặc hoàn tất câu trả lời: Rà soát git diff xem có dòng nào thừa thãi không.
