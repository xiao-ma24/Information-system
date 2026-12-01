package com.ustb.logistics.module.auth;

import com.ustb.logistics.common.BizException;
import edu.campus.authclient.CampusUser;
import edu.campus.authclient.CampusUserContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.context.annotation.RequestScope;

@Service
@Profile("!standalone")
@RequestScope
public class CampusCurrentUserService implements CurrentUserService {
    private final PersonIdentityService identities;
    private CurrentUser user;

    CampusCurrentUserService(PersonIdentityService identities) {
        this.identities = identities;
    }

    @Override
    public CurrentUser current() {
        if (CampusUserContext.getOrNull() == null) {
            throw new BizException(401, "未登录或登录已过期，请重新登录");
        }
        CurrentUser current = currentOrNull();
        if (current == null) {
            throw new BizException(403, "统一账号未关联有效的后勤人员记录");
        }
        return current;
    }

    @Override
    public CurrentUser currentOrNull() {
        CampusUser campusUser = CampusUserContext.getOrNull();
        if (campusUser == null) {
            return null;
        }
        if (user == null) {
            // 核验接口的 user_id 是统一登录名，对应本模块的工号或学号。
            user = identities.findActive(campusUser.userId());
        }
        return user;
    }
}
