package com.group13.postgraduate;

import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.auth.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("in-memory")
@Import(TrainingPlanTest.FailureConfiguration.class)
class TrainingPlanTest {
    private static final String PLAN = "/api/scaffold/m1/plans/example-plan-a";
    private static final String PREVIEW = "/api/scaffold/m1/plans/preview";
    private static final String INPUT = """
            {"studentId":"M202441093","unitId":"SEM","batchId":"2024",
             "title":"虚构计划预览","requiredCredits":30}
            """;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;

    private static RequestPostProcessor as(Role role, String id) {
        return as(role, id, Set.of(Permission.TRAINING_PLAN_READ, Permission.TRAINING_PLAN_PREVIEW),
                Set.of(new ManagementScope(BusinessModule.M1, "SEM", "2024")));
    }

    private static RequestPostProcessor as(Role role, String id, Set<Permission> permissions,
            Set<ManagementScope> scopes) {
        var user = new CurrentUser("account-" + id, role, id, permissions, scopes);
        return authentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }

    @Test
    void studentCanReadOwnRecordButNotAnotherStudentsRecord() throws Exception {
        mvc.perform(get(PLAN).with(as(Role.STUDENT, "M202441093")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentId").value("M202441093"))
                .andExpect(jsonPath("$.data.persisted").value(false));
        mvc.perform(get(PLAN).with(as(Role.STUDENT, "M202441094")))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherMustHaveEffectiveGuidanceRelationship() throws Exception {
        mvc.perform(get(PLAN).with(as(Role.TEACHER, "E202600001")))
                .andExpect(status().isOk());
        mvc.perform(get(PLAN).with(as(Role.TEACHER, "E202600003")))
                .andExpect(status().isForbidden());
    }

    @Test
    void browserParametersCannotChangeStoredOwnership() throws Exception {
        mvc.perform(get(PLAN).with(as(Role.STUDENT, "M202441094"))
                        .param("studentId", "M202441094").param("unitId", "OTHER_COLLEGE"))
                .andExpect(status().isForbidden());
    }

    @Test
    void correctIdentityWithoutOperationPermissionIsRejected() throws Exception {
        mvc.perform(get(PLAN).with(as(Role.STUDENT, "M202441093", Set.of(), Set.of())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void scopedAdministratorCanReadAuthorizedRecord() throws Exception {
        mvc.perform(get(PLAN).with(as(Role.ADMIN, "admin-a"))).andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource({"M2,SEM,2024", "M1,OTHER_COLLEGE,2024", "M1,SEM,2025"})
    void administratorScopeMustMatchModuleUnitAndBatch(BusinessModule module, String unit, String batch)
            throws Exception {
        mvc.perform(get(PLAN).with(as(Role.ADMIN, "admin-a", Set.of(Permission.TRAINING_PLAN_READ),
                        Set.of(new ManagementScope(module, unit, batch)))))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorHasNoImplicitGlobalScope() throws Exception {
        mvc.perform(get(PLAN).with(as(Role.ADMIN, "admin-a", Set.of(Permission.TRAINING_PLAN_READ), Set.of())))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingRecordReturnsStructured404() throws Exception {
        mvc.perform(get("/api/scaffold/m1/plans/missing").with(as(Role.ADMIN, "admin-a")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @ParameterizedTest
    @CsvSource({"STUDENT,M202441093", "TEACHER,E202600001"})
    void nonAdministratorCannotCreatePreviewEvenWithPermission(Role role, String id) throws Exception {
        mvc.perform(post(PREVIEW).with(as(role, id)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorCanPreviewButDoesNotPersistAPlan() throws Exception {
        mvc.perform(post(PREVIEW).with(as(Role.ADMIN, "admin-a")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.source").value("SCAFFOLD_EXAMPLE"))
                .andExpect(jsonPath("$.data.persisted").value(false));
        mvc.perform(get(PLAN).with(as(Role.ADMIN, "admin-a")))
                .andExpect(jsonPath("$.data.title").value("小明同学个人培养计划"));
    }

    @Test
    void administratorCannotPreviewOutsideAuthorizedScope() throws Exception {
        mvc.perform(post(PREVIEW).with(as(Role.ADMIN, "admin-a")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INPUT.replace("SEM", "OTHER_COLLEGE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void validationReturnsFieldErrorsWithoutEchoingInput() throws Exception {
        mvc.perform(post(PREVIEW).with(as(Role.ADMIN, "admin-a")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INPUT.replace("虚构计划预览", "").replace(":30", ":0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.title").isNotEmpty())
                .andExpect(jsonPath("$.errors.requiredCredits").isNotEmpty())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void malformedJsonIsSanitized() throws Exception {
        mvc.perform(post(PREVIEW).with(as(Role.ADMIN, "admin-a")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{broken"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(content().string(not(containsString("JsonParseException"))));
    }

    @Test
    void unsupportedMethodAndMediaTypeUseSameErrorFormat() throws Exception {
        mvc.perform(put(PLAN).with(as(Role.ADMIN, "admin-a")).with(csrf()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        mvc.perform(post(PREVIEW).with(as(Role.ADMIN, "admin-a")).with(csrf())
                        .contentType(MediaType.TEXT_PLAIN).content(INPUT))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void authenticatedModificationWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post(PREVIEW).with(as(Role.ADMIN, "admin-a"))
                        .contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }

    @Test
    void realCsrfEndpointTokenWorksWithSameSession() throws Exception {
        var session = new MockHttpSession();
        var response = mvc.perform(get("/api/auth/csrf").session(session)).andReturn().getResponse();
        var token = mapper.readTree(response.getContentAsString()).path("data").path("token").asText();
        mvc.perform(post(PREVIEW).session(session).with(as(Role.ADMIN, "admin-a"))
                        .header("X-CSRF-TOKEN", token).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isOk());
    }

    @Test
    void unexpectedExceptionDoesNotExposeInternalDetails() throws Exception {
        mvc.perform(get("/api/test/failure").with(as(Role.ADMIN, "admin-a")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("internal-test-detail"))))
                .andExpect(jsonPath("$.stackTrace").doesNotExist());
    }

    @TestConfiguration
    static class FailureConfiguration {
        @Bean
        FailureController failureController() { return new FailureController(); }
    }

    @RestController
    static class FailureController {
        @GetMapping("/api/test/failure")
        Object fail() { throw new IllegalStateException("internal-test-detail"); }
    }
}
