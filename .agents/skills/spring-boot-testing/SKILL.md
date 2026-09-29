---
name: spring-boot-testing
description: Standards and guidelines for testing Spring Boot microservices with JUnit 5, Mockito, MockMvc, H2/in-memory profiles, RFC 7807 problem detail assertions, and test-first development.
license: MIT
---

# Spring Boot Testing — Kỹ Năng Kiểm Thử Tự Động Microservice (Course Service)

> Hướng dẫn kiểm thử tự động toàn diện theo chuẩn TDD thực chiến: Đảm bảo độ tin cậy của mã nguồn, kiểm chứng các quy tắc nghiệp vụ biên và ngăn chặn lỗi hồi quy.

---

## 1. Các Tầng Kiểm Thử Bắt Buộc

1. **Unit Tests (Tầng Service / Domain Logic):**
   - Sử dụng JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`).
   - Kiểm thử thuần logic nghiệp vụ: Trạng thái khóa học, xác thực điều kiện nộp duyệt (`BR-COURSE-01`), tính toán thời lượng bài học.
   - Thời gian chạy < 500ms, không phụ thuộc CSDL hoặc Network.
2. **Integration & WebMvc Tests (Tầng Controller & Endpoints):**
   - Sử dụng `@WebMvcTest` hoặc `@SpringBootTest(webEnvironment = RANDOM_PORT)`.
   - Kết hợp `@ActiveProfiles("test")` (sử dụng in-memory H2 database hoặc cấu hình test riêng tại `src/test/resources/application-test.yml`).
   - Mock các bean bên ngoài như `MinioClient` hoặc RabbitMQ.
   - Kiểm tra HTTP Status Codes (200, 201, 400, 404, 409, 422).
   - Xác thực cấu trúc response lỗi chuẩn RFC 7807 (`ProblemDetail`).

---

## 2. Mẫu Test Controller với MockMvc & RFC 7807

```java
@WebMvcTest(CourseInternalController.class)
class CourseInternalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CourseRepository courseRepository;

    @Test
    @DisplayName("GET /internal/courses/{id} returns 200 and CourseInternalResponse when found")
    void shouldReturnCourseWhenFound() throws Exception {
        UUID courseId = UUID.randomUUID();
        Course course = Course.builder()
            .id(courseId)
            .title("Microservices Architecture")
            .status(CourseStatus.PUBLISHED)
            .build();

        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));

        mockMvc.perform(get("/internal/courses/{id}", courseId)
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(courseId.toString()))
            .andExpect(jsonPath("$.title").value("Microservices Architecture"));
    }

    @Test
    @DisplayName("GET /internal/courses/{id} returns 404 ProblemDetail when course does not exist")
    void shouldReturn404WhenNotFound() throws Exception {
        UUID nonExistentId = UUID.randomUUID();
        when(courseRepository.findById(nonExistentId)).thenReturn(Optional.empty());

        mockMvc.perform(get("/internal/courses/{id}", nonExistentId)
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.title").value("Resource Not Found"))
            .andExpect(jsonPath("$.status").value(404));
    }
}
```

---

## 3. Mock MinIO Client Trong Môi Trường Test

Để không đòi hỏi cụm MinIO thật phải chạy trong quá trình test tự động, cấu hình Mock hoặc Dummy MinioClient:

```java
@TestConfiguration
public class TestMinioConfig {
    @Bean
    @Primary
    public MinioClient testMinioClient() {
        return mock(MinioClient.class);
    }
}
```

---

## 4. Lệnh Kiểm Chứng Chuẩn
Mọi thay đổi mã nguồn trước khi kết thúc tác vụ phải được xác nhận bằng:
```bash
mvn test
```
Đảm bảo 100% test cases đạt màu xanh (Tests run: N, Failures: 0, Errors: 0).
