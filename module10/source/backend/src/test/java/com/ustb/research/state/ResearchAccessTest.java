package com.ustb.research.state;

import com.ustb.research.auth.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.ustb.research.state.ResearchSection.ACHIEVEMENTS;
import static com.ustb.research.state.ResearchSection.EXPENSES;
import static com.ustb.research.state.ResearchSection.PROJECTS;
import static org.junit.jupiter.api.Assertions.*;

class ResearchAccessTest {
    private final CurrentUser teacher = new CurrentUser("teacher", "TEACHER", "T1", "甲", "学院甲", "");
    private final CurrentUser college = new CurrentUser("college", "COLLEGE_SECRETARY", "C1", "秘书", "学院甲", "");
    private final CurrentUser transfer = new CurrentUser("transfer", "TRANSFER_REVIEWER", "S1", "科转院", "科转院", "");

    private final Map<String, Object> ownProject = Map.of("id", "P1", "leaderId", "T1", "college", "学院甲",
            "status", 20, "members", List.of(), "budget", List.of(Map.of("code", "02", "amount", 120)));
    private final Map<String, Object> otherProject = Map.of("id", "P2", "leaderId", "T2", "college", "学院乙",
            "status", 20, "members", List.of());
    private final Map<String, Object> submittedAchievement = Map.of("id", "A1", "ownerId", "T1",
            "college", "学院甲", "status", 0, "stage", "学院初审");

    @Test
    void eachRoleGetsItsOwnDataProjection() {
        var jointProject = changed(otherProject, "members", List.of(Map.of("empId", "T1")));
        Map<String, List<Map<String, Object>>> data = Map.of(
                "projects", List.of(ownProject, jointProject),
                "achievements", List.of(submittedAchievement),
                "arrivals", List.of(Map.of("id", "D1", "projectId", "P1"), Map.of("id", "D2", "projectId", "P2")));
        assertEquals(2, ResearchAccess.visible(teacher, data).get("projects").size());
        assertEquals(List.of(ownProject), ResearchAccess.visible(college, data).get("projects"));
        assertEquals(1, ResearchAccess.visible(college, data).get("arrivals").size());
        assertEquals(List.of(submittedAchievement), ResearchAccess.visible(transfer, data).get("achievements"));
        assertTrue(ResearchAccess.visible(transfer, data).get("projects").isEmpty());
        assertTrue(ResearchAccess.visible(transfer, data).get("arrivals").isEmpty());
    }

    @Test
    void collegeCanReviewItsInitialApplication() {
        var pending = changed(changed(ownProject, "status", 10), "stage", "学院初审");
        var data = Map.of("projects", List.of(pending));
        var projects = ResearchAccess.projects(data);
        var reviewed = changed(pending, "stage", "科研院复审");
        assertDoesNotThrow(() -> ResearchAccess.authorize(college, PROJECTS, pending, reviewed, projects, data, data));
        assertThrows(ResponseStatusException.class, () -> ResearchAccess.authorize(college, PROJECTS, pending,
                changed(reviewed, "approved", 500), projects, data, data));
    }

    @Test
    void aTeacherCannotChangeOwnershipOrAdvanceAnApproval() {
        var data = Map.of("projects", List.of(ownProject, otherProject));
        var projects = ResearchAccess.projects(data);
        assertThrows(ResponseStatusException.class, () -> ResearchAccess.authorize(teacher, PROJECTS,
                ownProject, changed(ownProject, "leaderId", "T2"), projects, data, data));
        assertThrows(ResponseStatusException.class, () -> ResearchAccess.authorize(teacher, ACHIEVEMENTS,
                submittedAchievement, changed(submittedAchievement, "status", 1), projects, data, data));
    }

    @Test
    void subjectBudgetLimitsAnExpenseSubmission() {
        Map<String, List<Map<String, Object>>> data = Map.of(
                "projects", List.of(ownProject),
                "expenses", List.of(Map.of("id", "E1", "projectId", "P1", "status", 1, "subject", "02",
                        "amount", 20, "voucher", "原凭证")));
        var projects = ResearchAccess.projects(data);
        var expense = Map.<String, Object>of("id", "E2", "projectId", "P1", "status", 1, "subject", "02",
                "amount", 80, "voucher", "新凭证", "claimant", "甲", "purpose", "科研项目试验材料和样品运输");
        assertDoesNotThrow(() -> ResearchAccess.authorize(teacher, EXPENSES, null, expense, projects, data, data));
        assertThrows(ResponseStatusException.class, () -> ResearchAccess.authorize(teacher, EXPENSES, null,
                changed(expense, "amount", 101), projects, data, data));
        assertThrows(ResponseStatusException.class, () -> ResearchAccess.authorize(teacher, EXPENSES, null,
                changed(expense, "voucher", "原凭证"), projects, data, data));
    }

    @Test
    void transferReviewLeavesProjectDataAndAchievementOwnershipScoped() {
        Map<String, List<Map<String, Object>>> data = Map.of("projects", List.of(ownProject));
        var projects = ResearchAccess.projects(data);
        assertThrows(ResponseStatusException.class, () -> ResearchAccess.authorize(transfer, PROJECTS,
                ownProject, changed(ownProject, "stage", "已结题"), projects, data, data));
        assertDoesNotThrow(() -> ResearchAccess.authorize(transfer, ACHIEVEMENTS, submittedAchievement,
                changed(submittedAchievement, "stage", "成果认定"), projects, data, data));
        assertThrows(ResponseStatusException.class, () -> ResearchAccess.authorize(transfer, ACHIEVEMENTS,
                submittedAchievement, changed(submittedAchievement, "ownerId", "T2"), projects, data, data));
    }

    private static Map<String, Object> changed(Map<String, Object> row, String field, Object value) {
        var updated = new LinkedHashMap<>(row);
        updated.put(field, value);
        return updated;
    }
}
