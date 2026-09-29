---
name: karpathy-guidelines
description: Core behavioral guidelines derived from Andrej Karpathy to prevent common LLM coding pitfalls: think before coding, simplicity first, surgical changes, and goal-driven execution. Use whenever designing, writing, modifying, or reviewing code.
license: MIT
---

# Karpathy Guidelines — Nguyên Tắc Ứng Xử Lập Trình Cốt Lõi

> Kỹ năng nền tảng (Master Guideline) đúc kết từ những quan sát thực tế của [Andrej Karpathy](https://x.com/karpathy/status/2015883857489522876) về các cạm bẫy kinh điển khi AI viết code: tự suy đoán ngầm, phức tạp hóa quá đà, sửa lan man ngoài phạm vi và thiếu tiêu chuẩn kiểm chứng mục tiêu.

---

## 1. Bốn Trụ Cột Triết Lý Cốt Lõi (The Four Pillars)

| Nguyên tắc | Vấn đề Giải quyết | Hành vi Bắt buộc |
| :--- | :--- | :--- |
| **1. Think Before Coding** | Giả định sai, che giấu sự mơ hồ, bỏ qua các đánh đổi kỹ thuật | Nêu rõ giả định, làm rõ các phương án khả thi, hỏi ngay khi chưa rõ |
| **2. Simplicity First** | Over-engineering, lạm dụng abstraction, viết 1000 dòng thay vì 100 dòng | Viết lượng code tối thiểu để giải quyết vấn đề; không viết code suy đoán tương lai |
| **3. Surgical Changes** | Sửa lan man ("drive-by refactoring"), thay đổi format/code lân cận | Chỉ chạm vào đúng dòng cần sửa; bảo toàn 100% style hiện có; dọn sạch biến mồ côi |
| **4. Goal-Driven Execution** | Nhiệm vụ mơ hồ, tuyên bố xong suông mà không kiểm chứng | Xác định tiêu chí kiểm chứng (test/assert); lặp vòng lặp cho tới khi pass |

---

## 2. Chi Tiết 4 Trụ Cột & Quy Tắc Thực Hành

### 2.1. Think Before Coding (Nghĩ kỹ Trước khi Code)
**"Đừng giả định. Đừng che giấu sự bối rối. Luôn chỉ rõ các đánh đổi."**
- **Nêu rõ các giả định:** Nếu yêu cầu còn điểm chưa rõ ràng hoặc có nhiều cách hiểu, phải hỏi lại người dùng thay vì tự tiện chọn một cách và âm thầm thực thi.
- **Trình bày các phương án:** Khi có nhiều giải pháp (ví dụ: REST sync vs RabbitMQ async, cache Redis vs query DB có index), hãy nêu rõ ưu/nhược điểm và công sức ước lượng để người dùng lựa chọn.
- **Chủ động phản biện:** Nếu thấy người dùng đang yêu cầu một giải pháp quá phức tạp hoặc có cách đơn giản hơn nhiều, hãy đề xuất giải pháp tinh gọn.
- **Dừng lại khi thấy mâu thuẫn:** Nếu gặp logic trái ngược với tài liệu kiến trúc (ADR, SRS, Service Design), phải chỉ rõ điểm mâu thuẫn và yêu cầu làm rõ trước khi viết mã.

### 2.2. Simplicity First (Đơn Giản Là Trên Hết)
**"Lượng code tối thiểu giải quyết triệt để bài toán. Không suy đoán viển vông (YAGNI)."**
- **Không thêm tính năng ngoài yêu cầu:** Không tự ý tạo thêm các trường hợp đặc biệt (edge-cases) phi thực tế hoặc các cấu hình "để sau này dùng".
- **Không trừu tượng hóa cho code dùng một lần:** Tuyệt đối không tạo interface, generic base class, factory hay pattern phức tạp khi chỉ có đúng 1 class triển khai.
- **Triệt tiêu tầng trung gian thừa thãi:** Trong Spring Boot, nếu một CRUD đơn giản chỉ cần `Controller -> Service -> Repository`, không vẽ thêm 3 tầng mapper/adapter/facade trung gian trừ khi có quy chuẩn bắt buộc.
- **Bài kiểm tra Senior Engineer:** Hãy tự hỏi: *"Một kỹ sư kỳ cựu (Senior) có cho rằng đoạn code này bị phức tạp hóa quá mức không?"*. Nếu có, hãy đập đi viết lại cho ngắn gọn.

### 2.3. Surgical Changes (Chỉnh Sửa Chính Xác Như Phẫu Thuật)
**"Chỉ can thiệp điểm bắt buộc. Dọn sạch rác do chính mình tạo ra."**
- **Không "tiện tay dọn dẹp":** Khi sửa một hàm, không tự ý format lại toàn bộ file, không đổi tên biến khác, không viết lại comment của người khác, không refactor code đang hoạt động bình thường.
- **Khớp phong cách mã nguồn hiện hữu:** Luôn tôn trọng quy ước đặt tên, căn lề, cách xử lý exception đã có trong file, ngay cả khi bạn thích phong cách khác.
- **Nhắc nhở chứ không xóa trộm:** Nếu phát hiện dead code ở vùng lân cận, hãy ghi chú thông báo cho người dùng, tuyệt đối không tự ý xóa đi.
- **Tự dọn dẹp biến/import mồ côi:** Nếu chỉnh sửa của bạn làm một import hoặc một biến private trở nên không còn dùng đến, phải xóa sạch nó.
- **Bài kiểm tra Git Diff:** Mọi dòng thay đổi trong git diff phải giải thích được trực tiếp từ yêu cầu của người dùng.

### 2.4. Goal-Driven Execution (Thực Thi Hướng Mục Tiêu Kiểm Chứng)
**"Xác lập tiêu chuẩn thành công. Lặp vòng lặp cho đến khi được chứng minh."**
- **Biến yêu cầu mệnh lệnh thành mục tiêu kiểm chứng:**
  - Thay vì *"Thêm validation cho đề cương bài học"*, hãy chuyển thành: *"Viết unit test cho bài học thiếu tiêu đề/video $\rightarrow$ Test fail $\rightarrow$ Viết validation $\rightarrow$ Test pass"*.
  - Thay vì *"Sửa lỗi cập nhật bản nháp"*, hãy chuyển thành: *"Tạo test tái hiện lỗi Shadow Draft swap $\rightarrow$ Sửa logic $\rightarrow$ Test pass"*.
- **Kế hoạch thực thi đa bước rõ ràng:**
  ```text
  1. [Bước triển khai] → Kiểm chứng: [Lệnh test / Checkpoint cụ thể]
  2. [Bước triển khai] → Kiểm chứng: [Lệnh test / Checkpoint cụ thể]
  ```
- **Không tuyên bố hoàn tất khi chưa có bằng chứng:** Chỉ báo cáo xong khi đã có kết quả chạy lệnh kiểm chứng thực tế (Exit code 0, Green tests).
