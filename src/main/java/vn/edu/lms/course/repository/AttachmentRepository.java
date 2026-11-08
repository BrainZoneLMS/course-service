package vn.edu.lms.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.Attachment;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Repository quản lý tài liệu học tập đính kèm (Attachments).
 */
@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    /**
     * Lấy danh sách tài liệu đính kèm theo bài học, sắp xếp theo sortOrder.
     * Tận dụng Index: idx_attachments_lesson_sort (lesson_id, sort_order)
     */
    List<Attachment> findByLessonIdOrderBySortOrderAsc(UUID lessonId);

    /**
     * Lấy danh sách tài liệu theo danh sách bài học (chống N+1 query khi load cả chương/khóa học).
     */
    List<Attachment> findByLessonIdIn(Collection<UUID> lessonIds);

    /**
     * Đếm số lượng tài liệu của một bài học.
     */
    long countByLessonId(UUID lessonId);

    /**
     * Xóa toàn bộ tài liệu đính kèm thuộc về bài học.
     */
    void deleteByLessonId(UUID lessonId);
}
