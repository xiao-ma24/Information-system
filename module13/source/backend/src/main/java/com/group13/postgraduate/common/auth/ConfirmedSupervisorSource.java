package com.group13.postgraduate.common.auth;

import java.util.Optional;

/** 业务确认后的指导关系；无确认结果时继续使用既有身份适配器的关系。 */
public interface ConfirmedSupervisorSource {
    Optional<String> findForStudent(String studentId);
}
