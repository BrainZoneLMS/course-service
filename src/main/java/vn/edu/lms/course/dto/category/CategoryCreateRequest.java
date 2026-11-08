package vn.edu.lms.course.dto.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Request payload cho API tạo danh mục mới (gốc hoặc con).
 */
public record CategoryCreateRequest(

        @NotBlank(message = "Tên danh mục không được để trống")
        @Size(max = 100, message = "Tên danh mục không được vượt quá 100 ký tự")
        String name,

        UUID parentId,

        String description,

        @Size(max = 255, message = "Đường dẫn icon không được vượt quá 255 ký tự")
        String iconUrl,

        Integer sortOrder
) {}
