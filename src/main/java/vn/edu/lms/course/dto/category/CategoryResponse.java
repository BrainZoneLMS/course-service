package vn.edu.lms.course.dto.category;

import lombok.Builder;

import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response payload trả về chi tiết thông tin danh mục.
 */
@Builder
public record CategoryResponse(
        UUID categoryId,
        UUID parentId,
        String name,
        String slug,
        String description,
        String iconUrl,
        Integer sortOrder,
        Boolean isActive,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) implements Serializable {}
