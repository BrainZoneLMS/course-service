package vn.edu.lms.course.security.aop;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vn.edu.lms.course.domain.entity.Attachment;
import vn.edu.lms.course.domain.entity.Chapter;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.entity.Lesson;
import vn.edu.lms.course.exception.NotCourseOwnerException;
import vn.edu.lms.course.exception.ResourceNotFoundException;
import vn.edu.lms.course.repository.AttachmentRepository;
import vn.edu.lms.course.repository.ChapterRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.repository.LessonRepository;

import java.lang.reflect.Parameter;
import java.util.UUID;

@Slf4j
@Aspect
@Component
@Order(10)
@RequiredArgsConstructor
public class CourseOwnershipAspect {

    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final LessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;

    @Before("@annotation(checkOwnership)")
    public void verifyOwnership(JoinPoint joinPoint, CheckCourseOwnership checkOwnership) {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            log.warn("Cannot extract RequestAttributes in current thread context");
            return;
        }

        HttpServletRequest request = attributes.getRequest();
        String userIdHeader = request.getHeader("X-User-Id");
        String rolesHeader = request.getHeader("X-User-Roles");

        if (userIdHeader == null || userIdHeader.isBlank()) {
            log.warn("Rejected: Missing X-User-Id header");
            throw new NotCourseOwnerException("Thiếu định danh người dùng X-User-Id trong HTTP Header.");
        }

        UUID currentUserId;
        try {
            currentUserId = UUID.fromString(userIdHeader.trim());
        } catch (IllegalArgumentException e) {
            log.warn("Rejected: Invalid UUID in X-User-Id header: {}", userIdHeader);
            throw new NotCourseOwnerException("Định dạng X-User-Id không hợp lệ.");
        }

        // Bỏ qua kiểm tra sở hữu nếu người gọi là ROLE_ADMIN
        if (rolesHeader != null && rolesHeader.contains("ROLE_ADMIN")) {
            log.debug("Ownership check bypassed for ROLE_ADMIN: {}", currentUserId);
            return;
        }

        UUID resourceId = extractResourceId(joinPoint, checkOwnership.idParamName());
        if (resourceId == null) {
            log.error("Unable to extract resource ID parameter '{}' from method: {}",
                    checkOwnership.idParamName(), joinPoint.getSignature().toShortString());
            throw new IllegalArgumentException("Không tìm thấy tham số ID tài nguyên để kiểm tra quyền sở hữu.");
        }

        switch (checkOwnership.resourceType()) {
            case COURSE -> verifyCourseOwnership(resourceId, currentUserId);
            case CHAPTER -> verifyChapterOwnership(resourceId, currentUserId);
            case LESSON -> verifyLessonOwnership(resourceId, currentUserId);
            case ATTACHMENT -> verifyAttachmentOwnership(resourceId, currentUserId);
        }
    }

    private void verifyCourseOwnership(UUID courseId, UUID currentUserId) {
        Course course = courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> ResourceNotFoundException.course(courseId));

        if (!course.getInstructorId().equals(currentUserId)) {
            log.warn("Ownership mismatch: User {} is not owner of course {} (owned by {})",
                    currentUserId, courseId, course.getInstructorId());
            throw new NotCourseOwnerException(currentUserId, courseId);
        }
    }

    private void verifyChapterOwnership(UUID chapterId, UUID currentUserId) {
        Chapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> ResourceNotFoundException.chapter(chapterId));

        verifyCourseOwnership(chapter.getCourseId(), currentUserId);
    }

    private void verifyLessonOwnership(UUID lessonId, UUID currentUserId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> ResourceNotFoundException.lesson(lessonId));

        verifyChapterOwnership(lesson.getChapterId(), currentUserId);
    }

    private void verifyAttachmentOwnership(UUID attachmentId, UUID currentUserId) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> ResourceNotFoundException.attachment(attachmentId));

        verifyLessonOwnership(attachment.getLessonId(), currentUserId);
    }

    private UUID extractResourceId(JoinPoint joinPoint, String paramName) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Parameter[] parameters = signature.getMethod().getParameters();
        Object[] args = joinPoint.getArgs();

        for (int i = 0; i < parameters.length; i++) {
            if (parameters[i].getName().equalsIgnoreCase(paramName) && args[i] instanceof UUID uuid) {
                return uuid;
            }
            PathVariable pathVar = parameters[i].getAnnotation(PathVariable.class);
            if (pathVar != null) {
                String val = !pathVar.value().isBlank() ? pathVar.value() : pathVar.name();
                if ((val.equalsIgnoreCase(paramName) || (val.isBlank() && parameters[i].getName().equalsIgnoreCase(paramName))) && args[i] instanceof UUID uuid) {
                    return uuid;
                }
            }
        }

        // Fallback: First UUID argument
        for (Object arg : args) {
            if (arg instanceof UUID uuid) {
                return uuid;
            }
        }
        return null;
    }
}
