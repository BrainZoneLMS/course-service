package vn.edu.lms.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.Category;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý Danh mục phân cấp theo Adjacency List Pattern (Categories).
 */
@Repository
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    /**
     * Tìm danh mục theo đường dẫn SEO duy nhất.
     */
    Optional<Category> findBySlug(String slug);

    /**
     * Kiểm tra slug đã tồn tại hay chưa.
     */
    boolean existsBySlug(String slug);

    /**
     * Lấy các danh mục gốc (parent_id IS NULL) đang hoạt động, sắp xếp theo sortOrder.
     */
    List<Category> findByParentIdIsNullAndIsActiveTrueOrderBySortOrderAsc();

    /**
     * Lấy danh mục con trực tiếp theo ID danh mục cha đang hoạt động.
     */
    List<Category> findByParentIdAndIsActiveTrueOrderBySortOrderAsc(UUID parentId);

    /**
     * Lấy toàn bộ danh mục đang hoạt động.
     */
    List<Category> findByIsActiveTrueOrderBySortOrderAsc();
}
