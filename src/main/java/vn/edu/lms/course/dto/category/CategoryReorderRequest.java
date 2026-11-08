package vn.edu.lms.course.dto.category;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

/**
 * Payload sắp xếp lại thứ tự danh mục dành cho Quản trị viên (ROLE_ADMIN).
 */
public record CategoryReorderRequest(
        @NotEmpty(message = "Danh sách ID danh mục cần sắp xếp không được để trống")
        List<UUID> orderedCategoryIds
) {}
