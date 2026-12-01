package com.group13.postgraduate.common.auth;

// 实现必须查询已生效的可信指导关系，不能采用浏览器传入的导师编号。
public interface GuidanceRelationshipService {
    boolean isActiveSupervisor(String teacherId, String studentId);
}
