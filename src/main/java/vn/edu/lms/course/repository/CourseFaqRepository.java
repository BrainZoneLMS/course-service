package vn.edu.lms.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.CourseFaq;

import java.util.List;
import java.util.UUID;

/**
 * Repository quản lý câu hỏi thường gặp của khóa học (Course FAQs).
 */
@Repository
public interface CourseFaqRepository extends JpaRepository<CourseFaq, UUID> {

    /**
     * Lấy danh sách câu hỏi thường gặp của khóa học sắp xếp theo sortOrder.
     */
    List<CourseFaq> findByCourseIdOrderBySortOrderAsc(UUID courseId);

    /**
     * Xóa toàn bộ FAQs của khóa học.
     */
    void deleteByCourseId(UUID courseId);
}
