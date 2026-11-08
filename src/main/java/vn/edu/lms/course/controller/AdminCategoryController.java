package vn.edu.lms.course.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.course.dto.category.CategoryCreateRequest;
import vn.edu.lms.course.dto.category.CategoryReorderRequest;
import vn.edu.lms.course.dto.category.CategoryResponse;
import vn.edu.lms.course.dto.category.CategoryUpdateRequest;
import vn.edu.lms.course.exception.AccessDeniedException;
import vn.edu.lms.course.service.CategoryService;

import java.net.URI;
import java.util.UUID;

/**
 * Controller quản trị danh mục khóa học dành cho Quản trị viên (ROLE_ADMIN).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final CategoryService categoryService;

    /**
     * API-01: Khởi tạo danh mục gốc hoặc danh mục con trong cây phân cấp.
     *
     * @param roles   Header quyền hạn người dùng từ API Gateway (phải chứa ROLE_ADMIN)
     * @param request Payload thông tin danh mục cần tạo
     * @return 201 Created kèm dữ liệu danh mục vừa khởi tạo
     */
    @PostMapping
    public ResponseEntity<CategoryResponse> createCategory(
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody CategoryCreateRequest request
    ) {
        log.info("Admin request to create category: '{}', roles: '{}'", request.name(), roles);

        validateAdminRole(roles);

        CategoryResponse response = categoryService.createCategory(request);
        URI location = URI.create("/api/v1/categories/" + response.categoryId());

        return ResponseEntity.created(location).body(response);
    }

    /**
     * API-04: Cập nhật thông tin danh mục, đổi danh mục cha (ROLE_ADMIN).
     */
    @PutMapping("/{id}")
    public ResponseEntity<CategoryResponse> updateCategory(
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @PathVariable UUID id,
            @Valid @RequestBody CategoryUpdateRequest request
    ) {
        log.info("Admin request to update category: id={}, roles='{}'", id, roles);
        validateAdminRole(roles);
        CategoryResponse response = categoryService.updateCategory(id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * API-05: Xóa danh mục (ROLE_ADMIN). Bị chặn nếu có khóa học hoặc danh mục con.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCategory(
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @PathVariable UUID id
    ) {
        log.info("Admin request to delete category: id={}, roles='{}'", id, roles);
        validateAdminRole(roles);
        categoryService.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * API-06: Sắp xếp lại thứ tự danh mục theo danh sách ID (ROLE_ADMIN).
     */
    @PutMapping("/reorder")
    public ResponseEntity<Void> reorderCategories(
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Valid @RequestBody CategoryReorderRequest request
    ) {
        log.info("Admin request to reorder categories, roles='{}'", roles);
        validateAdminRole(roles);
        categoryService.reorderCategories(request);
        return ResponseEntity.ok().build();
    }

    private void validateAdminRole(String roles) {
        if (roles == null || !roles.contains("ROLE_ADMIN")) {
            log.warn("Access denied: Caller does not possess ROLE_ADMIN. Given roles: {}", roles);
            throw new AccessDeniedException("Yêu cầu quyền ROLE_ADMIN để thực hiện thao tác quản trị danh mục.");
        }
    }
}
