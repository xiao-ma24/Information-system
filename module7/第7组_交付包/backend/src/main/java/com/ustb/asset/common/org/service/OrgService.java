package com.ustb.asset.common.org.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;

/**
 * 部门关系服务
 * <p>
 * 用于判断「两位教职工是否属于同一二级单位」。
 * <p>
 * 部门是树形结构：
 * <pre>
 *   北京科技大学 (000000, dept_type=1 校级)
 *   ├── 经济管理学院 (010000, dept_type=2 学院)
 *   │   └── 经济管理学院信息管理系 (010100, dept_type=2)
 *   ├── 信息化建设与管理办公室 (020000, dept_type=3 机关)
 *   ├── 资产管理处 (030000, dept_type=3)
 *   └── ...
 * </pre>
 * <p>
 * 判定规则（本组采用「按学院换算」）：
 * 从当前部门往上找，找到第一个 <b>校级(1)</b> 或 <b>学院(2)</b> 的祖先即为该人的二级单位。
 * 因此「信息管理系」的老师换算到「经济管理学院」，
 * 两者视为同一单位，可以互相分配房间。
 * 机关部门（dept_type=3）归属校级，各机关之间互不相通。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrgService {

    private final JdbcTemplate jdbc;

    /** 部门信息 */
    public record Org(String orgId, String orgName, String parentId, Integer deptType) {
    }

    /** 缓存：orgId -> Org */
    private volatile Map<String, Org> cache = null;

    /** 全量加载部门表 */
    private Map<String, Org> loadAll() {
        Map<String, Org> map = new LinkedHashMap<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT org_id, dept_name, parent_id, dept_type FROM ast_organization")) {
            String id = String.valueOf(r.get("org_id"));
            map.put(id, new Org(
                    id,
                    String.valueOf(r.get("dept_name")),
                    r.get("parent_id") == null ? null : String.valueOf(r.get("parent_id")),
                    r.get("dept_type") == null ? null : ((Number) r.get("dept_type")).intValue()));
        }
        return map;
    }

    private Map<String, Org> all() {
        if (cache == null) {
            synchronized (this) {
                if (cache == null) {
                    cache = loadAll();
                }
            }
        }
        return cache;
    }

    /** 部门数据变更后调用，强制重新加载 */
    public void refresh() {
        cache = null;
    }

    /**
     * 取某个部门的二级单位（学院）编号。
     * <p>
     * 从该部门往上找，第一个 dept_type 为 1（校级）或 2（学院）的即为结果。
     * 若该部门本身就是学院，返回自己。
     */
    public String collegeOf(String orgId) {
        if (!StringUtils.hasText(orgId)) {
            return null;
        }
        Map<String, Org> map = all();
        String cur = orgId;
        Set<String> visited = new HashSet<>();

        while (cur != null && map.containsKey(cur) && visited.add(cur)) {
            Org o = map.get(cur);
            String parentId = o.parentId();

            // 到达根（无父节点）：说明这条链没有二级单位，返回自己
            if (parentId == null) {
                return o.orgId();
            }

            Org parent = map.get(parentId);
            // 父节点是校级(dept_type=1)：当前节点就是二级单位，返回它
            if (parent != null && parent.deptType() != null && parent.deptType() == 1) {
                return o.orgId();
            }

            cur = parentId;
        }
        return orgId;
    }

    /** 取二级单位名称 */
    public String collegeNameOf(String orgId) {
        String id = collegeOf(orgId);
        Org o = all().get(id);
        return o == null ? orgId : o.orgName();
    }

    /** 取部门本名 */
    public String nameOf(String orgId) {
        Org o = all().get(orgId);
        return o == null ? orgId : o.orgName();
    }

    /**
     * 判断两位教职工是否属于同一二级单位。
     */
    public boolean sameCollege(String orgIdA, String orgIdB) {
        String a = collegeOf(orgIdA);
        String b = collegeOf(orgIdB);
        return a != null && a.equals(b);
    }

    /**
     * 校验「房间能否分配给该人员」。
     *
     * @return 通过返回 null；不通过返回可读的拒绝原因
     */
    public String checkRoomOrg(String roomOrgId, String empOrgId) {
        if (!StringUtils.hasText(roomOrgId) || !StringUtils.hasText(empOrgId)) {
            return null;   // 数据缺失时不拦截，避免误伤
        }
        if (sameCollege(roomOrgId, empOrgId)) {
            return null;
        }
        return String.format("该房间归属「%s」，与人员所属单位「%s」不一致，不能跨部门分配",
                collegeNameOf(roomOrgId), collegeNameOf(empOrgId));
    }

    /** 列出所有二级单位，供前端下拉框使用（直接查库，避免缓存导致新增学院不出现） */
    public List<Map<String, Object>> listColleges() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT org_id, dept_name FROM ast_organization " +
                "WHERE dept_type = 2 AND org_status = '1' ORDER BY org_id")) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("orgId", String.valueOf(r.get("org_id")));
            m.put("orgName", String.valueOf(r.get("dept_name")));
            out.add(m);
        }
        return out;
    }

    /**
     * 列出某个部门及其所有下级的 org_id。
     * <p>
     * 用于按二级单位筛选房间：
     * 选中「经济管理学院」时，要连同「信息管理系」一起查出来。
     */
    public List<String> allOrgIdsUnder(String orgId) {
        if (!StringUtils.hasText(orgId)) {
            return new ArrayList<>();
        }
        Map<String, Org> map = all();
        List<String> result = new ArrayList<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(orgId);

        while (!queue.isEmpty()) {
            String cur = queue.poll();
            if (!map.containsKey(cur) || result.contains(cur)) {
                continue;
            }
            result.add(cur);
            // 找出所有 parent_id = cur 的子部门
            for (Org o : map.values()) {
                if (cur.equals(o.parentId()) && !result.contains(o.orgId())) {
                    queue.add(o.orgId());
                }
            }
        }
        return result;
    }

    /**
     * 列出某个「人员工号」可分配的房间所属 org_id 集合。
     * <p>
     * 规则：该人员所在二级单位（学院）及其下所有子部门。
     */
    public List<String> allocatableOrgIds(String empId) {
        String empOrgId = jdbc.query(
                "SELECT org_id FROM ast_employee WHERE emp_id = ?",
                rs -> rs.next() ? rs.getString(1) : null, empId);
        if (!StringUtils.hasText(empOrgId)) {
            return new ArrayList<>();
        }
        return allOrgIdsUnder(collegeOf(empOrgId));
    }

    /**
     * 查询某房间可分配的人员范围：房间归属的二级单位，及其下属部门的在职人员。
     */
    public Map<String, Object> roomScope(String roomId) {
        String roomOrgId = jdbc.query(
                "SELECT org_id FROM aca_room WHERE room_id = ?",
                rs -> rs.next() ? rs.getString(1) : null, roomId);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("roomId", roomId);
        if (!StringUtils.hasText(roomOrgId)) {
            m.put("collegeName", "-");
            m.put("empIds", new ArrayList<String>());
            return m;
        }

        String collegeId = collegeOf(roomOrgId);
        m.put("collegeId", collegeId);
        m.put("collegeName", nameOf(collegeId));

        List<String> orgIds = allOrgIdsUnder(collegeId);
        if (orgIds.isEmpty()) {
            m.put("empIds", new ArrayList<String>());
            return m;
        }

        String inClause = String.join(",", Collections.nCopies(orgIds.size(), "?"));
        List<String> empIds = jdbc.queryForList(
                "SELECT emp_id FROM ast_employee WHERE employee_status = '1' AND org_id IN (" + inClause + ")",
                String.class, orgIds.toArray());
        m.put("empIds", empIds);
        return m;
    }
}