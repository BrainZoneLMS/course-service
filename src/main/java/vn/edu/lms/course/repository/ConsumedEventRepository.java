package vn.edu.lms.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.ConsumedEvent;

import java.util.UUID;

/**
 * Repository quản lý sự kiện đã tiêu thụ để đảm bảo tính Idempotent Consumer (ADR-001).
 */
@Repository
public interface ConsumedEventRepository extends JpaRepository<ConsumedEvent, UUID> {
    // Kế thừa existsById(UUID eventId) từ JpaRepository để kiểm tra trùng lặp sự kiện
}
