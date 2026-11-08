package vn.edu.lms.course.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import vn.edu.lms.course.service.CategoryService;
import vn.edu.lms.course.util.SlugUtils;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ Quản lý Cây danh mục phân cấp (Categories).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private static final int MAX_CATEGORY_DEPTH = 3;

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;
    private final CourseRepository courseRepository;

    @Override
    @Transactional
    @CacheEvict(value = "category_tree", allEntries = true)
    public CategoryResponse createCategory(CategoryCreateRequest request) {
        log.info("Creating category with name: '{}', parentId: {}", request.name(), request.parentId());

        // 1. Kiểm tra tồn tại của danh mục cha và kiểm tra ràng buộc độ sâu tối đa 3 cấp
        if (request.parentId() != null) {
            Category parent = categoryRepository.findById(request.parentId())
                    .orElseThrow(() -> ResourceNotFoundException.category(request.parentId()));
            validateMaxDepth(parent);
        }

        // 2. Tự động sinh SEO slug duy nhất
        String slug = generateUniqueSlug(request.name());

        // 3. Xác định thứ tự hiển thị (sort_order)
        int sortOrder = (request.sortOrder() != null)
                ? request.sortOrder()
                : calculateNextSortOrder(request.parentId());

        // 4. Khởi tạo và lưu thực thể Category
        OffsetDateTime now = OffsetDateTime.now();
        Category category = Category.builder()
                .name(request.name().trim())
                .slug(slug)
                .parentId(request.parentId())
                .description(request.description())
                .iconUrl(request.iconUrl())
                .sortOrder(sortOrder)
                .isActive(true)
                .createdAt(now)
                .updatedAt(now)
                .build();

        Category savedCategory = categoryRepository.save(category);
        log.info("Category created successfully with id: {}, slug: '{}'", savedCategory.getCategoryId(), savedCategory.getSlug());

        return categoryMapper.toResponse(savedCategory);
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "category_tree", key = "'tree'")
    public List<CategoryTreeResponse> getCategoryTree() {
        log.info("Fetching public active category tree");
        List<Category> allActiveCategories = categoryRepository.findByIsActiveTrueOrderBySortOrderAsc();

        Map<UUID, List<Category>> childrenMap = allActiveCategories.stream()
                .filter(c -> c.getParentId() != null)
                .collect(Collectors.groupingBy(Category::getParentId));

        List<Category> roots = allActiveCategories.stream()
                .filter(c -> c.getParentId() == null)
                .toList();

        return buildCategoryTree(roots, childrenMap);
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(UUID id) {
        log.info("Fetching category details with id: {}", id);
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.category(id));
        return categoryMapper.toResponse(category);
    }

    @Override
    @Transactional
    @CacheEvict(value = "category_tree", allEntries = true)
    public CategoryResponse updateCategory(UUID id, CategoryUpdateRequest request) {
        log.info("Updating category id: {}, name: '{}', parentId: {}", id, request.name(), request.parentId());

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.category(id));

        // 1. Kiểm tra tính hợp lệ nếu thay đổi danh mục cha
        if (request.parentId() != null) {
            if (request.parentId().equals(id)) {
                throw new BusinessRuleViolationException(
                        CourseErrorCode.CATEGORY_CIRCULAR_DEPENDENCY,
                        "Không thể chọn chính danh mục này làm danh mục cha."
                );
            }
            Category newParent = categoryRepository.findById(request.parentId())
                    .orElseThrow(() -> ResourceNotFoundException.category(request.parentId()));
            validateParentHierarchyAndDepth(id, newParent);
            category.setParentId(request.parentId());
        } else {
            category.setParentId(null);
        }

        // 2. Nếu tên thay đổi, cập nhật tên và tự động sinh SEO slug duy nhất mới
        String trimmedName = request.name().trim();
        if (!category.getName().equalsIgnoreCase(trimmedName)) {
            category.setName(trimmedName);
            category.setSlug(generateUniqueSlug(trimmedName));
        }

        // 3. Cập nhật các trường thông tin khác
        if (request.description() != null) {
            category.setDescription(request.description());
        }
        if (request.iconUrl() != null) {
            category.setIconUrl(request.iconUrl());
        }
        if (request.sortOrder() != null) {
            category.setSortOrder(request.sortOrder());
        }
        if (request.isActive() != null) {
            category.setIsActive(request.isActive());
        }

        category.setUpdatedAt(OffsetDateTime.now());
        Category saved = categoryRepository.save(category);
        log.info("Category updated successfully with id: {}", saved.getCategoryId());
        return categoryMapper.toResponse(saved);
    }

    @Override
    @Transactional
    @CacheEvict(value = "category_tree", allEntries = true)
    public void deleteCategory(UUID id) {
        log.info("Deleting category with id: {}", id);
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.category(id));

        if (categoryRepository.existsByParentId(id)) {
            throw ConflictException.categoryInUse("Không thể xóa danh mục đang chứa danh mục con.");
        }

        if (courseRepository.existsByCategoryIdAndDeletedAtIsNull(id)) {
            throw ConflictException.categoryInUse("Không thể xóa danh mục đang có khóa học liên kết.");
        }

        categoryRepository.delete(category);
        log.info("Category deleted successfully with id: {}", id);
    }

    @Override
    @Transactional
    @CacheEvict(value = "category_tree", allEntries = true)
    public void reorderCategories(CategoryReorderRequest request) {
        log.info("Reordering {} categories", request.orderedCategoryIds().size());
        List<UUID> orderedIds = request.orderedCategoryIds();
        for (int i = 0; i < orderedIds.size(); i++) {
            UUID catId = orderedIds.get(i);
            Category category = categoryRepository.findById(catId)
                    .orElseThrow(() -> ResourceNotFoundException.category(catId));
            category.setSortOrder(i + 1);
            categoryRepository.save(category);
        }
        log.info("Categories reordered successfully");
    }

    private void validateParentHierarchyAndDepth(UUID categoryId, Category newParent) {
        // Kiểm tra vòng lặp: newParent không được là hậu duệ của categoryId
        Category current = newParent;
        while (current != null) {
            if (current.getCategoryId().equals(categoryId)) {
                throw new BusinessRuleViolationException(
                        CourseErrorCode.CATEGORY_CIRCULAR_DEPENDENCY,
                        "Không thể chọn danh mục con hoặc chính nó làm danh mục cha."
                );
            }
            if (current.getParentId() == null) {
                break;
            }
            current = categoryRepository.findById(current.getParentId()).orElse(null);
        }

        // Kiểm tra độ sâu tổng hợp
        int parentDepth = getAncestorDepth(newParent);
        int subtreeDepth = getSubtreeDepth(categoryId);
        if (parentDepth + subtreeDepth > MAX_CATEGORY_DEPTH) {
            throw new BusinessRuleViolationException(
                    CourseErrorCode.CATEGORY_MAX_DEPTH_EXCEEDED,
                    String.format("Độ sâu cây danh mục sau khi chuyển không được vượt quá %d cấp.", MAX_CATEGORY_DEPTH)
            );
        }
    }

    private int getAncestorDepth(Category node) {
        int depth = 0;
        Category current = node;
        while (current != null) {
            depth++;
            if (current.getParentId() == null) {
                break;
            }
            current = categoryRepository.findById(current.getParentId()).orElse(null);
        }
        return depth;
    }

    private int getSubtreeDepth(UUID categoryId) {
        List<Category> children = categoryRepository.findByParentId(categoryId);
        if (children.isEmpty()) {
            return 1;
        }
        boolean hasGrandchildren = children.stream()
                .anyMatch(child -> categoryRepository.existsByParentId(child.getCategoryId()));
        return hasGrandchildren ? 3 : 2;
    }

    private List<CategoryTreeResponse> buildCategoryTree(List<Category> parentList, Map<UUID, List<Category>> childrenMap) {
        if (parentList == null || parentList.isEmpty()) {
            return List.of();
        }
        return parentList.stream().map(c -> {
            List<Category> children = childrenMap.getOrDefault(c.getCategoryId(), List.of());
            List<CategoryTreeResponse> childResponses = buildCategoryTree(children, childrenMap);
            return CategoryTreeResponse.builder()
                    .categoryId(c.getCategoryId())
                    .parentId(c.getParentId())
                    .name(c.getName())
                    .slug(c.getSlug())
                    .description(c.getDescription())
                    .iconUrl(c.getIconUrl())
                    .sortOrder(c.getSortOrder())
                    .children(childResponses)
                    .build();
        }).toList();
    }

    private void validateMaxDepth(Category parent) {
        int depth = 1; // Bản thân danh mục mới tạo tính là 1 cấp
        Category current = parent;

        while (current != null) {
            depth++;
            if (depth > MAX_CATEGORY_DEPTH) {
                throw new BusinessRuleViolationException(
                        CourseErrorCode.CATEGORY_MAX_DEPTH_EXCEEDED,
                        String.format("Độ sâu cây danh mục không được vượt quá %d cấp.", MAX_CATEGORY_DEPTH)
                );
            }
            if (current.getParentId() == null) {
                break;
            }
            current = categoryRepository.findById(current.getParentId()).orElse(null);
        }
    }

    private String generateUniqueSlug(String name) {
        String baseSlug = SlugUtils.toSlug(name);
        if (baseSlug.isBlank()) {
            baseSlug = "danh-muc";
        }

        String candidateSlug = baseSlug;
        int counter = 1;
        while (categoryRepository.existsBySlug(candidateSlug)) {
            candidateSlug = baseSlug + "-" + counter++;
        }
        return candidateSlug;
    }

    private int calculateNextSortOrder(UUID parentId) {
        if (parentId == null) {
            return categoryRepository.findMaxSortOrderForRoot() + 1;
        }
        return categoryRepository.findMaxSortOrderByParentId(parentId) + 1;
    }
}
