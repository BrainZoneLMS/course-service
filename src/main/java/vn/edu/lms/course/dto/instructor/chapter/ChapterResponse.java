package vn.edu.lms.course.dto.instructor.chapter;

import vn.edu.lms.course.dto.course.publicbrowse.PublicQuizSummaryResponse;
import vn.edu.lms.course.dto.lesson.LessonResponse;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public record ChapterResponse(
        UUID chapterId,
        UUID courseId,
        String title,
        String description,
        Integer sortOrder,
        Integer totalDurationSeconds,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<LessonResponse> lessons,
        List<PublicQuizSummaryResponse> quizzes
) {
    public ChapterResponse {
        if (quizzes == null) {
            quizzes = Collections.emptyList();
        }
    }

    public ChapterResponse(
            UUID chapterId,
            UUID courseId,
            String title,
            String description,
            Integer sortOrder,
            Integer totalDurationSeconds,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            List<LessonResponse> lessons
    ) {
        this(chapterId, courseId, title, description, sortOrder, totalDurationSeconds, createdAt, updatedAt, lessons, Collections.emptyList());
    }
}
