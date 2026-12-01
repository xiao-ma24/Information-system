package com.group13.postgraduate;

import java.util.List;
import java.util.Set;

import com.group13.postgraduate.common.auth.CurrentUser;
import com.group13.postgraduate.common.auth.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.springframework.http.MediaType;

@SpringBootTest
@AutoConfigureMockMvc
class CommonApiTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void unconfiguredAccountStoreDoesNotCreateFallbackAccounts() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"anything\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ACCOUNT_STORE_UNAVAILABLE"));
    }

    @Test
    void anonymousRequestGetsJson401WithoutLoginRedirect() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void browserCannotChooseIdentityThroughHeadersOrParameters() throws Exception {
        mvc.perform(get("/api/auth/me").header("X-User-Id", "admin")
                        .header("X-Role", "ADMIN").param("role", "ADMIN").param("businessId", "anyone"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousModificationAlsoGets401() throws Exception {
        mvc.perform(post("/api/scaffold/m1/plans/preview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void currentUserComesFromTrustedSecurityContext() throws Exception {
        var user = new CurrentUser("account-a", Role.STUDENT, "M202441093", Set.of(), Set.of());
        mvc.perform(get("/api/auth/me").with(authentication(
                        UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value("account-a"))
                .andExpect(jsonPath("$.data.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.businessId").value("M202441093"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void unsupportedPrincipalDoesNotBecomeABusinessIdentity() throws Exception {
        mvc.perform(get("/api/auth/me").with(authentication(
                        UsernamePasswordAuthenticationToken.authenticated("unmapped-user", null, List.of()))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void csrfEndpointCreatesSessionAndReturnsTokenWithoutAnAccount() throws Exception {
        mvc.perform(get("/api/auth/csrf").session(new MockHttpSession()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.headerName").value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }

    @Test
    void exampleIsUnavailableUnlessProfileIsEnabled() throws Exception {
        var user = new CurrentUser("account-a", Role.STUDENT, "M202441093", Set.of(), Set.of());
        mvc.perform(get("/api/scaffold/m1/plans/example-plan-a").with(authentication(
                        UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
