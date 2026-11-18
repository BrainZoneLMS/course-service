package vn.edu.lms.course.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Cấu hình SpringDoc OpenAPI 3 cho Course Service.
 * Đảm bảo tài liệu hóa toàn diện hệ thống RESTful API mà không can thiệp logic nghiệp vụ.
 */
@Configuration
public class OpenApiConfig {

    @Value("${server.port:8082}")
    private String serverPort;

    @Bean
    public OpenAPI courseOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Course Service API")
                        .description("Tài liệu đặc tả RESTful API cho LMS Course & Content Service. " +
                                "Quản lý danh mục khóa học, chương mục, bài học, tài liệu đính kèm, " +
                                "chu trình kiểm duyệt Shadow Draft (BR-COURSE-04), và phân phối học liệu video an toàn qua MinIO (BR-STREAM-01).")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("LMS Backend Engineering Team")
                                .email("engineering@lms.edu.vn"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")))
                .servers(List.of(
                        new Server().url("http://localhost:" + serverPort).description("Local Development Server")
                ))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Nhập Bearer JWT Token để xác thực người dùng."))
                        .addSecuritySchemes("X-User-Id", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-User-Id")
                                .description("UUID định danh người dùng do API Gateway chuyển tiếp (sử dụng cho @CheckCourseOwnership)."))
                        .addSecuritySchemes("X-User-Roles", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-User-Roles")
                                .description("Danh sách quyền của người dùng (ví dụ: ROLE_INSTRUCTOR, ROLE_ADMIN, ROLE_STUDENT).")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .addSecurityItem(new SecurityRequirement().addList("X-User-Id"))
                .addSecurityItem(new SecurityRequirement().addList("X-User-Roles"));
    }

    @Bean
    public GroupedOpenApi allApi() {
        return GroupedOpenApi.builder()
                .group("all")
                .displayName("1. All Endpoints")
                .pathsToMatch("/api/v1/**", "/internal/**")
                .build();
    }

    @Bean
    public GroupedOpenApi publicApi() {
        return GroupedOpenApi.builder()
                .group("public")
                .displayName("2. Public Browse API")
                .pathsToMatch("/api/v1/categories/**", "/api/v1/courses/**")
                .build();
    }

    @Bean
    public GroupedOpenApi instructorApi() {
        return GroupedOpenApi.builder()
                .group("instructor")
                .displayName("3. Instructor Studio API")
                .pathsToMatch("/api/v1/instructor/**")
                .build();
    }

    @Bean
    public GroupedOpenApi adminApi() {
        return GroupedOpenApi.builder()
                .group("admin")
                .displayName("4. Admin Moderation API")
                .pathsToMatch("/api/v1/admin/**")
                .build();
    }

    @Bean
    public GroupedOpenApi internalApi() {
        return GroupedOpenApi.builder()
                .group("internal")
                .displayName("5. Internal Feign API")
                .pathsToMatch("/internal/**")
                .build();
    }
}
