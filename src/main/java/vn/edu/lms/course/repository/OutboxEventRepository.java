package vn.edu.lms.course.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.edu.lms.course.domain.entity.OutboxEvent;
import vn.edu.lms.course.domain.enums.OutboxStatus;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Repository quản lý xuất bản sự kiện giao dịch qua Transactional Outbox (ADR-002).
 */
@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Lấy batch 50 sự kiện outbox theo trạng thái sắp xếp theo thời gian tạo tăng dần (FIFO).
     * Tận dụng Partial Index: idx_outbox_status_created (status, created_at) WHERE status IN ('PENDING', 'PROCESSING')
     */
    List<OutboxEvent> findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus status);

    /**
     * Lấy batch 50 sự kiện thuộc danh sách trạng thái (ví dụ PENDING hoặc PROCESSING cần xử lý lại).
     */
    List<OutboxEvent> findTop50ByStatusInOrderByCreatedAtAsc(Collection<OutboxStatus> statuses);

    /**
     * Hỗ trợ phân trang linh hoạt khi quét outbox events.
     */
    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(OutboxStatus status, Pageable pageable);
}
