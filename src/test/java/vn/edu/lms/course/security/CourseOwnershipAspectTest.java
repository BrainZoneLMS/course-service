package vn.edu.lms.course.security;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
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
import vn.edu.lms.course.security.aop.CheckCourseOwnership;
import vn.edu.lms.course.security.aop.CourseOwnershipAspect;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class CourseOwnershipAspectTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private ChapterRepository chapterRepository;

    @Mock
    private LessonRepository lessonRepository;

    @Mock
    private AttachmentRepository attachmentRepository;

    @Mock
    private JoinPoint joinPoint;

    @Mock
    private MethodSignature methodSignature;

    @Mock
    private CheckCourseOwnership checkOwnership;

    private CourseOwnershipAspect aspect;
    private MockHttpServletRequest request;

    private final UUID instructorId = UUID.randomUUID();
    private final UUID otherInstructorId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();
    private final UUID chapterId = UUID.randomUUID();
    private final UUID lessonId = UUID.randomUUID();
    private final UUID attachmentId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        aspect = new CourseOwnershipAspect(courseRepository, chapterRepository, lessonRepository, attachmentRepository);
        request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private void setupJoinPointSignature(String paramName, UUID argValue) throws NoSuchMethodException {
        Method method = this.getClass().getDeclaredMethod("dummyMethod", UUID.class);
        given(joinPoint.getSignature()).willReturn(methodSignature);
        given(methodSignature.getMethod()).willReturn(method);
        given(joinPoint.getArgs()).willReturn(new Object[]{argValue});
    }

    void dummyMethod(UUID id) {
    }

    @Test
    @DisplayName("Ném NotCourseOwnerException khi thiếu header X-User-Id")
    void verifyOwnership_MissingUserIdHeader_ThrowsNotCourseOwnerException() {
        assertThatThrownBy(() -> aspect.verifyOwnership(joinPoint, checkOwnership))
                .isInstanceOf(NotCourseOwnerException.class)
                .hasMessageContaining("Thiếu định danh người dùng X-User-Id");
    }

    @Test
    @DisplayName("Ném NotCourseOwnerException khi X-User-Id không phải UUID hợp lệ")
    void verifyOwnership_InvalidUserIdHeader_ThrowsNotCourseOwnerException() {
        request.addHeader("X-User-Id", "not-a-uuid");

        assertThatThrownBy(() -> aspect.verifyOwnership(joinPoint, checkOwnership))
                .isInstanceOf(NotCourseOwnerException.class)
                .hasMessageContaining("Định dạng X-User-Id không hợp lệ");
    }

    @Test
    @DisplayName("Bỏ qua kiểm tra sở hữu khi người gọi có ROLE_ADMIN")
    void verifyOwnership_AdminRole_BypassesOwnershipCheck() {
        request.addHeader("X-User-Id", instructorId.toString());
        request.addHeader("X-User-Roles", "ROLE_ADMIN,ROLE_STUDENT");

        assertThatCode(() -> aspect.verifyOwnership(joinPoint, checkOwnership))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Xác thực sở hữu COURSE thành công khi X-User-Id trùng khớp với course.instructorId")
    void verifyCourseOwnership_MatchesOwner_Success() throws Exception {
        request.addHeader("X-User-Id", instructorId.toString());
        given(checkOwnership.idParamName()).willReturn("id");
        given(checkOwnership.resourceType()).willReturn(CheckCourseOwnership.ResourceType.COURSE);
        setupJoinPointSignature("id", courseId);

        Course course = Course.builder()
                .courseId(courseId)
                .instructorId(instructorId)
                .build();
        given(courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)).willReturn(Optional.of(course));

        assertThatCode(() -> aspect.verifyOwnership(joinPoint, checkOwnership))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Ném NotCourseOwnerException khi người gọi không phải chủ sở hữu COURSE")
    void verifyCourseOwnership_MismatchedOwner_ThrowsNotCourseOwnerException() throws Exception {
        request.addHeader("X-User-Id", otherInstructorId.toString());
        given(checkOwnership.idParamName()).willReturn("id");
        given(checkOwnership.resourceType()).willReturn(CheckCourseOwnership.ResourceType.COURSE);
        setupJoinPointSignature("id", courseId);

        Course course = Course.builder()
                .courseId(courseId)
                .instructorId(instructorId)
                .build();
        given(courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)).willReturn(Optional.of(course));

        assertThatThrownBy(() -> aspect.verifyOwnership(joinPoint, checkOwnership))
                .isInstanceOf(NotCourseOwnerException.class);
    }

    @Test
    @DisplayName("Xác thực sở hữu CHAPTER thành công khi truy vết ngược lại đúng chủ sở hữu khóa học")
    void verifyChapterOwnership_Success() throws Exception {
        request.addHeader("X-User-Id", instructorId.toString());
        given(checkOwnership.idParamName()).willReturn("id");
        given(checkOwnership.resourceType()).willReturn(CheckCourseOwnership.ResourceType.CHAPTER);
        setupJoinPointSignature("id", chapterId);

        Chapter chapter = Chapter.builder()
                .chapterId(chapterId)
                .courseId(courseId)
                .build();
        Course course = Course.builder()
                .courseId(courseId)
                .instructorId(instructorId)
                .build();

        given(chapterRepository.findById(chapterId)).willReturn(Optional.of(chapter));
        given(courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)).willReturn(Optional.of(course));

        assertThatCode(() -> aspect.verifyOwnership(joinPoint, checkOwnership))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Xác thực sở hữu LESSON thành công khi truy vết lesson -> chapter -> course")
    void verifyLessonOwnership_Success() throws Exception {
        request.addHeader("X-User-Id", instructorId.toString());
        given(checkOwnership.idParamName()).willReturn("id");
        given(checkOwnership.resourceType()).willReturn(CheckCourseOwnership.ResourceType.LESSON);
        setupJoinPointSignature("id", lessonId);

        Lesson lesson = Lesson.builder()
                .lessonId(lessonId)
                .chapterId(chapterId)
                .build();
        Chapter chapter = Chapter.builder()
                .chapterId(chapterId)
                .courseId(courseId)
                .build();
        Course course = Course.builder()
                .courseId(courseId)
                .instructorId(instructorId)
                .build();

        given(lessonRepository.findById(lessonId)).willReturn(Optional.of(lesson));
        given(chapterRepository.findById(chapterId)).willReturn(Optional.of(chapter));
        given(courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)).willReturn(Optional.of(course));

        assertThatCode(() -> aspect.verifyOwnership(joinPoint, checkOwnership))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Xác thực sở hữu ATTACHMENT thành công khi truy vết attachment -> lesson -> chapter -> course")
    void verifyAttachmentOwnership_Success() throws Exception {
        request.addHeader("X-User-Id", instructorId.toString());
        given(checkOwnership.idParamName()).willReturn("id");
        given(checkOwnership.resourceType()).willReturn(CheckCourseOwnership.ResourceType.ATTACHMENT);
        setupJoinPointSignature("id", attachmentId);

        Attachment attachment = Attachment.builder()
                .attachmentId(attachmentId)
                .lessonId(lessonId)
                .build();
        Lesson lesson = Lesson.builder()
                .lessonId(lessonId)
                .chapterId(chapterId)
                .build();
        Chapter chapter = Chapter.builder()
                .chapterId(chapterId)
                .courseId(courseId)
                .build();
        Course course = Course.builder()
                .courseId(courseId)
                .instructorId(instructorId)
                .build();

        given(attachmentRepository.findById(attachmentId)).willReturn(Optional.of(attachment));
        given(lessonRepository.findById(lessonId)).willReturn(Optional.of(lesson));
        given(chapterRepository.findById(chapterId)).willReturn(Optional.of(chapter));
        given(courseRepository.findByCourseIdAndDeletedAtIsNull(courseId)).willReturn(Optional.of(course));

        assertThatCode(() -> aspect.verifyOwnership(joinPoint, checkOwnership))
                .doesNotThrowAnyException();
    }
}
