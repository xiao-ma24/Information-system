package com.group13.postgraduate.common.auth;

import java.util.List;
import java.util.Set;
import com.group13.postgraduate.common.auth.account.AccountProfile;

public record SessionUserView(String userId, Role role, String businessId, Set<Permission> permissions,
        Set<ManagementScope> managementScopes, AccountProfile profile, List<MenuPolicy.Menu> menus, boolean demoSwitchEnabled) {
    public static SessionUserView of(CurrentUser user, AccountProfile profile, MenuPolicy menus, boolean demoSwitchEnabled) {
        return new SessionUserView(user.userId(), user.role(), user.businessId(), user.permissions(),
                user.managementScopes(), profile, menus.menus(user), demoSwitchEnabled);
    }
}
