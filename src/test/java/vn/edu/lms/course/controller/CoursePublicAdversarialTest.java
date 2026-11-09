package vn.edu.lms.course.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.lms.course.domain.entity.Category;
import vn.edu.lms.course.domain.entity.Course;
import vn.edu.lms.course.domain.enums.CourseLevel;
import vn.edu.lms.course.domain.enums.CourseStatus;
import vn.edu.lms.course.domain.enums.LearningMode;
import vn.edu.lms.course.repository.CategoryRepository;
import vn.edu.lms.course.repository.CourseRepository;
import vn.edu.lms.course.service.MinioStorageService;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CoursePublicAdversarialTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @MockBean
    private MinioStorageService minioStorageService;

    private Course publishedCourse;

    @BeforeEach
    void setUp() {
        Category cat = categoryRepository.save(Category.builder()
                .name("Adversarial Test Cat")
                .slug("adv-cat-" + UUID.randomUUID())
                .sortOrder(1)
                .isActive(true)
                .build());

        publishedCourse = courseRepository.save(Course.builder()
                .instructorId(UUID.randomUUID())
                .categoryId(cat.getCategoryId())
                .title("Adversarial Spring Boot Course")
                .slug("adv-course-" + UUID.randomUUID())
                .shortDescription("Adversarial testing course")
                .price(BigDecimal.valueOf(100000))
                .isFree(false)
                .level(CourseLevel.BEGINNER)
                .learningMode(LearningMode.FREE)
                .status(CourseStatus.PUBLISHED)
                .publishedAt(OffsetDateTime.now())
                .ratingAvg(BigDecimal.valueOf(4.5))
                .ratingCount(10)
                .enrolledCount(100)
                .totalChapters(1)
                .totalLessons(1)
                .totalDurationSeconds(600)
                .build());
    }

    @Test
    @DisplayName("Adv-01: ?sort=nonExistentField,desc -> HTTP 400 Bad Request, never 500")
    void testSortNonExistentField() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("sort", "nonExistentField,desc")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isNotEqualTo(500);
        assertThat(status).isEqualTo(400);
        assertThat(content).contains("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Adv-02: ?sort=passwordHash,asc -> HTTP 400 Bad Request, never 500")
    void testSortPasswordHash() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("sort", "passwordHash,asc")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isNotEqualTo(500);
        assertThat(status).isEqualTo(400);
        assertThat(content).contains("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Adv-03: ?sort=deletedAt,desc -> HTTP 400 Bad Request, never 500")
    void testSortDeletedAt() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("sort", "deletedAt,desc")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isNotEqualTo(500);
        assertThat(status).isEqualTo(400);
        assertThat(content).contains("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Adv-04: ?sort=instructorId.unknown,asc -> HTTP 400 Bad Request, never 500")
    void testSortInstructorIdUnknown() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("sort", "instructorId.unknown,asc")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isNotEqualTo(500);
        assertThat(status).isEqualTo(400);
        assertThat(content).contains("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Adv-05: ?sort=,, -> verify no 500 error occurs")
    void testSortCommasOnly() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("sort", ",,")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        assertThat(status).isNotEqualTo(500);
        assertThat(status).isIn(200, 400);
    }

    @Test
    @DisplayName("Adv-06: ?sort=title;DROP TABLE courses; -> HTTP 400 Bad Request, never 500")
    void testSortSqlInjection() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("sort", "title;DROP TABLE courses;")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isNotEqualTo(500);
        assertThat(status).isEqualTo(400);
        assertThat(content).contains("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Adv-07: ?size=0 -> HTTP 400 Bad Request, never 500")
    void testSizeZero() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("size", "0")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isNotEqualTo(500);
        assertThat(status).isEqualTo(400);
        assertThat(content).contains("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Adv-08: ?size=-10 -> HTTP 400 Bad Request, never 500")
    void testSizeNegative() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("size", "-10")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isNotEqualTo(500);
        assertThat(status).isEqualTo(400);
        assertThat(content).contains("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Adv-09: ?size=99999 -> HTTP 200 OK with size clamped to <= 100")
    void testSizeOversizedClamping() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("size", "99999")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isEqualTo(200);
        JsonNode root = objectMapper.readTree(content);
        int size = root.get("size").asInt();
        assertThat(size).isLessThanOrEqualTo(100);
        assertThat(size).isEqualTo(100);
    }

    @Test
    @DisplayName("Adv-10: ?page=-5 -> HTTP 400 Bad Request, never 500")
    void testPageNegative() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/courses")
                        .param("page", "-5")
                        .accept(MediaType.APPLICATION_JSON))
                .andReturn();

        int status = result.getResponse().getStatus();
        String content = result.getResponse().getContentAsString();

        assertThat(status).isNotEqualTo(500);
        assertThat(status).isEqualTo(400);
        assertThat(content).contains("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Adv-11: Varied sort casing and direction permutations")
    void testVariedSortCasingAndDirection() throws Exception {
        MvcResult res1 = mockMvc.perform(get("/api/v1/courses").param("sort", "RATING,DESC")).andReturn();
        assertThat(res1.getResponse().getStatus()).isEqualTo(200);

        MvcResult res2 = mockMvc.perform(get("/api/v1/courses").param("sort", "pOpUlAr,AsC")).andReturn();
        assertThat(res2.getResponse().getStatus()).isEqualTo(200);

        MvcResult res3 = mockMvc.perform(get("/api/v1/courses").param("sort", "enrolled_count,desc")).andReturn();
        assertThat(res3.getResponse().getStatus()).isEqualTo(200);

        MvcResult res4 = mockMvc.perform(get("/api/v1/courses").param("sort", "rating,sideways")).andReturn();
        assertThat(res4.getResponse().getStatus()).isEqualTo(400);
        assertThat(res4.getResponse().getContentAsString()).contains("VALIDATION_FAILED");
    }
}
