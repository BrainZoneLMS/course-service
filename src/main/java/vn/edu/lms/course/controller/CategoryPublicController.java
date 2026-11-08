package vn.edu.lms.course.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.lms.course.dto.category.CategoryResponse;
import vn.edu.lms.course.dto.category.CategoryTreeResponse;
import vn.edu.lms.course.service.CategoryService;

import java.util.List;
import java.util.UUID;

/**
 * Controller công khai tra cứu danh mục khóa học (Public Categories).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryPublicController {

    private final CategoryService categoryService;

    /**
     * API-02: Lấy cây danh mục phân cấp (Public Category Tree Traversal).
     *
     * @return 200 OK kèm danh sách cây danh mục hoạt động
     */
    @GetMapping
    public ResponseEntity<List<CategoryTreeResponse>> getCategoryTree() {
        log.info("Public request: fetch hierarchical category tree");
        List<CategoryTreeResponse> tree = categoryService.getCategoryTree();
        return ResponseEntity.ok(tree);
    }

    /**
     * API-03: Lấy chi tiết thông tin một danh mục theo UUID.
     *
     * @param id UUID của danh mục cần tra cứu
     * @return 200 OK kèm chi tiết danh mục, hoặc 404 nếu không tìm thấy
     */
    @GetMapping("/{id}")
    public ResponseEntity<CategoryResponse> getCategoryById(@PathVariable UUID id) {
        log.info("Public request: fetch category details for id: {}", id);
        CategoryResponse response = categoryService.getCategoryById(id);
        return ResponseEntity.ok(response);
    }
}
