package vn.edu.lms.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.Lesson;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý Bài học đề cương cấp 2 (Lessons).
 */
@Repository
public interface LessonRepository extends JpaRepository<Lesson, UUID> {

    /**
     * Lấy danh sách bài học của một chương sắp xếp theo thứ tự.
     * Tận dụng Index: idx_lessons_chapter_sort (chapter_id, sort_order)
     */
    List<Lesson> findByChapterIdOrderBySortOrderAsc(UUID chapterId);

    /**
     * Lấy danh sách bài học theo nhiều chương (chống N+1 query khi load cả khóa học).
     */
    List<Lesson> findByChapterIdInOrderBySortOrderAsc(Collection<UUID> chapterIds);

    /**
     * Lấy các bài học học thử miễn phí theo chương.
     * Tận dụng Partial Index: idx_lessons_free_preview (lesson_id, chapter_id) WHERE is_free_preview = true
     */
    List<Lesson> findByChapterIdAndIsFreePreviewTrueOrderBySortOrderAsc(UUID chapterId);

    /**
     * Đếm số lượng bài học của một chương (phục vụ BR-COURSE-01).
     */
    long countByChapterId(UUID chapterId);

    /**
     * Đếm tổng số bài học trong danh sách các chương mục.
     */
    long countByChapterIdIn(Collection<UUID> chapterIds);

    /**
     * Lấy bài học có sortOrder lớn nhất trong chương để tự tăng thứ tự.
     */
    Optional<Lesson> findTopByChapterIdOrderBySortOrderDesc(UUID chapterId);

    /**
     * Xóa các bài học thuộc một chương.
     */
    void deleteByChapterId(UUID chapterId);

    /**
     * Tính tổng thời lượng video của các bài học trong một chương mục.
     */
    @org.springframework.data.jpa.repository.Query("SELECT COALESCE(SUM(l.videoDurationSeconds), 0) FROM Lesson l WHERE l.chapterId = :chapterId")
    int sumDurationByChapterId(@org.springframework.data.repository.query.Param("chapterId") UUID chapterId);
}
