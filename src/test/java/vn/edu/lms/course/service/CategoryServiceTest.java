package vn.edu.lms.course.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.dto.category.CategoryCreateRequest;
import vn.edu.lms.course.dto.category.CategoryReorderRequest;
import vn.edu.lms.course.dto.category.CategoryResponse;
import vn.edu.lms.course.dto.category.CategoryTreeResponse;
import vn.edu.lms.course.dto.category.CategoryUpdateRequest;
import vn.edu.lms.course.exception.BusinessRuleViolationException;
import vn.edu.lms.course.exception.ConflictException;
import vn.edu.lms.course.exception.CourseErrorCode;
import vn.edu.lms.course.exception.ResourceNotFoundException;
import vn.edu.lms.course.mapper.CategoryMapper;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.CourseRepository;

import vn.edu.lms.course.service.impl.CategoryServiceImpl;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private CategoryMapper categoryMapper;

    @Mock
    private CourseRepository courseRepository;

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryServiceImpl(categoryRepository, categoryMapper, courseRepository);
    }

    @Test
    @DisplayName("Tạo danh mục gốc thành công với sortOrder tự động tính toán")
    void createCategory_RootCategory_Success() {
        CategoryCreateRequest request = new CategoryCreateRequest(
                "Công Nghệ Thông Tin",
                null,
                "Danh mục các khóa học CNTT",
                "https://cdn.example.com/icons/it.png",
                null
        );

        given(categoryRepository.existsBySlug("cong-nghe-thong-tin")).willReturn(false);
        given(categoryRepository.findMaxSortOrderForRoot()).willReturn(3);

        Category savedCategory = Category.builder()
                .categoryId(UUID.randomUUID())
                .name("Công Nghệ Thông Tin")
                .slug("cong-nghe-thong-tin")
                .parentId(null)
                .sortOrder(4)
                .isActive(true)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();

        given(categoryRepository.save(any(Category.class))).willReturn(savedCategory);

        CategoryResponse mockResponse = CategoryResponse.builder()
                .categoryId(savedCategory.getCategoryId())
                .name(savedCategory.getName())
                .slug(savedCategory.getSlug())
                .sortOrder(4)
                .isActive(true)
                .build();
        given(categoryMapper.toResponse(savedCategory)).willReturn(mockResponse);

        CategoryResponse result = categoryService.createCategory(request);

        assertThat(result).isNotNull();
        assertThat(result.name()).isEqualTo("Công Nghệ Thông Tin");
        assertThat(result.slug()).isEqualTo("cong-nghe-thong-tin");
        assertThat(result.sortOrder()).isEqualTo(4);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).save(captor.capture());
        Category captured = captor.getValue();
        assertThat(captured.getParentId()).isNull();
        assertThat(captured.getSortOrder()).isEqualTo(4);
        assertThat(captured.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("Tạo danh mục con cấp 2 thành công")
    void createCategory_ChildCategory_Level2_Success() {
        UUID rootId = UUID.randomUUID();
        Category rootParent = Category.builder()
                .categoryId(rootId)
                .name("Công Nghệ Thông Tin")
                .parentId(null)
                .build();

        CategoryCreateRequest request = new CategoryCreateRequest(
                "Lập trình Web",
                rootId,
                "Khóa học lập trình web",
                null,
                1
        );

        given(categoryRepository.findById(rootId)).willReturn(Optional.of(rootParent));
        given(categoryRepository.existsBySlug("lap-trinh-web")).willReturn(false);

        Category savedCategory = Category.builder()
                .categoryId(UUID.randomUUID())
                .name("Lập trình Web")
                .slug("lap-trinh-web")
                .parentId(rootId)
                .sortOrder(1)
                .isActive(true)
                .build();

        given(categoryRepository.save(any(Category.class))).willReturn(savedCategory);

        CategoryResponse mockResponse = CategoryResponse.builder()
                .categoryId(savedCategory.getCategoryId())
                .name("Lập trình Web")
                .slug("lap-trinh-web")
                .parentId(rootId)
                .sortOrder(1)
                .isActive(true)
                .build();
        given(categoryMapper.toResponse(savedCategory)).willReturn(mockResponse);

        CategoryResponse result = categoryService.createCategory(request);

        assertThat(result).isNotNull();
        assertThat(result.parentId()).isEqualTo(rootId);
        assertThat(result.sortOrder()).isEqualTo(1);
    }

    @Test
    @DisplayName("Tạo danh mục con thất bại khi danh mục cha không tồn tại (404)")
    void createCategory_ParentNotFound_ThrowsResourceNotFoundException() {
        UUID nonExistentParentId = UUID.randomUUID();
        CategoryCreateRequest request = new CategoryCreateRequest(
                "Mobile Dev",
                nonExistentParentId,
                null,
                null,
                null
        );

        given(categoryRepository.findById(nonExistentParentId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.createCategory(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(nonExistentParentId.toString());
    }

    @Test
    @DisplayName("Tạo danh mục con thất bại khi vượt quá độ sâu tối đa 3 cấp (422)")
    void createCategory_ExceedMaxDepth_ThrowsBusinessRuleViolationException() {
        UUID rootId = UUID.randomUUID();
        UUID level2Id = UUID.randomUUID();
        UUID level3Id = UUID.randomUUID();

        Category root = Category.builder().categoryId(rootId).parentId(null).build();
        Category level2 = Category.builder().categoryId(level2Id).parentId(rootId).build();
        Category level3 = Category.builder().categoryId(level3Id).parentId(level2Id).build();

        // Tạo con cho level3 => sẽ trở thành level 4, vi phạm quy tắc tối đa 3 cấp
        CategoryCreateRequest request = new CategoryCreateRequest(
                "Level 4 Category",
                level3Id,
                null,
                null,
                null
        );

        given(categoryRepository.findById(level3Id)).willReturn(Optional.of(level3));
        given(categoryRepository.findById(level2Id)).willReturn(Optional.of(level2));
        given(categoryRepository.findById(rootId)).willReturn(Optional.of(root));

        assertThatThrownBy(() -> categoryService.createCategory(request))
                .isInstanceOf(BusinessRuleViolationException.class)
                .satisfies(ex -> {
                    BusinessRuleViolationException brex = (BusinessRuleViolationException) ex;
                    assertThat(brex.getRuleCode()).isEqualTo(CourseErrorCode.CATEGORY_MAX_DEPTH_EXCEEDED);
                });
    }

    @Test
    @DisplayName("Tự động thêm hậu tố số khi SEO slug bị trùng lặp")
    void createCategory_SlugCollision_AppendsNumericSuffix() {
        CategoryCreateRequest request = new CategoryCreateRequest(
                "Java Core",
                null,
                null,
                null,
                null
        );

        // "java-core" đã tồn tại, "java-core-1" khả dụng
        given(categoryRepository.existsBySlug("java-core")).willReturn(true);
        given(categoryRepository.existsBySlug("java-core-1")).willReturn(false);
        given(categoryRepository.findMaxSortOrderForRoot()).willReturn(0);

        Category savedCategory = Category.builder()
                .categoryId(UUID.randomUUID())
                .name("Java Core")
                .slug("java-core-1")
                .parentId(null)
                .sortOrder(1)
                .build();
        given(categoryRepository.save(any(Category.class))).willReturn(savedCategory);

        categoryService.createCategory(request);

        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).save(captor.capture());
        assertThat(captor.getValue().getSlug()).isEqualTo("java-core-1");
    }

    @Test
    @DisplayName("Lấy cây danh mục phân cấp thành công")
    void getCategoryTree_Success() {
        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();

        Category root = Category.builder()
                .categoryId(rootId)
                .name("CNTT")
                .slug("cntt")
                .parentId(null)
                .sortOrder(1)
                .isActive(true)
                .build();

        Category child = Category.builder()
                .categoryId(childId)
                .name("Lập trình Web")
                .slug("lap-trinh-web")
                .parentId(rootId)
                .sortOrder(1)
                .isActive(true)
                .build();

        given(categoryRepository.findByIsActiveTrueOrderBySortOrderAsc()).willReturn(List.of(root, child));

        List<CategoryTreeResponse> tree = categoryService.getCategoryTree();

        assertThat(tree).hasSize(1);
        CategoryTreeResponse rootNode = tree.get(0);
        assertThat(rootNode.categoryId()).isEqualTo(rootId);
        assertThat(rootNode.name()).isEqualTo("CNTT");
        assertThat(rootNode.children()).hasSize(1);

        CategoryTreeResponse childNode = rootNode.children().get(0);
        assertThat(childNode.categoryId()).isEqualTo(childId);
        assertThat(childNode.name()).isEqualTo("Lập trình Web");
        assertThat(childNode.children()).isEmpty();
    }

    @Test
    @DisplayName("Lấy chi tiết danh mục theo ID thành công")
    void getCategoryById_Success() {
        UUID categoryId = UUID.randomUUID();
        Category category = Category.builder()
                .categoryId(categoryId)
                .name("DevOps")
                .slug("devops")
                .sortOrder(1)
                .isActive(true)
                .build();

        CategoryResponse expectedResponse = CategoryResponse.builder()
                .categoryId(categoryId)
                .name("DevOps")
                .slug("devops")
                .sortOrder(1)
                .isActive(true)
                .build();

        given(categoryRepository.findById(categoryId)).willReturn(Optional.of(category));
        given(categoryMapper.toResponse(category)).willReturn(expectedResponse);

        CategoryResponse actual = categoryService.getCategoryById(categoryId);

        assertThat(actual).isNotNull();
        assertThat(actual.categoryId()).isEqualTo(categoryId);
        assertThat(actual.name()).isEqualTo("DevOps");
    }

    @Test
    @DisplayName("Lấy chi tiết danh mục thất bại khi ID không tồn tại (404)")
    void getCategoryById_NotFound_ThrowsResourceNotFoundException() {
        UUID categoryId = UUID.randomUUID();
        given(categoryRepository.findById(categoryId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.getCategoryById(categoryId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(ex -> {
                    ResourceNotFoundException rnfe = (ResourceNotFoundException) ex;
                    assertThat(rnfe.getErrorCode()).isEqualTo(CourseErrorCode.CATEGORY_NOT_FOUND);
                });
    }

    @Test
    @DisplayName("Cập nhật danh mục thành công và đổi tên sinh slug mới")
    void updateCategory_Success() {
        UUID categoryId = UUID.randomUUID();
        Category existing = Category.builder()
                .categoryId(categoryId)
                .name("Old Name")
                .slug("old-name")
                .sortOrder(1)
                .isActive(true)
                .build();

        CategoryUpdateRequest request = new CategoryUpdateRequest(
                "New Name",
                null,
                "New Description",
                "https://cdn.example.com/new.png",
                2,
                true
        );

        given(categoryRepository.findById(categoryId)).willReturn(Optional.of(existing));
        given(categoryRepository.existsBySlug("new-name")).willReturn(false);
        given(categoryRepository.save(any(Category.class))).willAnswer(inv -> inv.getArgument(0));

        CategoryResponse mockResp = CategoryResponse.builder()
                .categoryId(categoryId)
                .name("New Name")
                .slug("new-name")
                .sortOrder(2)
                .build();
        given(categoryMapper.toResponse(any(Category.class))).willReturn(mockResp);

        CategoryResponse result = categoryService.updateCategory(categoryId, request);

        assertThat(result.name()).isEqualTo("New Name");
        assertThat(result.sortOrder()).isEqualTo(2);
    }

    @Test
    @DisplayName("Cập nhật danh mục thất bại khi chọn chính nó hoặc con cháu làm danh mục cha (422)")
    void updateCategory_CircularDependency_ThrowsBusinessRuleViolationException() {
        UUID categoryId = UUID.randomUUID();
        Category existing = Category.builder()
                .categoryId(categoryId)
                .name("Parent Cat")
                .build();

        CategoryUpdateRequest request = new CategoryUpdateRequest(
                "Parent Cat",
                categoryId, // Trỏ cha vào chính mình
                null,
                null,
                null,
                null
        );

        given(categoryRepository.findById(categoryId)).willReturn(Optional.of(existing));

        assertThatThrownBy(() -> categoryService.updateCategory(categoryId, request))
                .isInstanceOf(BusinessRuleViolationException.class)
                .satisfies(ex -> {
                    BusinessRuleViolationException brex = (BusinessRuleViolationException) ex;
                    assertThat(brex.getRuleCode()).isEqualTo(CourseErrorCode.CATEGORY_CIRCULAR_DEPENDENCY);
                });
    }

    @Test
    @DisplayName("Xóa danh mục thành công khi không có danh mục con và không có khóa học liên kết")
    void deleteCategory_Success() {
        UUID categoryId = UUID.randomUUID();
        Category existing = Category.builder()
                .categoryId(categoryId)
                .name("Category to delete")
                .build();

        given(categoryRepository.findById(categoryId)).willReturn(Optional.of(existing));
        given(categoryRepository.existsByParentId(categoryId)).willReturn(false);
        given(courseRepository.existsByCategoryIdAndDeletedAtIsNull(categoryId)).willReturn(false);

        categoryService.deleteCategory(categoryId);

        verify(categoryRepository).delete(existing);
    }

    @Test
    @DisplayName("Xóa danh mục thất bại khi đang chứa danh mục con (409 Conflict)")
    void deleteCategory_HasChildren_ThrowsConflictException() {
        UUID categoryId = UUID.randomUUID();
        Category existing = Category.builder()
                .categoryId(categoryId)
                .name("Parent Category")
                .build();

        given(categoryRepository.findById(categoryId)).willReturn(Optional.of(existing));
        given(categoryRepository.existsByParentId(categoryId)).willReturn(true);

        assertThatThrownBy(() -> categoryService.deleteCategory(categoryId))
                .isInstanceOf(ConflictException.class)
                .satisfies(ex -> {
                    ConflictException ce = (ConflictException) ex;
                    assertThat(ce.getErrorCode()).isEqualTo(CourseErrorCode.CATEGORY_IN_USE);
                });
    }

    @Test
    @DisplayName("Xóa danh mục thất bại khi đang có khóa học liên kết (409 Conflict)")
    void deleteCategory_HasCourses_ThrowsConflictException() {
        UUID categoryId = UUID.randomUUID();
        Category existing = Category.builder()
                .categoryId(categoryId)
                .name("Category with courses")
                .build();

        given(categoryRepository.findById(categoryId)).willReturn(Optional.of(existing));
        given(categoryRepository.existsByParentId(categoryId)).willReturn(false);
        given(courseRepository.existsByCategoryIdAndDeletedAtIsNull(categoryId)).willReturn(true);

        assertThatThrownBy(() -> categoryService.deleteCategory(categoryId))
                .isInstanceOf(ConflictException.class)
                .satisfies(ex -> {
                    ConflictException ce = (ConflictException) ex;
                    assertThat(ce.getErrorCode()).isEqualTo(CourseErrorCode.CATEGORY_IN_USE);
                });
    }

    @Test
    @DisplayName("Sắp xếp lại thứ tự danh mục thành công")
    void reorderCategories_Success() {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();

        Category cat1 = Category.builder().categoryId(id1).name("Cat 1").sortOrder(5).build();
        Category cat2 = Category.builder().categoryId(id2).name("Cat 2").sortOrder(10).build();

        given(categoryRepository.findById(id1)).willReturn(Optional.of(cat1));
        given(categoryRepository.findById(id2)).willReturn(Optional.of(cat2));

        CategoryReorderRequest request = new CategoryReorderRequest(List.of(id2, id1));

        categoryService.reorderCategories(request);

        assertThat(cat2.getSortOrder()).isEqualTo(1);
        assertThat(cat1.getSortOrder()).isEqualTo(2);
        verify(categoryRepository).save(cat2);
        verify(categoryRepository).save(cat1);
    }
}
