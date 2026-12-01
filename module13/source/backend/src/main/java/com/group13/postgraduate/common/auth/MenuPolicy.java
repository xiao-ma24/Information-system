package com.group13.postgraduate.common.auth;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 依据已确认的三端权限表；菜单可见性不能代替业务接口的授权检查。 */
@Service
public class MenuPolicy {
    public record Menu(String name, List<String> services) {}

    public List<Menu> menus(CurrentUser user) {
        var result = new ArrayList<Menu>();
        result.add(new Menu("home", List.of()));
        if (allowed(user, BusinessModule.M1)) result.add(new Menu("training", List.of(
                "supervisor", "plan", "proposal", "midterm", "activities", "practice", "progress")));
        if (allowed(user, BusinessModule.M2)) result.add(new Menu("degree", List.of(
                "review", "pre-defense", "defense", "evaluation", "grant")));
        if (allowed(user, BusinessModule.M3)) result.add(new Menu("awards", user.role() == Role.TEACHER
                ? List.of("scholarship", "assistantships")
                : List.of("scholarship", "honors", "stipend", "assistantships", "other")));
        if (user.role() == Role.ADMIN && allowed(user, BusinessModule.M4))
            result.add(new Menu("admission", List.of("qualification", "masters", "doctoral", "results", "registration", "handover")));
        return List.copyOf(result);
    }

    private boolean allowed(CurrentUser user, BusinessModule module) {
        return user.role() != Role.ADMIN || user.managementScopes().stream().anyMatch(s -> s.module() == module);
    }
}
