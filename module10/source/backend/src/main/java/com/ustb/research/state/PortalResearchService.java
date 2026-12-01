package com.ustb.research.state;

import com.ustb.research.auth.CurrentUser;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Profile("!standalone")
public class PortalResearchService {
    private final ResearchStateService repository;
    private final JdbcTemplate jdbc;

    public PortalResearchService(ResearchStateService repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    public record Snapshot(long revision, Map<String, List<Map<String, Object>>> state) {
        public String etag() {
            return PortalResearchService.etag(revision);
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Snapshot read(CurrentUser user) {
        long revision = revision(false);
        return new Snapshot(revision, ResearchAccess.visible(user, repository.load()));
    }

    @Transactional
    public String save(CurrentUser user, String expected, Map<String, List<Map<String, Object>>> submitted) {
        if (expected == null) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED, "请先读取科研数据版本");
        }
        Set<String> keys = Stream.of(ResearchSection.values())
                .map(section -> section.payloadKey).collect(Collectors.toSet());
        if (!submitted.keySet().equals(keys)) {
            throw badRequest("科研数据分组不完整");
        }

        long revision = revision(true);
        if (!etag(revision).equals(expected)) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED, "科研数据已更新，请刷新后重新保存");
        }

        Map<String, List<Map<String, Object>>> stored = repository.load();
        Map<String, Map<String, Object>> projects = ResearchAccess.projects(stored);
        boolean changed = false;
        for (ResearchSection section : ResearchSection.values()) {
            List<Map<String, Object>> storedRows = stored.get(section.payloadKey);
            Map<String, Map<String, Object>> index = new LinkedHashMap<>();
            for (Map<String, Object> row : storedRows) {
                index.put(ResearchAccess.text(row, section.identityField), row);
            }
            List<Map<String, Object>> submittedRows = submitted.get(section.payloadKey);
            if (submittedRows == null) throw badRequest("业务分组必须是列表");
            Set<String> seen = new HashSet<>();
            for (Map<String, Object> next : submittedRows) {
                if (next == null) throw badRequest("业务记录不能为空");
                String id = ResearchAccess.text(next, section.identityField);
                if (id.isBlank() || id.length() > 64 || !seen.add(id)) {
                    throw badRequest("业务编号为空、重复或超长");
                }
                Map<String, Object> prior = index.get(id);
                if (prior != null) {
                    ResearchAccess.require(ResearchAccess.canRead(user, section, prior, projects));
                    if (prior.equals(next)) continue;
                }

                ResearchAccess.authorize(user, section, prior, next, projects, submitted, stored);
                repository.apply(section, next, prior != null, user.businessId());
                if (prior != null) storedRows.remove(prior);
                storedRows.add(next);
                if (section == ResearchSection.PROJECTS) projects.put(id, next);
                changed = true;
            }
        }
        // A scoped browser snapshot may omit records. Only named rows are written.
        if (changed) {
            jdbc.update("UPDATE m10_state_revision SET revision = revision + 1 WHERE id = 1");
            revision++;
        }
        return etag(revision);
    }

    private Long revision(boolean lock) {
        return jdbc.queryForObject("SELECT revision FROM m10_state_revision WHERE id = 1"
                + (lock ? " FOR UPDATE" : ""), Long.class);
    }

    private static String etag(long revision) {
        return "\"" + revision + "\"";
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
