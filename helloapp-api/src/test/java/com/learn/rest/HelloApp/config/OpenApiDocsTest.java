package com.learn.rest.HelloApp.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies the generated OpenAPI spec and Swagger UI are served behind Basic auth and describe the Employee endpoints.
 *
 * @author viku.agent
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocsTest {

    private static final String EMPLOYEES = "/api/v1/employees";
    private static final String EMPLOYEE_BY_ID = "/api/v1/employees/{id}";

    @Autowired
    private MockMvc mockMvc;

    @Value("${spring.security.user.name}")
    private String username;

    @Value("${spring.security.user.password}")
    private String password;

    private String basicAuth() {
        return "Basic " + HttpHeaders.encodeBasicAuth(username, password, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("GET /v3/api-docs requires authentication")
    void apiDocsRequireAuth() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /v3/api-docs lists every Employee operation")
    void apiDocsDescribeEmployeeEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.AUTHORIZATION, basicAuth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("HelloApp Employee API"))
                .andExpect(jsonPath("$.paths['" + EMPLOYEES + "'].get").exists())
                .andExpect(jsonPath("$.paths['" + EMPLOYEES + "'].post").exists())
                .andExpect(jsonPath("$.paths['" + EMPLOYEE_BY_ID + "'].get").exists())
                .andExpect(jsonPath("$.paths['" + EMPLOYEE_BY_ID + "'].put").exists())
                .andExpect(jsonPath("$.paths['" + EMPLOYEE_BY_ID + "'].patch").exists())
                .andExpect(jsonPath("$.paths['" + EMPLOYEE_BY_ID + "'].delete").exists())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"));
    }

    @Test
    @DisplayName("List operation exposes active, page, size and sort as query parameters")
    void listOperationExposesPagingParameters() throws Exception {
        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.AUTHORIZATION, basicAuth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + EMPLOYEES + "'].get.parameters[*].name")
                        .value(hasItems("active", "page", "size", "sort")));
    }

    @Test
    @DisplayName("Employee schema documents the read-only and validated fields")
    void employeeSchemaIsDocumented() throws Exception {
        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.AUTHORIZATION, basicAuth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.Employee.properties.isActive").value(notNullValue()))
                .andExpect(jsonPath("$.components.schemas.Employee.properties.id.readOnly").value(true))
                .andExpect(jsonPath("$.components.schemas.Employee.required").value(hasItems("name", "email")));
    }

    @Test
    @DisplayName("Swagger UI is served to authenticated users and requires authentication")
    void swaggerUiIsServed() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/swagger-ui/index.html").header(HttpHeaders.AUTHORIZATION, basicAuth()))
                .andExpect(status().isOk());
    }
}
