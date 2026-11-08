package vn.edu.lms.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.Chapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý Chương mục đề cương cấp 1 (Chapters).
 */
@Repository
public interface ChapterRepository extends JpaRepository<Chapter, UUID> {

    /**
     * Lấy danh sách chương theo khóa học sắp xếp theo sortOrder.
     * Tận dụng Index: idx_chapters_course_sort (course_id, sort_order)
     */
    List<Chapter> findByCourseIdOrderBySortOrderAsc(UUID courseId);

    /**
     * Đếm số lượng chương mục thuộc khóa học (phục vụ BR-COURSE-01).
     */
    long countByCourseId(UUID courseId);

    /**
     * Lấy chương có sortOrder lớn nhất để tự tính thứ tự cho chương mới.
     */
    Optional<Chapter> findTopByCourseIdOrderBySortOrderDesc(UUID courseId);

    /**
     * Xóa toàn bộ chương mục của một khóa học.
     */
    void deleteByCourseId(UUID courseId);

    /**
     * Tính tổng thời lượng của các chương mục trong khóa học.
     */
    @Query("SELECT COALESCE(SUM(c.totalDurationSeconds), 0) FROM Chapter c WHERE c.courseId = :courseId")
    int sumDurationByCourseId(@Param("courseId") UUID courseId);

    /**
     * Đếm tổng số bài học trong khóa học dựa theo các chương mục.
     */
    @Query("SELECT COUNT(l) FROM Lesson l WHERE l.chapterId IN (SELECT c.chapterId FROM Chapter c WHERE c.courseId = :courseId)")
    long countLessonsByCourseId(@Param("courseId") UUID courseId);
}
