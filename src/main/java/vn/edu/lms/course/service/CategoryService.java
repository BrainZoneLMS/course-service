package vn.edu.lms.course.service;

import vn.edu.lms.course.dto.category.CategoryCreateRequest;
import vn.edu.lms.course.dto.category.CategoryReorderRequest;
import vn.edu.lms.course.dto.category.CategoryResponse;
import vn.edu.lms.course.dto.category.CategoryTreeResponse;
import vn.edu.lms.course.dto.category.CategoryUpdateRequest;

import java.util.List;
import java.util.UUID;

/**
 * Interface nghiệp vụ quản trị danh mục khóa học (Categories).
 */
public interface CategoryService {

    /**
     * Tạo danh mục mới (gốc hoặc con).
     */
    CategoryResponse createCategory(CategoryCreateRequest request);

    /**
     * Lấy toàn bộ cây danh mục phân cấp đang hoạt động (Public Category Tree Traversal).
     */
    List<CategoryTreeResponse> getCategoryTree();

    /**
     * Lấy chi tiết một danh mục theo định danh duy nhất (UUID).
     */
    CategoryResponse getCategoryById(UUID id);

    /**
     * Cập nhật thông tin danh mục, đổi danh mục cha (ROLE_ADMIN).
     */
    CategoryResponse updateCategory(UUID id, CategoryUpdateRequest request);

    /**
     * Xóa danh mục (ROLE_ADMIN). Chặn nếu có khóa học hoặc danh mục con liên kết.
     */
    void deleteCategory(UUID id);

    /**
     * Sắp xếp lại thứ tự danh mục theo danh sách ID truyền vào (ROLE_ADMIN).
     */
    void reorderCategories(CategoryReorderRequest request);
}

