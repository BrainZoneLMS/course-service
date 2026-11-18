package vn.edu.lms.course.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration verification suite for SpringDoc OpenAPI and Swagger UI endpoints.
 * Guarantees /v3/api-docs, /swagger-ui, and grouped APIs are accessible
 * without modifying any business logic or existing controllers.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Nested
    @DisplayName("OpenAPI 3 JSON Documentation Tests")
    class ApiDocsTests {

        @Test
        @DisplayName("GET /v3/api-docs returns HTTP 200 with valid OpenAPI 3.0 JSON specification")
        void getApiDocs_ReturnsHttp200AndValidJson() throws Exception {
            mockMvc.perform(get("/v3/api-docs")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.openapi", startsWith("3.")))
                    .andExpect(jsonPath("$.info.title").value("Course Service API"))
                    .andExpect(jsonPath("$.info.version").value("1.0.0"))
                    .andExpect(jsonPath("$.paths").isMap())
                    .andExpect(jsonPath("$.paths").isNotEmpty());
        }

        @Test
        @DisplayName("GET /v3/api-docs contains all subsystem routes without missing endpoints")
        void getApiDocs_ContainsKeyEndpoints() throws Exception {
            mockMvc.perform(get("/v3/api-docs")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    // Category Subsystem
                    .andExpect(jsonPath("$.paths['/api/v1/categories']").exists())
                    // Public Course Subsystem
                    .andExpect(jsonPath("$.paths['/api/v1/courses']").exists())
                    // Instructor Studio Subsystem
                    .andExpect(jsonPath("$.paths['/api/v1/instructor/courses']").exists())
                    // Admin Moderation Subsystem
                    .andExpect(jsonPath("$.paths['/api/v1/admin/courses/pending-review']").exists())
                    // Internal OpenFeign Subsystem
                    .andExpect(jsonPath("$.paths['/internal/courses/{id}']").exists())
                    // Health Ping
                    .andExpect(jsonPath("$.paths['/api/v1/courses/ping']").exists());
        }

        @Test
        @DisplayName("GET /v3/api-docs exposes configured JWT Bearer authentication scheme")
        void getApiDocs_ExposesSecuritySchemes() throws Exception {
            mockMvc.perform(get("/v3/api-docs")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists())
                    .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                    .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                    .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                    .andExpect(jsonPath("$.components.securitySchemes['X-User-Id']").exists())
                    .andExpect(jsonPath("$.components.securitySchemes['X-User-Roles']").exists());
        }
    }

    @Nested
    @DisplayName("Swagger UI Static Resources and Redirection Tests")
    class SwaggerUiTests {

        @Test
        @DisplayName("GET /swagger-ui.html redirects to /swagger-ui/index.html or returns HTTP 200")
        void getSwaggerUiHtml_ReturnsRedirectOrOk() throws Exception {
            mockMvc.perform(get("/swagger-ui.html"))
                    .andExpect(result -> {
                        int status = result.getResponse().getStatus();
                        org.junit.jupiter.api.Assertions.assertTrue(
                                status == 200 || status == 302,
                                "Expected HTTP 200 or 302, got: " + status
                        );
                    });
        }

        @Test
        @DisplayName("GET /swagger-ui/index.html serves the Swagger UI Single Page Application")
        void getSwaggerUiIndex_ReturnsHtmlPage() throws Exception {
            mockMvc.perform(get("/swagger-ui/index.html"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                    .andExpect(content().string(containsString("<div id=\"swagger-ui\"></div>")));
        }

        @Test
        @DisplayName("GET /v3/api-docs/swagger-config returns HTTP 200 and valid JSON configuration")
        void getSwaggerConfig_ReturnsValidConfig() throws Exception {
            mockMvc.perform(get("/v3/api-docs/swagger-config")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.configUrl").exists());
        }
    }

    @Nested
    @DisplayName("Grouped OpenAPI Definitions Tests")
    class GroupedOpenApiTests {

        @Test
        @DisplayName("GET /v3/api-docs/all returns HTTP 200 with all endpoints")
        void getAllGroupDocs_ReturnsAllPaths() throws Exception {
            mockMvc.perform(get("/v3/api-docs/all")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.paths['/api/v1/categories']").exists())
                    .andExpect(jsonPath("$.paths['/internal/courses/{id}']").exists());
        }

        @Test
        @DisplayName("GET /v3/api-docs/public returns HTTP 200 with only public endpoints")
        void getPublicGroupDocs_ReturnsFilteredPaths() throws Exception {
            mockMvc.perform(get("/v3/api-docs/public")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.paths['/api/v1/courses']").exists())
                    .andExpect(jsonPath("$.paths['/internal/courses/{id}']").doesNotExist());
        }

        @Test
        @DisplayName("GET /v3/api-docs/instructor returns HTTP 200 with only instructor endpoints")
        void getInstructorGroupDocs_ReturnsFilteredPaths() throws Exception {
            mockMvc.perform(get("/v3/api-docs/instructor")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.paths['/api/v1/instructor/courses']").exists())
                    .andExpect(jsonPath("$.paths['/internal/courses/{id}']").doesNotExist());
        }

        @Test
        @DisplayName("GET /v3/api-docs/admin returns HTTP 200 with only admin endpoints")
        void getAdminGroupDocs_ReturnsFilteredPaths() throws Exception {
            mockMvc.perform(get("/v3/api-docs/admin")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.paths['/api/v1/admin/courses/pending-review']").exists())
                    .andExpect(jsonPath("$.paths['/internal/courses/{id}']").doesNotExist());
        }

        @Test
        @DisplayName("GET /v3/api-docs/internal returns HTTP 200 with only internal endpoints")
        void getInternalGroupDocs_ReturnsFilteredPaths() throws Exception {
            mockMvc.perform(get("/v3/api-docs/internal")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.paths['/internal/courses/{id}']").exists())
                    .andExpect(jsonPath("$.paths['/api/v1/instructor/courses']").doesNotExist());
        }

        @Test
        @DisplayName("GET /v3/api-docs/nonexistent returns HTTP 404 Not Found RFC 7807 problem detail")
        void getInvalidGroupDocs_ReturnsHttp404NotFound() throws Exception {
            mockMvc.perform(get("/v3/api-docs/nonexistent")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.title").value("OpenAPI Resource Not Found"))
                    .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                    .andExpect(jsonPath("$.detail", containsString("nonexistent")))
                    .andExpect(jsonPath("$.path").value("/v3/api-docs/nonexistent"))
                    .andExpect(jsonPath("$.timestamp").exists());
        }
    }
}
