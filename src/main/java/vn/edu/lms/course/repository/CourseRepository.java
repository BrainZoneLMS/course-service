package vn.edu.lms.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.enums.CourseStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CourseRepository extends JpaRepository<Course, UUID> {
    Optional<Course> findBySlugAndDeletedAtIsNull(String slug);
    List<Course> findByInstructorIdAndDeletedAtIsNull(UUID instructorId);
    List<Course> findByStatusAndDeletedAtIsNull(CourseStatus status);
}
