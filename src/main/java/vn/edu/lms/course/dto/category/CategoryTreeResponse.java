package vn.edu.lms.course.dto.category;

import lombok.Builder;

import java.io.Serializable;
import java.util.List;
import java.util.UUID;

/**
 * Response payload trả về cấu trúc cây phân cấp danh mục (Tree Traversal).
 */
@Builder
public record CategoryTreeResponse(
        UUID categoryId,
        UUID parentId,
        String name,
        String slug,
        String description,
        String iconUrl,
        Integer sortOrder,
        List<CategoryTreeResponse> children
) implements Serializable {}
