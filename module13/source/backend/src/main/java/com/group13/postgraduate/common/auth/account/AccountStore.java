package com.group13.postgraduate.common.auth.account;

import java.util.Optional;

public interface AccountStore {
    Optional<AccountRecord> findByUsername(String username);
    Optional<AccountRecord> findByUserId(String userId);
    boolean isActiveSupervisor(String teacherId, String studentId);
    default boolean available() { return true; }
}
