package com.group13.postgraduate.modules.m4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.BusinessModule;
import com.group13.postgraduate.common.auth.CurrentUser;
import com.group13.postgraduate.common.auth.CurrentUserService;
import com.group13.postgraduate.common.auth.ManagementScope;
import com.group13.postgraduate.common.auth.Role;
import com.group13.postgraduate.modules.m4.model.dto.MasterRetestRequests;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication.ReviewStatus;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestScore;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestScore.RetestResult;
import com.group13.postgraduate.modules.m4.repository.JdbcMasterRetestRepository;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import com.group13.postgraduate.modules.m4.service.impl.MasterRetestServiceImpl;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

class MasterRetestServiceTest {
    private static final long APPLICATION_ID = 74005001;
    private static final ManagementScope SCOPE = new ManagementScope(BusinessModule.M4, "SEM", "2024");
    private final CurrentUserService users = mock(CurrentUserService.class);
    private final JdbcMasterRetestRepository records = mock(JdbcMasterRetestRepository.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final MasterRetestServiceImpl service = new MasterRetestServiceImpl(
            new M4WorkflowStore(jdbc, mock(DataSource.class), users), records);

    @Test
    void rejectsWrongBatchBeforeLoadingRecords() {
        allowAdmin();
        var error = assertThrows(ApiException.class, () -> service.list("SEM", "2025"));
        assertThat(error.status()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(records);
    }

    @Test
    void rejectsStudentEvenWithAnM4Scope() {
        when(users.current()).thenReturn(new CurrentUser("student", Role.STUDENT, "student-id",
                Set.of(), Set.of(SCOPE)));
        var error = assertThrows(ApiException.class, () -> service.list("SEM", "2024"));
        assertThat(error.status()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(records);
    }

    @Test
    void rejectsScoreWithManagementScopeButWithoutScorePermission() {
        allowAdmin();
        var error = assertThrows(ApiException.class,
                () -> service.recordScore("SEM", "2024", APPLICATION_ID, score(0, "82")));
        assertThat(error.status()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(records);
    }

    @Test
    void rejectsScoreWhenEligibilityIsPending() {
        allowAdmin();
        stubTransaction(ReviewStatus.PENDING, true);
        var error = assertThrows(ApiException.class,
                () -> service.recordScore("SEM", "2024", APPLICATION_ID, score(0, "82")));
        assertThat(error.status()).isEqualTo(HttpStatus.CONFLICT);
        verify(records, never()).recordScore(anyLong(), anyInt(), any(), anyString());
    }

    @Test
    void repeatsSameScoreWithoutCreatingAnotherVersion() {
        allowAdmin();
        stubTransaction(ReviewStatus.PASSED, true);
        var current = new MasterRetestScore(1, new BigDecimal("332.00"), "mock-source",
                new BigDecimal("82.00"), RetestResult.QUALIFIED, "admin", null);
        when(records.scores(APPLICATION_ID)).thenReturn(List.of(current));
        var result = service.recordScore("SEM", "2024", APPLICATION_ID, score(0, "82"));
        assertThat(result.scores()).containsExactly(current);
        verify(records, never()).recordScore(anyLong(), anyInt(), any(), anyString());
    }

    private void allowAdmin() {
        when(users.current()).thenReturn(new CurrentUser("admin", Role.ADMIN, "admin-id", Set.of(), Set.of(SCOPE)));
    }

    private void stubTransaction(ReviewStatus reviewStatus, boolean catalogReady) {
        when(jdbc.queryForList(anyString(), eq("admin"), eq("SEM"), eq("2024"), eq("MASTER_SCORE")))
                .thenReturn(List.of(Map.of("operation_code", "MASTER_SCORE")));
        when(records.inTransaction(any())).thenAnswer(invocation ->
                invocation.<Supplier<?>>getArgument(0).get());
        when(records.find(SCOPE, APPLICATION_ID, true))
                .thenReturn(Optional.of(new MasterRetestApplication(APPLICATION_ID, "mock-candidate", "mock-app",
                        2024, "SEM", "2024", "mock-major", "模拟专业", "MASTER_FIRST", null,
                        catalogReady, reviewStatus, null, null, null)));
    }

    private static MasterRetestRequests.Score score(int version, String value) {
        return new MasterRetestRequests.Score(version, new BigDecimal("332"), "mock-source",
                new BigDecimal(value), RetestResult.QUALIFIED);
    }
}
