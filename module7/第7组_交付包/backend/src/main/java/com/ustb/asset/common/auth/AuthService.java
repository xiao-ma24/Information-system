package com.ustb.asset.common.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ustb.asset.common.auth.entity.SysAccount;
import com.ustb.asset.common.auth.mapper.SysAccountMapper;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module_person.entity.Employee;
import com.ustb.asset.module_person.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录认证服务
 * <p>
 * 权限模型（简化版，适合课程演示）：
 * <ul>
 *   <li><b>管理人员</b>（role_id 1 系统管理员 / 2 空间资产管理员 / 3 部门管理员 / 5 财务人员）
 *       可查看全部数据、审核各类申请</li>
 *   <li><b>普通教师</b>（role_id 4 教职工）
 *       只能查看自己的资产与欠费、提交申请，无审核权限</li>
 * </ul>
 * <p>
 * 密码存储：SHA256(盐 + 明文)，盐值见 {@link #SALT}。
 * 会话：内存 Map，token 有效期 12 小时。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /** 密码盐值 */
    public static final String SALT = "USTB@2026";

    /** 会话有效期（小时） */
    private static final long SESSION_HOURS = 12;

    /** 管理人员角色 */
    private static final Set<Long> MANAGER_ROLES = Set.of(1L, 2L, 3L, 5L);

    /** 权限点 */
    public static final String PERM_VIEW_ALL = "view:all";       // 查看全部数据
    public static final String PERM_AUDIT = "audit";             // 审核申请
    public static final String PERM_SELF = "view:self";          // 查看本人数据
    public static final String PERM_APPLY = "apply";             // 提交申请

    private final SysAccountMapper accountMapper;
    private final EmployeeMapper employeeMapper;
    private final JdbcTemplate jdbcTemplate;

    /** token -> 登录信息 */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    /** 会话记录 */
    private record Session(LoginUserInfo user, LocalDateTime expireAt) {
    }

    // ========================================================================
    //  登录 / 登出
    // ========================================================================

    /**
     * 登录。
     *
     * @param empId    工号
     * @param password 明文密码
     * @return 含 token 与用户信息的登录结果
     */
    public Map<String, Object> login(String empId, String password) {
        if (!StringUtils.hasText(empId) || !StringUtils.hasText(password)) {
            throw new BusinessException("请输入工号和密码");
        }

        String id = empId.trim();
        SysAccount account = accountMapper.selectOne(
                new LambdaQueryWrapper<SysAccount>().eq(SysAccount::getEmpId, id));

        if (account == null) {
            throw new BusinessException("工号或密码错误");
        }
        if (!"1".equals(account.getAccountStatus())) {
            throw new BusinessException("该账号已被停用，请联系管理员");
        }
        if (!hash(password).equals(account.getPassword())) {
            throw new BusinessException("工号或密码错误");
        }

        Employee emp = employeeMapper.selectById(id);
        if (emp == null) {
            throw new BusinessException("人员信息不存在，请联系管理员");
        }
        if (!"1".equals(emp.getEmployeeStatus())) {
            throw new BusinessException("该人员已离职，无法登录");
        }

        LoginUserInfo user = userInfo(emp);

        // 生成 token
        String token = UUID.randomUUID().toString().replace("-", "");
        sessions.put(token, new Session(user, LocalDateTime.now().plusHours(SESSION_HOURS)));

        account.setLastLogin(LocalDateTime.now());
        accountMapper.updateById(account);
        log.info("登录成功 empId={} name={} role={} manager={}",
                user.empId(), user.empName(), user.roleName(), user.isManager());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("token", token);
        out.put("empId", user.empId());
        out.put("empName", user.empName());
        out.put("orgId", user.orgId());
        out.put("orgName", user.orgName());
        out.put("title", user.title());
        out.put("roleId", user.roleId());
        out.put("roleName", user.roleName());
        out.put("isManager", user.isManager());
        out.put("permissions", user.permissions());
        return out;
    }

    public LoginUserInfo resolveCampusEmployee(String empId) {
        Employee emp = employeeMapper.selectById(empId);
        return emp != null && "1".equals(emp.getEmployeeStatus()) ? userInfo(emp) : null;
    }

    private LoginUserInfo userInfo(Employee emp) {
        String roleName = queryRoleName(emp.getRoleId());
        String orgName = queryOrgName(emp.getOrgId());
        boolean isManager = emp.getRoleId() != null && MANAGER_ROLES.contains(emp.getRoleId());

        List<String> perms = new ArrayList<>();
        if (isManager) {
            perms.add(PERM_VIEW_ALL);
            perms.add(PERM_AUDIT);
        }
        perms.add(PERM_SELF);
        perms.add(PERM_APPLY);

        return new LoginUserInfo(
                emp.getEmpId(), emp.getEmpName(), emp.getOrgId(), orgName,
                emp.getEmployeeTitle(), emp.getRoleId(), roleName, isManager, perms);

    }

    /** 登出 */
    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
            log.info("登出 token={}", token.substring(0, Math.min(8, token.length())));
        }
    }

    /** 根据 token 取会话，过期自动清理 */
    public LoginUserInfo getSession(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        Session s = sessions.get(token);
        if (s == null) {
            return null;
        }
        if (s.expireAt().isBefore(LocalDateTime.now())) {
            sessions.remove(token);
            return null;
        }
        return s.user();
    }

    /** 修改密码 */
    public void changePassword(String empId, String oldPwd, String newPwd) {
        SysAccount account = accountMapper.selectOne(
                new LambdaQueryWrapper<SysAccount>().eq(SysAccount::getEmpId, empId));
        if (account == null) {
            throw new BusinessException("账号不存在");
        }
        if (!hash(oldPwd).equals(account.getPassword())) {
            throw new BusinessException("原密码错误");
        }
        if (!StringUtils.hasText(newPwd) || newPwd.length() < 6) {
            throw new BusinessException("新密码至少 6 位");
        }
        account.setPassword(hash(newPwd));
        accountMapper.updateById(account);
        log.info("修改密码成功 empId={}", empId);
    }

    // ========================================================================
    //  工具
    // ========================================================================

    /** SHA256 加盐哈希 */
    public static String hash(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((SALT + raw).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("密码加密失败", e);
        }
    }

    private String queryRoleName(Long roleId) {
        if (roleId == null) {
            return "未分配";
        }
        try {
            List<String> r = jdbcTemplate.queryForList(
                    "SELECT role_name FROM ast_role WHERE role_id = ?", String.class, roleId);
            return r.isEmpty() ? "未分配" : r.get(0);
        } catch (Exception e) {
            return "未分配";
        }
    }

    private String queryOrgName(String orgId) {
        if (!StringUtils.hasText(orgId)) {
            return "-";
        }
        try {
            List<String> r = jdbcTemplate.queryForList(
                    "SELECT dept_name FROM ast_organization WHERE org_id = ?", String.class, orgId);
            return r.isEmpty() ? orgId : r.get(0);
        } catch (Exception e) {
            return orgId;
        }
    }
}
