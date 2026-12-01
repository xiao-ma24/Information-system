package com.ustb.asset.common.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ustb.asset.common.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.List;

/**
 * 管理功能拦截器
 * <p>
 * 前端虽然按角色隐藏了菜单，但接口是可以被直接调用的。
 * 本拦截器在服务端兜底：非管理人员访问管理类接口直接返回 403。
 * <p>
 * 放行的接口（普通教师也能用）：
 * <ul>
 *   <li>/api/auth/**      登录、登出、当前用户、改密码</li>
 *   <li>/api/selfcheck/** 自审查预检（只读）</li>
 *   <li>/api/org/**       部门信息（只读，前端下拉框要用）</li>
 *   <li>/api/my-apply/**  我的申请（内部已按角色过滤数据）</li>
 *   <li>/api/asset/personal/** 个人资产（内部已校验只能查本人）</li>
 *   <li>/api/audit/**     审核中心（内部已校验）</li>
 * </ul>
 * <p>
 * 其余管理类路径一律要求 isManager = true。
 */
@Component
@RequiredArgsConstructor
public class ManagerAuthInterceptor implements HandlerInterceptor {

    private final ObjectMapper objectMapper;

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    /** 普通教师也能访问的路径 */
    private static final List<String> ALLOWED = Arrays.asList(
            "/api/auth/**",
            "/api/selfcheck/**",
            "/api/org/**",
            "/api/my-apply/**",
            "/api/asset/personal/**",
            "/api/audit/**",          // 内部有 Permission.checkManager()
            "/api/health",
            // 教师提交申请用：只放行"提交"这一个动作，查询和审核仍需管理员
            "/api/venue/borrow",
            "/api/equipment/borrow",
            // 报废：设备使用人申请，管理人员审批。
            // apply 和 scrapable 教师可用，page/stat/audit 仍需管理员。
            "/api/equipment/scrap/apply",
            "/api/equipment/scrap/scrapable",
            // 教师查看自己提交的报废记录
            "/api/equipment/scrap/mine"
    );

    /** 需要管理人员权限的路径前缀 */
    private static final List<String> MANAGER_ONLY = Arrays.asList(
            "/api/person/**",         // 人员管理
            "/api/job/**",            // 办公工位
            "/api/office/**",         // 办公用房
            "/api/dashboard/**",      // 周转住房工作台
            "/api/spaces/**",         // 周转住房房源
            "/api/prices/**",         // 房屋计价
            "/api/tiers/**",          // 租金档位
            "/api/leases/**",         // 租约
            "/api/bills/**",          // 租金账单
            "/api/waitlist/**",       // 轮候队列
            "/api/talent/**",         // 人才资格（核验接口内部另有权校验）
            "/api/employees/**",      // 教职工档案（周转住房模块用）
            "/api/venue/**",          // 教学场地
            "/api/equipment/**"       // 设备资产
    );

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String path = request.getRequestURI();

        // 白名单直接放行
        for (String pattern : ALLOWED) {
            if (MATCHER.match(pattern, path)) {
                return true;
            }
        }

        // 是否命中管理路径
        boolean isManagerPath = false;
        for (String pattern : MANAGER_ONLY) {
            if (MATCHER.match(pattern, path)) {
                isManagerPath = true;
                break;
            }
        }
        if (!isManagerPath) {
            return true;   // 不在管理范围，交给其他拦截器
        }

        LoginUserInfo user = LoginContext.get();
        if (user == null) {
            // 登录拦截器应该已经拦下了，这里兜底
            writeJson(response, 401, "请先登录");
            return false;
        }
        if (!user.isManager()) {
            writeJson(response, 403, "权限不足：该功能仅限资产管理人员使用");
            return false;
        }
        return true;
    }

    private void writeJson(HttpServletResponse response, int code, String msg) throws Exception {
        response.setStatus(200);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, msg)));
    }
}