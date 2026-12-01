package com.m05.finance.auth;

import com.m05.finance.common.ApiException;
import org.springframework.stereotype.Component;

@Component
public class AuthSupport {

    private final CurrentUserService currentUserService;

    public AuthSupport(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    public CurrentUser require() {
        CurrentUser user = currentUserService.current();
        if (user == null) {
            throw ApiException.unauthorized();
        }
        return user;
    }

    public CurrentUser require(String perm) {
        CurrentUser user = require();
        if (!user.perms().contains(perm)) {
            throw ApiException.forbidden("当前身份没有 " + perm + " 权限");
        }
        return user;
    }

    /** 多个权限满足其一即可，用于同一列表对不同角色开放查询。 */
    public CurrentUser requireAny(String... perms) {
        CurrentUser user = require();
        for (String perm : perms) {
            if (user.perms().contains(perm)) {
                return user;
            }
        }
        throw ApiException.forbidden("当前身份没有访问该功能的权限");
    }
}
