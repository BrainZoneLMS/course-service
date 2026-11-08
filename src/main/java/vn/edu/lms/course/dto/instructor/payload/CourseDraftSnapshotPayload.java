package vn.edu.lms.course.dto.instructor.payload;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.LearningMode;
import vn.edu.lms.course.domain.enums.LessonType;
import vn.edu.lms.course.domain.enums.VideoSourceType;
import vn.edu.lms.course.domain.enums.VideoStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseDraftSnapshotPayload {
    private String title;
    private String shortDescription;
    private String description;
    private UUID categoryId;
    private CourseLevel level;
    private LearningMode learningMode;
    private BigDecimal price;
    private Boolean isFree;
    private String language;
    private String thumbnailUrl;
    private String trailerVideoUrl;
    private List<String> whatYouWillLearn;
    private List<String> skillsGained;
    private List<String> toolsUsed;
    private List<String> prerequisites;
    private List<ChapterSnapshot> chapters;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChapterSnapshot {
        private UUID chapterId;
        private String title;
        private String description;
        private Integer sortOrder;
        private List<LessonSnapshot> lessons;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LessonSnapshot {
        private UUID lessonId;
        private String title;
        private LessonType lessonType;
        private Integer sortOrder;
        private Boolean isFreePreview;
        private VideoSourceType videoSourceType;
        private String videoUrl;
        private Integer videoDurationSeconds;
        private VideoStatus videoStatus;
        private String readingContent;
        private Integer readingEstimatedMinutes;
    }
}
