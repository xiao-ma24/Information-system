package com.ustb.research.state;

import com.ustb.research.auth.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class ResearchAccess {
    private static final Set<String> NEW_PROJECT = Set.of("id", "name", "category", "leader", "leaderId", "college",
            "dept", "status", "total", "approved", "start", "end", "progress", "stage", "platform", "abstract",
            "members", "budget", "attachments", "extensions", "createdAt", "lastReview");
    private static final Set<String> NEW_ACHIEVEMENT = Set.of("id", "title", "type", "owner", "ownerId", "college",
            "projectId", "level", "status", "stage", "date", "doi", "journal", "applicationNo", "authorizationNo",
            "registrationNo", "awardName", "awardLevel", "publisher", "isbn", "abstract", "authors", "materialCount",
            "returnReason");
    private static final Set<String> NEW_ARRIVAL = Set.of("id", "projectId", "amount", "date", "source", "voucher",
            "batch", "status", "year", "budgets");
    private static final Set<String> NEW_EXPENSE = Set.of("id", "projectId", "subject", "date", "amount", "purpose",
            "voucher", "status", "claimant", "file");
    private static final Set<String> PROCESS_SUBMISSION = Set.of("id", "projectId", "type", "content", "report",
            "outcomes", "result", "date", "applyEmpId", "changeType", "oldEndDate", "newEndDate", "newBudget",
            "newMember", "attachment");
    private static final Set<String> CLOSEOUT_SUBMISSION = Set.of("projectId", "materials", "submittedAt",
            "applyEmpId", "status", "conclusion", "opinion");
    private static final Set<String> ACHIEVEMENT_REVIEW = Set.of("status", "stage", "level", "returnReason",
            "authors", "dupOf", "inboundAt");

    private ResearchAccess() {}

    static boolean isResearchAdmin(CurrentUser user) {
        return "RESEARCH_ADMIN".equals(user.role());
    }

    static Map<String, List<Map<String, Object>>> visible(CurrentUser user,
            Map<String, List<Map<String, Object>>> state) {
        var projects = projects(state);
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        for (ResearchSection section : ResearchSection.values()) {
            result.put(section.payloadKey, rows(state, section).stream()
                    .filter(row -> canRead(user, section, row, projects)).toList());
        }
        return result;
    }

    static Map<String, Map<String, Object>> projects(Map<String, List<Map<String, Object>>> state) {
        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        rows(state, ResearchSection.PROJECTS).forEach(project -> result.put(text(project, "id"), project));
        return result;
    }

    static boolean canRead(CurrentUser user, ResearchSection section, Map<String, Object> row,
            Map<String, Map<String, Object>> projects) {
        if (isResearchAdmin(user)) return true;
        if ("TRANSFER_REVIEWER".equals(user.role())) return section == ResearchSection.ACHIEVEMENTS;
        if (section == ResearchSection.ACHIEVEMENTS) {
            return "COLLEGE_SECRETARY".equals(user.role()) ? sameCollege(user, row)
                    : "TEACHER".equals(user.role()) && (owns(user, row, "ownerId") || includes(user, row, "authors"));
        }
        Map<String, Object> project = section == ResearchSection.PROJECTS ? row : projects.get(text(row, "projectId"));
        if (project == null) return false;
        return "COLLEGE_SECRETARY".equals(user.role()) ? sameCollege(user, project)
                : "TEACHER".equals(user.role()) && (owns(user, project, "leaderId") || includes(user, project, "members"));
    }

    static void authorize(CurrentUser user, ResearchSection section, Map<String, Object> prior,
            Map<String, Object> next, Map<String, Map<String, Object>> projects,
            Map<String, List<Map<String, Object>>> submitted, Map<String, List<Map<String, Object>>> stored) {
        require(canRead(user, section, next, projects));
        switch (user.role()) {
            case "TEACHER" -> authorizeTeacher(user, section, prior, next, projects, submitted, stored);
            case "COLLEGE_SECRETARY" -> authorizeCollege(section, prior, next);
            case "RESEARCH_ADMIN" -> authorizeResearch(section, prior, next, projects, stored);
            case "TRANSFER_REVIEWER" -> {
                require(section == ResearchSection.ACHIEVEMENTS && prior != null);
                onlyFields(prior, next, ACHIEVEMENT_REVIEW);
            }
            default -> require(false);
        }
    }

    private static void authorizeTeacher(CurrentUser user, ResearchSection section, Map<String, Object> prior,
            Map<String, Object> next, Map<String, Map<String, Object>> projects,
            Map<String, List<Map<String, Object>>> submitted, Map<String, List<Map<String, Object>>> stored) {
        String projectId = text(next, "projectId");
        Map<String, Object> project = projects.getOrDefault(projectId, Map.of());
        switch (section) {
            case PROJECTS -> {
                if (prior == null) {
                    onlyFields(Map.of(), next, NEW_PROJECT);
                    require(owns(user, next, "leaderId") && sameCollege(user, next) && includes(user, next, "members")
                            && user.name().equals(text(next, "leader")));
                    require("10".equals(text(next, "status")) && "学院初审".equals(text(next, "stage"))
                            && money(next, "approved").signum() == 0 && money(next, "progress").signum() == 0
                            && money(next, "extensions").signum() == 0 && text(next, "lastReview").isBlank());
                    require(money(next, "total").signum() > 0 && !text(next, "name").isBlank()
                            && !list(next.get("attachments")).isEmpty());
                    balancedBudget(next, "budget", money(next, "total"));
                } else {
                    onlyFields(prior, next, Set.of("stage", "lastReview"));
                    require("20".equals(text(prior, "status")));
                    String stage = text(next, "stage");
                    String id = text(next, "id");
                    boolean linked = switch (stage) {
                        case "中期检查待审核" -> hasSubmission(submitted, ResearchSection.PROCESS, user, id, Set.of("01"));
                        case "变更审批中" -> hasSubmission(submitted, ResearchSection.PROCESS, user, id, Set.of("02", "03"));
                        case "结题材料待审核" -> hasSubmission(submitted, ResearchSection.CLOSEOUTS, user, id, Set.of());
                        default -> false;
                    };
                    require(linked);
                    if (!Objects.equals(prior.get("lastReview"), next.get("lastReview"))) {
                        require("变更审批中".equals(stage)
                                && "变更申请已提交，待科研院审批".equals(text(next, "lastReview")));
                    }
                }
            }
            case ACHIEVEMENTS -> {
                require(prior == null && owns(user, next, "ownerId") && sameCollege(user, next)
                        && user.name().equals(text(next, "owner")));
                onlyFields(Map.of(), next, NEW_ACHIEVEMENT);
                require("0".equals(text(next, "status")) && "学院初审".equals(text(next, "stage"))
                        && text(next, "level").isBlank() && !text(next, "title").isBlank());
                require(projectId.isBlank() || (!project.isEmpty() && canRead(user, ResearchSection.PROJECTS, project, projects)));
            }
            case ARRIVALS -> {
                require(prior != null && owns(user, project, "leaderId")
                        && "0".equals(text(prior, "status")) && "1".equals(text(next, "status")));
                onlyFields(prior, next, Set.of("status", "budgets"));
                balancedBudget(next, "budgets", money(prior, "amount"));
            }
            case EXPENSES -> {
                require(prior == null && "20".equals(text(project, "status")) && "1".equals(text(next, "status")));
                onlyFields(Map.of(), next, NEW_EXPENSE);
                require(user.name().equals(text(next, "claimant")) && text(next, "purpose").length() >= 10);
                requireNewVoucher(stored, section, next);
                require(money(next, "amount").compareTo(availableFunds(project, stored, next)) <= 0);
            }
            case PROCESS -> {
                require("20".equals(text(project, "status")) && owns(user, next, "applyEmpId")
                        && "0".equals(text(next, "result")) && Set.of("01", "02", "03").contains(text(next, "type")));
                if (prior != null) {
                    require(owns(user, prior, "applyEmpId") && "0".equals(text(prior, "result"))
                            && "01".equals(text(prior, "type")) && "01".equals(text(next, "type")));
                    onlyFields(prior, next, Set.of("report", "outcomes", "date", "content"));
                } else {
                    onlyFields(Map.of(), next, PROCESS_SUBMISSION);
                }
            }
            case CLOSEOUTS -> {
                require("20".equals(text(project, "status")) && owns(user, next, "applyEmpId")
                        && "pending".equals(text(next, "status")) && text(next, "conclusion").isBlank()
                        && text(next, "opinion").isBlank());
                onlyFields(prior == null ? Map.of() : prior, next, CLOSEOUT_SUBMISSION);
                if (prior != null) {
                    require(Set.of("pending", "returned").contains(text(prior, "status"))
                            && (owns(user, prior, "applyEmpId") || owns(user, project, "leaderId")));
                }
                require(next.get("materials") instanceof Map<?, ?> materials
                        && Set.of("report", "outcomes", "final").stream()
                            .allMatch(key -> materials.get(key) instanceof String name && !name.isBlank()));
            }
        }
    }

    private static void authorizeCollege(ResearchSection section, Map<String, Object> prior, Map<String, Object> next) {
        require(prior != null);
        if (section == ResearchSection.PROJECTS) {
            onlyFields(prior, next, Set.of("stage", "lastReview"));
            require("10".equals(text(prior, "status")) && "学院初审".equals(text(prior, "stage"))
                    && Set.of("科研院复审", "退回补正").contains(text(next, "stage")));
        } else if (section == ResearchSection.ACHIEVEMENTS) {
            onlyFields(prior, next, Set.of("status", "stage", "returnReason"));
            require("0".equals(text(prior, "status")) && "学院初审".equals(text(prior, "stage")));
            require(("0".equals(text(next, "status")) && "科研院复核".equals(text(next, "stage")))
                    || ("2".equals(text(next, "status")) && "已退回".equals(text(next, "stage"))
                        && !text(next, "returnReason").isBlank()));
        } else {
            require(false);
        }
    }

    private static void authorizeResearch(ResearchSection section, Map<String, Object> prior, Map<String, Object> next,
            Map<String, Map<String, Object>> projects, Map<String, List<Map<String, Object>>> stored) {
        if (prior == null) {
            require(section == ResearchSection.ARRIVALS && "0".equals(text(next, "status"))
                    && "20".equals(text(projects.getOrDefault(text(next, "projectId"), Map.of()), "status")));
            onlyFields(Map.of(), next, NEW_ARRIVAL);
            requireNewVoucher(stored, section, next);
            balancedBudget(next, "budgets", money(next, "amount"));
            return;
        }
        Set<String> reviewFields = switch (section) {
            case PROJECTS -> Set.of("status", "stage", "approved", "approvedDate", "budget", "progress", "lastReview",
                    "end", "extensions", "closeStatus", "members");
            case ACHIEVEMENTS -> ACHIEVEMENT_REVIEW;
            case ARRIVALS -> Set.of("status", "postedAt", "budgets");
            case EXPENSES -> Set.of("status");
            case PROCESS -> Set.of("result", "reviewOpinion", "reviewedAt", "reviewer");
            case CLOSEOUTS -> Set.of("status", "conclusion", "opinion", "reviewedAt", "reviewer");
        };
        onlyFields(prior, next, reviewFields);
    }

    private static boolean hasSubmission(Map<String, List<Map<String, Object>>> submitted, ResearchSection section,
            CurrentUser user, String projectId, Set<String> types) {
        return rows(submitted, section).stream().anyMatch(row -> projectId.equals(text(row, "projectId"))
                && owns(user, row, "applyEmpId") && (section == ResearchSection.CLOSEOUTS
                        ? "pending".equals(text(row, "status"))
                        : "0".equals(text(row, "result")) && types.contains(text(row, "type"))));
    }

    private static BigDecimal availableFunds(Map<String, Object> project,
            Map<String, List<Map<String, Object>>> state, Map<String, Object> expense) {
        String projectId = text(expense, "projectId");
        String subject = text(expense, "subject");
        BigDecimal available = list(project.get("budget")).stream()
                .filter(item -> item instanceof Map<?, ?> line && subject.equals(text(line, "code")))
                .map(item -> money((Map<?, ?>) item, "amount")).findFirst().orElse(BigDecimal.ZERO);
        BigDecimal reserved = rows(state, ResearchSection.EXPENSES).stream()
                .filter(row -> projectId.equals(text(row, "projectId")) && subject.equals(text(row, "subject"))
                        && !"4".equals(text(row, "status")))
                .map(row -> money(row, "amount")).reduce(BigDecimal.ZERO, BigDecimal::add);
        return available.subtract(reserved);
    }

    private static void requireNewVoucher(Map<String, List<Map<String, Object>>> state, ResearchSection section,
            Map<String, Object> next) {
        String voucher = text(next, "voucher");
        require(!voucher.isBlank() && money(next, "amount").signum() > 0);
        require(rows(state, section).stream().noneMatch(row -> voucher.equals(text(row, "voucher"))
                && (section == ResearchSection.EXPENSES || text(next, "batch").equals(text(row, "batch")))));
    }

    private static void balancedBudget(Map<String, Object> row, String field, BigDecimal total) {
        BigDecimal sum = BigDecimal.ZERO;
        Set<String> codes = new java.util.HashSet<>();
        for (Object item : list(row.get(field))) {
            require(item instanceof Map<?, ?>);
            var line = (Map<?, ?>) item;
            BigDecimal amount = money(line, "amount");
            String code = text(line, "code");
            require(amount.signum() >= 0 && !code.isBlank() && codes.add(code));
            sum = sum.add(amount);
        }
        require(total.signum() > 0 && sum.compareTo(total) == 0);
    }

    private static void onlyFields(Map<String, Object> prior, Map<String, Object> next, Set<String> allowed) {
        var changed = Stream.concat(prior.keySet().stream(), next.keySet().stream())
                .filter(field -> !Objects.equals(prior.get(field), next.get(field))
                        || prior.containsKey(field) != next.containsKey(field))
                .collect(Collectors.toSet());
        require(allowed.containsAll(changed));
    }

    private static boolean sameCollege(CurrentUser user, Map<?, ?> row) {
        return !user.college().isBlank() && user.college().equals(text(row, "college"));
    }

    private static boolean owns(CurrentUser user, Map<?, ?> row, String field) {
        return user.businessId().equals(text(row, field));
    }

    private static boolean includes(CurrentUser user, Map<?, ?> row, String field) {
        return list(row.get(field)).stream().anyMatch(item -> item instanceof Map<?, ?> entry && owns(user, entry, "empId"));
    }

    private static List<?> list(Object value) {
        return value instanceof List<?> items ? items : List.of();
    }

    static List<Map<String, Object>> rows(Map<String, List<Map<String, Object>>> state, ResearchSection section) {
        return state.getOrDefault(section.payloadKey, List.of());
    }

    static String text(Map<?, ?> row, String field) {
        Object value = row.get(field);
        return value == null ? "" : value.toString();
    }

    private static BigDecimal money(Map<?, ?> row, String field) {
        String value = text(row, field);
        return value.isBlank() ? BigDecimal.ZERO : new BigDecimal(value);
    }

    static void require(boolean allowed) {
        if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "当前身份或数据状态不允许保存该操作");
    }
}
