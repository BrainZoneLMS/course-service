package vn.edu.lms.course.repository.specification;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public final class CourseSpecifications {

    private CourseSpecifications() {}

    /**
     * Builds dynamic JPA Specification for Public Course Exploration (API-07).
     * Strictly enforces BR-COURSE-03 (PUBLISHED and active courses only).
     */
    public static Specification<Course> publicExplore(
            String keyword,
            Collection<UUID> categoryIds,
            CourseLevel level,
            Boolean isFree
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Mandatory Invariant (BR-COURSE-03): Only PUBLISHED and active courses
            predicates.add(cb.equal(root.get("status"), CourseStatus.PUBLISHED));
            predicates.add(cb.isNull(root.get("deletedAt")));

            // 2. Hierarchical Category Filter: IN (:categoryIds)
            if (categoryIds != null && !categoryIds.isEmpty()) {
                predicates.add(root.get("categoryId").in(categoryIds));
            }

            // 3. Level Filter
            if (level != null) {
                predicates.add(cb.equal(root.get("level"), level));
            }

            // 4. Free / Paid Filter
            if (isFree != null) {
                predicates.add(cb.equal(root.get("isFree"), isFree));
            }

            // 5. Keyword Search: lower(title) LIKE %q% OR lower(shortDescription) LIKE %q%
            if (keyword != null && !keyword.trim().isEmpty()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                Predicate titleLike = cb.like(cb.lower(root.get("title")), pattern);
                Predicate shortDescLike = cb.like(cb.lower(root.get("shortDescription")), pattern);
                predicates.add(cb.or(titleLike, shortDescLike));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
