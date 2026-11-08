package vn.edu.lms.course.controller;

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
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.repository.CategoryRepository;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CategoryPublicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    @DisplayName("API-02: Lấy cây danh mục phân cấp thành công (chỉ gồm danh mục isActive = true)")
    void getCategoryTree_Returns200AndTree() throws Exception {
        Category root1 = categoryRepository.save(Category.builder()
                .name("Công Nghệ Thông Tin")
                .slug("cong-nghe-thong-tin")
                .parentId(null)
                .sortOrder(1)
                .isActive(true)
                .build());

        Category child1 = categoryRepository.save(Category.builder()
                .name("Lập trình Web")
                .slug("lap-trinh-web")
                .parentId(root1.getCategoryId())
                .sortOrder(1)
                .isActive(true)
                .build());

        // Danh mục không hoạt động (isActive = false) không được xuất hiện trong cây công khai
        categoryRepository.save(Category.builder()
                .name("Danh mục ẩn")
                .slug("danh-muc-an")
                .parentId(null)
                .sortOrder(2)
                .isActive(false)
                .build());

        mockMvc.perform(get("/api/v1/categories")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].categoryId").value(root1.getCategoryId().toString()))
                .andExpect(jsonPath("$[0].name").value("Công Nghệ Thông Tin"))
                .andExpect(jsonPath("$[0].children", hasSize(1)))
                .andExpect(jsonPath("$[0].children[0].categoryId").value(child1.getCategoryId().toString()))
                .andExpect(jsonPath("$[0].children[0].name").value("Lập trình Web"));
    }

    @Test
    @DisplayName("API-03: Lấy chi tiết danh mục theo ID thành công")
    void getCategoryById_ExistingId_Returns200() throws Exception {
        Category category = categoryRepository.save(Category.builder()
                .name("Khoa học Dữ liệu")
                .slug("khoa-hoc-du-lieu")
                .description("Data Science và Machine Learning")
                .sortOrder(1)
                .isActive(true)
                .build());

        mockMvc.perform(get("/api/v1/categories/{id}", category.getCategoryId())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(category.getCategoryId().toString()))
                .andExpect(jsonPath("$.name").value("Khoa học Dữ liệu"))
                .andExpect(jsonPath("$.slug").value("khoa-hoc-du-lieu"))
                .andExpect(jsonPath("$.description").value("Data Science và Machine Learning"))
                .andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    @DisplayName("API-03: Lấy chi tiết danh mục thất bại khi ID không tồn tại trả về 404 ProblemDetail")
    void getCategoryById_NotFound_Returns404ProblemDetail() throws Exception {
        UUID nonExistentId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/categories/{id}", nonExistentId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.CATEGORY_NOT_FOUND))
                .andExpect(jsonPath("$.instance").value("/api/v1/categories/" + nonExistentId));
    }

    @Test
    @DisplayName("API-03: Lỗi sai định dạng UUID đường dẫn trả về 400 Bad Request và VALIDATION_FAILED")
    void getCategoryById_InvalidUuid_Returns400ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/categories/{id}", "malformed-uuid-test")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value(CourseErrorCode.VALIDATION_FAILED))
                .andExpect(jsonPath("$.detail").value("Tham số 'id' có giá trị không hợp lệ: 'malformed-uuid-test'"));
    }
}

