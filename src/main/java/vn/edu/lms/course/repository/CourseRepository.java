package vn.edu.lms.course.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.enums.CourseStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý Aggregate Root Khóa học (Courses).
 */
@Repository
public interface CourseRepository extends JpaRepository<Course, UUID>, JpaSpecificationExecutor<Course> {

    /**
     * Tìm khóa học theo ID nhưng bỏ qua các khóa học đã bị xóa mềm (deleted_at IS NOT NULL).
     */
    Optional<Course> findByCourseIdAndDeletedAtIsNull(UUID courseId);

    /**
     * Tìm khóa học theo ID kèm khóa ghi (Pessimistic Write Lock) phục vụ Atomic Swap.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Course c WHERE c.courseId = :courseId AND c.deletedAt IS NULL")
    Optional<Course> findByIdForUpdate(@Param("courseId") UUID courseId);

    /**
     * Tìm khóa học theo slug SEO duy nhất (chưa bị xóa mềm).
     */
    Optional<Course> findBySlugAndDeletedAtIsNull(String slug);

    /**
     * Kiểm tra xem slug đã tồn tại hay chưa.
     */
    boolean existsBySlug(String slug);

    /**
     * Lấy danh sách khóa học theo giảng viên chưa bị xóa mềm.
     */
    List<Course> findByInstructorIdAndDeletedAtIsNull(UUID instructorId);

    /**
     * Lấy danh sách khóa học theo giảng viên có phân trang.
     */
    Page<Course> findByInstructorIdAndDeletedAtIsNull(UUID instructorId, Pageable pageable);

    /**
     * Lấy danh sách khóa học theo giảng viên và trạng thái có phân trang.
     */
    Page<Course> findByInstructorIdAndStatusAndDeletedAtIsNull(UUID instructorId, CourseStatus status, Pageable pageable);

    /**
     * Lấy danh sách khóa học theo trạng thái (chưa xóa mềm).
     */
    List<Course> findByStatusAndDeletedAtIsNull(CourseStatus status);

    /**
     * Lấy danh sách khóa học theo trạng thái có phân trang (phục vụ Catalog/Explore API).
     */
    Page<Course> findByStatusAndDeletedAtIsNull(CourseStatus status, Pageable pageable);

    /**
     * Kiểm tra xem có khóa học nào thuộc danh mục này chưa bị xóa mềm hay không.
     */
    boolean existsByCategoryIdAndDeletedAtIsNull(UUID categoryId);

    /**
     * Đếm tổng số lượng khóa học chưa bị xóa mềm (phục vụ Platform Metrics API-47).
     */
    long countByDeletedAtIsNull();

    /**
     * Đếm số lượng khóa học theo trạng thái chưa bị xóa mềm (phục vụ Platform Metrics API-47).
     */
    long countByStatusAndDeletedAtIsNull(CourseStatus status);

    /**
     * Tổng số chương mục của tất cả khóa học chưa bị xóa mềm.
     */
    @Query("SELECT COALESCE(SUM(c.totalChapters), 0) FROM Course c WHERE c.deletedAt IS NULL")
    long sumTotalChapters();

    /**
     * Tổng số bài học của tất cả khóa học chưa bị xóa mềm.
     */
    @Query("SELECT COALESCE(SUM(c.totalLessons), 0) FROM Course c WHERE c.deletedAt IS NULL")
    long sumTotalLessons();

    /**
     * Tổng thời lượng (giây) của tất cả khóa học chưa bị xóa mềm.
     */
    @Query("SELECT COALESCE(SUM(c.totalDurationSeconds), 0) FROM Course c WHERE c.deletedAt IS NULL")
    long sumTotalDurationSeconds();

    /**
     * Tổng lượt ghi danh của tất cả khóa học chưa bị xóa mềm.
     */
    @Query("SELECT COALESCE(SUM(c.enrolledCount), 0) FROM Course c WHERE c.deletedAt IS NULL")
    long sumTotalEnrolledCount();
}
