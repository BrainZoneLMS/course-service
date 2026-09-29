package vn.edu.lms.course.dto.internal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoStatus;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LessonInternalResponse {
    private UUID lessonId;
    private UUID chapterId;
    private String title;
    private LessonType lessonType;
    private Integer sortOrder;
    private Boolean isFreePreview;
    private Integer videoDurationSeconds;
    private VideoStatus videoStatus;
}
