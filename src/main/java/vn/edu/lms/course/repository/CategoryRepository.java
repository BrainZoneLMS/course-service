package vn.edu.lms.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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
     * Lấy tất cả danh mục con trực tiếp theo ID danh mục cha.
     */
    List<Category> findByParentId(UUID parentId);

    /**
     * Kiểm tra xem danh mục có danh mục con trực tiếp nào hay không.
     */
    boolean existsByParentId(UUID parentId);

    /**
     * Lấy toàn bộ danh mục đang hoạt động.
     */
    List<Category> findByIsActiveTrueOrderBySortOrderAsc();

    /**
     * Lấy giá trị sort_order lớn nhất trong các danh mục gốc.
     */
    @Query("SELECT COALESCE(MAX(c.sortOrder), 0) FROM Category c WHERE c.parentId IS NULL")
    Integer findMaxSortOrderForRoot();

    /**
     * Lấy giá trị sort_order lớn nhất trong các danh mục con của một danh mục cha.
     */
    @Query("SELECT COALESCE(MAX(c.sortOrder), 0) FROM Category c WHERE c.parentId = :parentId")
    Integer findMaxSortOrderByParentId(@Param("parentId") UUID parentId);
}
