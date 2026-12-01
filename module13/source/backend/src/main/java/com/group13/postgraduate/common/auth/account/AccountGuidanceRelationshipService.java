package com.group13.postgraduate.common.auth.account;

import com.group13.postgraduate.common.auth.GuidanceRelationshipService;
import com.group13.postgraduate.common.auth.ConfirmedSupervisorSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("auth-mysql")
public class AccountGuidanceRelationshipService implements GuidanceRelationshipService {
    private final AccountStore accounts;
    private final ObjectProvider<ConfirmedSupervisorSource> confirmed;
    public AccountGuidanceRelationshipService(AccountStore accounts, ObjectProvider<ConfirmedSupervisorSource> confirmed) {
        this.accounts = accounts; this.confirmed = confirmed;
    }
    public boolean isActiveSupervisor(String teacherId, String studentId) {
        var source = confirmed.getIfAvailable();
        if (source != null) {
            var selected = source.findForStudent(studentId);
            if (selected.isPresent()) return selected.get().equals(teacherId);
        }
        return accounts.isActiveSupervisor(teacherId, studentId);
    }
}
