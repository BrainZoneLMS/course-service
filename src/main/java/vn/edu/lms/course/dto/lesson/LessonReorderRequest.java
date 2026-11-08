package vn.edu.lms.course.dto.lesson;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record LessonReorderRequest(
        @NotEmpty(message = "Danh sách ID bài học sắp xếp không được để trống")
        List<UUID> orderedLessonIds
) {}
