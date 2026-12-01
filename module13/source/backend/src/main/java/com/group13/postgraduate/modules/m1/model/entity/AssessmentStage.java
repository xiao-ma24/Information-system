package com.group13.postgraduate.modules.m1.model.entity;

import java.util.Set;
import com.group13.postgraduate.common.api.ApiException;
import org.springframework.http.HttpStatus;

/** 开题与中期共用办理流程，阶段及必交材料始终由后端决定。 */
public enum AssessmentStage {
    PROPOSAL("proposal", "M103", Set.of("REPORT", "LITERATURE")),
    MIDTERM("midterm", "M104", Set.of("REPORT"));
    private final String path;
    private final String code;
    private final Set<String> requiredKinds;
    AssessmentStage(String path, String code, Set<String> kinds) {
        this.path=path; this.code=code; this.requiredKinds=kinds;
    }
    public String code() { return code; }
    public Set<String> requiredKinds() { return requiredKinds; }
    public boolean accepts(String kind) { return requiredKinds.contains(kind) || "SUPPORTING".equals(kind); }
    public static AssessmentStage fromPath(String path) {
        for (var stage : values()) if (stage.path.equals(path)) return stage;
        throw new ApiException(HttpStatus.NOT_FOUND,"ASSESSMENT_STAGE_NOT_FOUND","未找到该考核事项");
    }
}
