package vn.edu.lms.course.dto.instructor.chapter;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record ChapterReorderRequest(
        @NotEmpty(message = "Danh sách ID chương mục không được để trống")
        List<UUID> orderedChapterIds
) {}
