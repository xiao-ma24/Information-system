package com.m05.finance.auth;

import com.m05.finance.common.ApiException;
import com.m05.finance.repo.FinanceRepository;
import edu.campus.authclient.CampusUserContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.context.annotation.RequestScope;

@Service
@Profile("campus")
@RequestScope
public class CampusCurrentUserService implements CurrentUserService {
    private final FinanceRepository repository;
    private CurrentUser currentUser;

    public CampusCurrentUserService(FinanceRepository repository) {
        this.repository = repository;
    }

    @Override
    public CurrentUser current() {
        if (currentUser != null) {
            return currentUser;
        }
        var campus = CampusUserContext.getOrNull();
        if (campus == null) {
            return null;
        }
        var user = repository.findUser(campus.userId());
        if (user == null || !campus.userId().equals(user.username()) || user.perms().isEmpty()) {
            throw ApiException.forbidden("当前统一账号未分配财务岗位");
        }
        if ("dept".equals(user.roleCode()) && (user.dept() == null || user.dept().isBlank())) {
            throw ApiException.forbidden("财务部门负责人尚未关联机构");
        }
        String businessId = campus.businessId();
        if (businessId != null && !businessId.isBlank() && !businessId.equals(user.no())) {
            throw ApiException.forbidden("统一账号与财务档案的业务编号不一致");
        }
        currentUser = CurrentUser.from(user);
        return currentUser;
    }
}
