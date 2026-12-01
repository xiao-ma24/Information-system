package cn.ustb.lib.common;

// Unified "current user" entry per the DBA integration note. role: reader | staff | admin.
public record CurrentUser(String userId, String role, String businessId) {
}
