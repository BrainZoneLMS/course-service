package vn.edu.lms.course.dto.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Payload cập nhật thông tin danh mục dành cho Quản trị viên (ROLE_ADMIN).
 */
public record CategoryUpdateRequest(
        @NotBlank(message = "Tên danh mục không được để trống")
        @Size(max = 100, message = "Tên danh mục không được vượt quá 100 ký tự")
        String name,

        UUID parentId,

        @Size(max = 500, message = "Mô tả không được vượt quá 500 ký tự")
        String description,

        @Size(max = 255, message = "Đường dẫn biểu tượng không được vượt quá 255 ký tự")
        String iconUrl,

        Integer sortOrder,

        Boolean isActive
) {}
