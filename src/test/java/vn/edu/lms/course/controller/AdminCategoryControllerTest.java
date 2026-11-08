package vn.edu.lms.course.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.dto.category.CategoryCreateRequest;
import vn.edu.lms.course.dto.category.CategoryReorderRequest;
import vn.edu.lms.course.dto.category.CategoryUpdateRequest;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.repository.CategoryRepository;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminCategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    @DisplayName("API-01: Admin tạo danh mục gốc thành công trả về 201 Created và Location header")
    void createCategory_AsAdmin_Root_Returns201Created() throws Exception {
        CategoryCreateRequest request = new CategoryCreateRequest(
                "Lập trình Backend",
                null,
                "Khóa học kiến trúc backend",
                "https://cdn.example.com/icons/backend.png",
                1
        );

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("X-User-Roles", "ROLE_ADMIN,ROLE_STUDENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/categories/")))
                .andExpect(jsonPath("$.categoryId").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Lập trình Backend"))
                .andExpect(jsonPath("$.slug").value("lap-trinh-backend"))
                .andExpect(jsonPath("$.sortOrder").value(1))
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    @DisplayName("API-01: Admin tạo danh mục con thành công")
    void createCategory_AsAdmin_Child_Returns201Created() throws Exception {
        Category root = categoryRepository.save(Category.builder()
                .name("Công Nghệ")
                .slug("cong-nghe")
                .parentId(null)
                .sortOrder(1)
                .isActive(true)
                .build());

        CategoryCreateRequest request = new CategoryCreateRequest(
                "Trí Tuệ Nhân Tạo",
                root.getCategoryId(),
                "Khóa học AI/ML",
                null,
                null
        );

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/categories/")))
                .andExpect(jsonPath("$.parentId").value(root.getCategoryId().toString()))
                .andExpect(jsonPath("$.name").value("Trí Tuệ Nhân Tạo"))
                .andExpect(jsonPath("$.slug").value("tri-tue-nhan-tao"));
    }

    @Test
    @DisplayName("API-01: Tự động thêm hậu tố khi slug bị trùng lặp")
    void createCategory_SlugCollision_AppendsNumericSuffix() throws Exception {
        CategoryCreateRequest req1 = new CategoryCreateRequest(
                "DevOps",
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("devops"));

        CategoryCreateRequest req2 = new CategoryCreateRequest(
                "DevOps",
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("devops-1"));
    }

    @Test
    @DisplayName("API-01: Từ chối truy cập 403 Forbidden khi thiếu ROLE_ADMIN")
    void createCategory_WithoutAdminRole_Returns403Forbidden() throws Exception {
        CategoryCreateRequest request = new CategoryCreateRequest(
                "Lập trình Frontend",
                null,
                null,
                null,
                null
        );

        // Trường hợp 1: Có header nhưng là ROLE_INSTRUCTOR
        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("X-User-Roles", "ROLE_INSTRUCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.ACCESS_DENIED));

        // Trường hợp 2: Không truyền header X-User-Roles
        mockMvc.perform(post("/api/v1/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.ACCESS_DENIED));
    }

    @Test
    @DisplayName("API-01: Lỗi xác thực 400 Bad Request khi tên danh mục để trống")
    void createCategory_BlankName_Returns400BadRequest() throws Exception {
        CategoryCreateRequest request = new CategoryCreateRequest(
                "",
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED))
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    @DisplayName("API-01: Trả về 404 Not Found khi danh mục cha không tồn tại")
    void createCategory_ParentNotFound_Returns404NotFound() throws Exception {
        UUID parentId = UUID.randomUUID();
        CategoryCreateRequest request = new CategoryCreateRequest(
                "Danh mục con",
                parentId,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.CATEGORY_NOT_FOUND));
    }

    @Test
    @DisplayName("API-01: Trả về 422 Unprocessable Entity khi vượt quá độ sâu tối đa 3 cấp")
    void createCategory_ExceedMaxDepth_Returns422UnprocessableEntity() throws Exception {
        Category root = categoryRepository.save(Category.builder()
                .name("Root Level 1")
                .slug("root-level-1")
                .parentId(null)
                .sortOrder(1)
                .isActive(true)
                .build());

        Category level2 = categoryRepository.save(Category.builder()
                .name("Sub Level 2")
                .slug("sub-level-2")
                .parentId(root.getCategoryId())
                .sortOrder(1)
                .isActive(true)
                .build());

        Category level3 = categoryRepository.save(Category.builder()
                .name("Leaf Level 3")
                .slug("leaf-level-3")
                .parentId(level2.getCategoryId())
                .sortOrder(1)
                .isActive(true)
                .build());

        // Cố gắng tạo danh mục con cho Level 3 (sẽ trở thành Level 4)
        CategoryCreateRequest request = new CategoryCreateRequest(
                "Invalid Level 4",
                level3.getCategoryId(),
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Business Rule Violation"))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.BUSINESS_RULE_VIOLATION))
                .andExpect(jsonPath("$.ruleCode").value(CourseErrorCode.CATEGORY_MAX_DEPTH_EXCEEDED));
    }

    @Test
    @DisplayName("API-04: Admin cập nhật thông tin danh mục thành công (200 OK)")
    void updateCategory_AsAdmin_Success() throws Exception {
        Category category = categoryRepository.save(Category.builder()
                .name("Old Category")
                .slug("old-category")
                .sortOrder(1)
                .isActive(true)
                .build());

        CategoryUpdateRequest updateReq = new CategoryUpdateRequest(
                "Updated Category Name",
                null,
                "Updated description",
                "https://cdn.example.com/icons/updated.png",
                5,
                true
        );

        mockMvc.perform(put("/api/v1/admin/categories/{id}", category.getCategoryId())
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(category.getCategoryId().toString()))
                .andExpect(jsonPath("$.name").value("Updated Category Name"))
                .andExpect(jsonPath("$.slug").value("updated-category-name"))
                .andExpect(jsonPath("$.sortOrder").value(5));
    }

    @Test
    @DisplayName("API-04: Cập nhật danh mục thất bại khi thiếu quyền ROLE_ADMIN (403 Forbidden)")
    void updateCategory_WithoutAdminRole_Returns403() throws Exception {
        UUID randomId = UUID.randomUUID();
        CategoryUpdateRequest updateReq = new CategoryUpdateRequest(
                "Name", null, null, null, null, null
        );

        mockMvc.perform(put("/api/v1/admin/categories/{id}", randomId)
                        .header("X-User-Roles", "ROLE_STUDENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("API-05: Admin xóa danh mục rỗng thành công (204 No Content)")
    void deleteCategory_AsAdmin_Success() throws Exception {
        Category category = categoryRepository.save(Category.builder()
                .name("To be deleted")
                .slug("to-be-deleted")
                .sortOrder(1)
                .isActive(true)
                .build());

        mockMvc.perform(delete("/api/v1/admin/categories/{id}", category.getCategoryId())
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("API-05: Xóa danh mục thất bại khi danh mục đang chứa con (409 Conflict - CATEGORY_IN_USE)")
    void deleteCategory_HasChildren_Returns409() throws Exception {
        Category parent = categoryRepository.save(Category.builder()
                .name("Parent Cat")
                .slug("parent-cat")
                .sortOrder(1)
                .isActive(true)
                .build());

        categoryRepository.save(Category.builder()
                .name("Child Cat")
                .slug("child-cat")
                .parentId(parent.getCategoryId())
                .sortOrder(1)
                .isActive(true)
                .build());

        mockMvc.perform(delete("/api/v1/admin/categories/{id}", parent.getCategoryId())
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.CATEGORY_IN_USE));
    }

    @Test
    @DisplayName("API-06: Admin sắp xếp lại thứ tự danh mục thành công (200 OK)")
    void reorderCategories_AsAdmin_Success() throws Exception {
        Category cat1 = categoryRepository.save(Category.builder()
                .name("Cat A")
                .slug("cat-a")
                .sortOrder(1)
                .isActive(true)
                .build());

        Category cat2 = categoryRepository.save(Category.builder()
                .name("Cat B")
                .slug("cat-b")
                .sortOrder(2)
                .isActive(true)
                .build());

        CategoryReorderRequest reorderReq = new CategoryReorderRequest(
                List.of(cat2.getCategoryId(), cat1.getCategoryId())
        );

        mockMvc.perform(put("/api/v1/admin/categories/reorder")
                        .header("X-User-Roles", "ROLE_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reorderReq)))
                .andExpect(status().isOk());
    }
}
