package vn.edu.lms.course.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.edu.lms.course.dto.lesson.*;
import vn.edu.lms.course.security.aop.CheckCourseOwnership;
import vn.edu.lms.course.security.aop.CheckCourseOwnership.ResourceType;
import vn.edu.lms.course.service.LessonService;

import java.net.URI;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/instructor")
@RequiredArgsConstructor
@Validated
public class InstructorLessonController {

    private final LessonService lessonService;

    // POST /api/v1/instructor/chapters/{chapterId}/lessons (API-18)
    @PostMapping("/chapters/{chapterId}/lessons")
    @CheckCourseOwnership(resourceType = ResourceType.CHAPTER, idParamName = "chapterId")
    public ResponseEntity<LessonResponse> createLesson(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("chapterId") UUID chapterId,
            @Valid @RequestBody LessonCreateRequest request
    ) {
        log.info("Instructor {} creating lesson in chapter {}: title='{}'", instructorId, chapterId, request.title());
        LessonResponse response = lessonService.createLesson(chapterId, instructorId, request);
        URI location = URI.create("/api/v1/instructor/lessons/" + response.lessonId());
        return ResponseEntity.created(location).body(response);
    }

    // GET /api/v1/instructor/lessons/{id}
    @GetMapping("/lessons/{id}")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<LessonResponse> getLesson(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} getting lesson: {}", instructorId, id);
        LessonResponse response = lessonService.getLessonById(id, instructorId);
        return ResponseEntity.ok(response);
    }

    // PUT /api/v1/instructor/lessons/{id} (API-19)
    @PutMapping("/lessons/{id}")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<LessonResponse> updateLesson(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody LessonUpdateRequest request
    ) {
        log.info("Instructor {} updating lesson: {}", instructorId, id);
        LessonResponse response = lessonService.updateLesson(id, instructorId, request);
        return ResponseEntity.ok(response);
    }

    // DELETE /api/v1/instructor/lessons/{id} (API-20)
    @DeleteMapping("/lessons/{id}")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<Void> deleteLesson(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id
    ) {
        log.info("Instructor {} deleting lesson: {}", instructorId, id);
        lessonService.deleteLesson(id, instructorId);
        return ResponseEntity.noContent().build();
    }

    // PUT /api/v1/instructor/chapters/{chapterId}/lessons/reorder (API-23 Option A)
    @PutMapping("/chapters/{chapterId}/lessons/reorder")
    @CheckCourseOwnership(resourceType = ResourceType.CHAPTER, idParamName = "chapterId")
    public ResponseEntity<Void> reorderLessons(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("chapterId") UUID chapterId,
            @Valid @RequestBody LessonReorderRequest request
    ) {
        log.info("Instructor {} reordering lessons in chapter: {}", instructorId, chapterId);
        lessonService.reorderLessons(chapterId, instructorId, request);
        return ResponseEntity.ok().build();
    }

    // POST /api/v1/instructor/lessons/{id}/video/upload-url (API-21)
    @PostMapping("/lessons/{id}/video/upload-url")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<VideoUploadUrlResponse> generateVideoUploadUrl(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody VideoUploadUrlRequest request
    ) {
        log.info("Instructor {} requesting video upload URL for lesson: {}", instructorId, id);
        VideoUploadUrlResponse response = lessonService.generateVideoUploadUrl(id, instructorId, request);
        return ResponseEntity.ok(response);
    }

    // POST /api/v1/instructor/lessons/{id}/video/confirm (API-22)
    @PostMapping("/lessons/{id}/video/confirm")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<LessonResponse> confirmVideoUpload(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody VideoConfirmRequest request
    ) {
        log.info("Instructor {} confirming video upload for lesson: {}", instructorId, id);
        LessonResponse response = lessonService.confirmVideoUpload(id, instructorId, request);
        return ResponseEntity.ok(response);
    }

    // PUT /api/v1/instructor/lessons/{id}/video/youtube (API-23 Option B)
    @PutMapping("/lessons/{id}/video/youtube")
    @CheckCourseOwnership(resourceType = ResourceType.LESSON, idParamName = "id")
    public ResponseEntity<LessonResponse> updateYoutubeVideo(
            @RequestHeader("X-User-Id") UUID instructorId,
            @PathVariable("id") UUID id,
            @Valid @RequestBody VideoYoutubeRequest request
    ) {
        log.info("Instructor {} updating YouTube video for lesson: {}", instructorId, id);
        LessonResponse response = lessonService.updateYoutubeVideo(id, instructorId, request);
        return ResponseEntity.ok(response);
    }
}
