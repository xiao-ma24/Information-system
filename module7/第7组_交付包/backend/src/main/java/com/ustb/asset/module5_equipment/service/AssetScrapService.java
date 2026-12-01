package com.ustb.asset.module5_equipment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ustb.asset.common.auth.LoginContext;
import com.ustb.asset.common.auth.LoginUserInfo;
import com.ustb.asset.common.auth.Permission;
import com.ustb.asset.common.exception.BusinessException;
import com.ustb.asset.module4_venue.entity.Asset;
import com.ustb.asset.module5_equipment.entity.AssetBorrow;
import com.ustb.asset.module5_equipment.entity.AssetScrap;
import com.ustb.asset.module5_equipment.mapper.AssetBorrowMapper;
import com.ustb.asset.module4_venue.mapper.AssetMapper;
import com.ustb.asset.module5_equipment.mapper.AssetScrapMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 资产报废服务
 * <p>
 * 流程：申请报废 → 管理审批 → 通过后资产状态置为「报废」。
 * <p>
 * 明确不做的（按需求简化）：
 * <ul>
 *   <li>不计折旧率</li>
 *   <li>不算损耗</li>
 *   <li>不评估残值</li>
 * </ul>
 * 只保证流程合规：申请有原因、审批有意见、借出中的设备不能报废。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssetScrapService {

    private final AssetScrapMapper scrapMapper;
    private final AssetMapper assetMapper;
    private final AssetBorrowMapper borrowMapper;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    /** 状态文本 */
    private static final Map<String, String> STATUS_TEXT = Map.of(
            "0", "待审核",
            "1", "已通过",
            "2", "已驳回");

    // ========================================================================
    //  申请报废
    // ========================================================================

    /**
     * 提交报废申请。
     *
     * @param assetId 资产编号
     * @param reason  报废原因（必填，至少 5 个字）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> apply(String assetId, String reason) {
        LoginUserInfo login = Permission.requireLogin();

        // 报废申请只能由设备使用人提出，管理人员只负责审批
        if (login.isManager()) {
            throw new BusinessException("报废申请应由设备使用人提出，管理人员负责审批，不能自行申请");
        }

        if (!StringUtils.hasText(assetId)) {
            throw new BusinessException("请选择要报废的资产");
        }
        if (!StringUtils.hasText(reason) || reason.trim().length() < 5) {
            throw new BusinessException("请填写报废原因（至少 5 个字）");
        }

        Asset asset = assetMapper.selectById(assetId);
        if (asset == null) {
            throw new BusinessException("资产不存在：" + assetId);
        }

        // 只能申请自己名下或本部门在用的资产
        String custodian = asset.getCustodianEmpId();
        boolean isMine = login.empId().equals(custodian);
        if (!isMine) {
            // 不是本人名下：退一步检查是不是本人借用过、或与本人在同一房间的资产
            Long borrowCount = borrowMapper.selectCount(new LambdaQueryWrapper<AssetBorrow>()
                    .eq(AssetBorrow::getAssetId, assetId)
                    .eq(AssetBorrow::getEmpId, login.empId()));
            Long roomCount = assetInEmpRoom(login.empId(), assetId);
            boolean related = (borrowCount != null && borrowCount > 0)
                    || (roomCount != null && roomCount > 0);
            if (!related) {
                throw new BusinessException("只能申请报废本人保管、借用过、或与本人同办公室的资产");
            }
        }

        // ---- 前置校验 ----
        String status = asset.getAssetStatus();

        if ("3".equals(status)) {
            throw new BusinessException("「" + asset.getAssetName() + "」已报废，无需重复申请");
        }
        if ("4".equals(status)) {
            throw new BusinessException("「" + asset.getAssetName() + "」当前处于借出状态，请先归还再申请报废");
        }

        // 是否还有未归还的借用记录
        Long pending = borrowMapper.selectCount(new LambdaQueryWrapper<AssetBorrow>()
                .eq(AssetBorrow::getAssetId, assetId)
                .in(AssetBorrow::getAuditStatus, "0", "1", "2")
                .isNull(AssetBorrow::getReturnDate));
        if (pending != null && pending > 0) {
            throw new BusinessException("「" + asset.getAssetName()
                    + "」存在未归还的借用记录，请先办理归还");
        }

        // 是否已有待审核的报废申请
        Long applying = scrapMapper.selectCount(new LambdaQueryWrapper<AssetScrap>()
                .eq(AssetScrap::getAssetId, assetId)
                .eq(AssetScrap::getAuditStatus, "0"));
        if (applying != null && applying > 0) {
            throw new BusinessException("「" + asset.getAssetName() + "」已有待审核的报废申请，请勿重复提交");
        }

        // ---- 写入申请 ----
        AssetScrap s = new AssetScrap();
        s.setAssetId(assetId);
        s.setApplyEmpId(login.empId());
        s.setApplyTime(LocalDateTime.now());
        s.setScrapReason(reason.trim());
        s.setAuditStatus("0");
        scrapMapper.insert(s);

        log.info("报废申请已提交 assetId={} 申请人={} reason={}", assetId, login.empId(), reason);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("scrapId", s.getScrapId());
        out.put("assetId", assetId);
        out.put("assetName", asset.getAssetName());
        out.put("status", "待审核");
        out.put("message", "报废申请已提交，等待管理人员审批");
        return out;
    }

    // ========================================================================
    //  审批报废
    // ========================================================================

    /**
     * 审批报废申请。
     *
     * @param scrapId 报废记录编号
     * @param pass    true 通过 / false 驳回
     * @param opinion 审批意见（驳回必填）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> audit(Long scrapId, boolean pass, String opinion) {
        LoginUserInfo login = Permission.checkManager();

        AssetScrap s = scrapMapper.selectById(scrapId);
        if (s == null) {
            throw new BusinessException("报废申请不存在：" + scrapId);
        }
        if (!"0".equals(s.getAuditStatus())) {
            throw new BusinessException("该申请已处理（" + STATUS_TEXT.getOrDefault(s.getAuditStatus(), "未知") + "），请勿重复操作");
        }
        if (!pass && (!StringUtils.hasText(opinion) || opinion.trim().length() < 2)) {
            throw new BusinessException("驳回时必须填写审批意见");
        }

        // 审批人不能是申请人本人（回避）
        if (login.empId().equals(s.getApplyEmpId())) {
            throw new BusinessException("不能审批本人提交的报废申请，请由其他管理人员处理");
        }

        Asset asset = assetMapper.selectById(s.getAssetId());
        if (asset == null) {
            throw new BusinessException("关联的资产不存在");
        }

        if (pass) {
            // 通过前再确认一次：借款必须已归还
            String status = asset.getAssetStatus();
            if ("4".equals(status)) {
                throw new BusinessException("该资产当前处于借出状态，无法报废，请先办理归还");
            }
            if ("3".equals(status)) {
                throw new BusinessException("该资产已是报废状态，无需再次审批");
            }
            // 置为报废
            asset.setAssetStatus("3");
            assetMapper.updateById(asset);
            s.setAuditStatus("1");
        } else {
            s.setAuditStatus("2");
        }

        s.setAuditorId(login.empId());
        s.setAuditTime(LocalDateTime.now());
        s.setAuditOpinion(opinion == null ? null : opinion.trim());
        scrapMapper.updateById(s);

        log.info("报废审批 scrapId={} assetId={} 结果={} 审批人={}",
                scrapId, s.getAssetId(), pass ? "通过" : "驳回", login.empId());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("scrapId", scrapId);
        out.put("result", pass ? "已通过" : "已驳回");
        out.put("assetStatus", asset.getAssetStatus());
        out.put("message", pass
                ? "已批准报废，「" + asset.getAssetName() + "」状态已更新为报废"
                : "已驳回报废申请");
        return out;
    }

    // ========================================================================
    //  查询
    // ========================================================================

    /**
     * 报废记录分页查询。
     *
     * @param auditStatus 审核状态过滤（可空）
     * @param keyword     资产名称/编号模糊搜索（可空）
     */
    public Map<String, Object> page(String auditStatus, String keyword,
                                    Integer pageNum, Integer pageSize) {
        Permission.requireLogin();

        LambdaQueryWrapper<AssetScrap> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(auditStatus)) {
            w.eq(AssetScrap::getAuditStatus, auditStatus);
        }
        // 关键字要先查资产表拿 id
        if (StringUtils.hasText(keyword)) {
            List<Asset> matched = assetMapper.selectList(new LambdaQueryWrapper<Asset>()
                    .like(Asset::getAssetName, keyword)
                    .or().like(Asset::getAssetNo, keyword));
            List<String> ids = new ArrayList<>();
            for (Asset a : matched) {
                ids.add(a.getAssetId());
            }
            if (ids.isEmpty()) {
                Map<String, Object> empty = new LinkedHashMap<>();
                empty.put("total", 0);
                empty.put("records", new ArrayList<>());
                return empty;
            }
            w.in(AssetScrap::getAssetId, ids);
        }
        w.orderByDesc(AssetScrap::getScrapId);

        Page<AssetScrap> p = new Page<>(pageNum == null ? 1 : pageNum,
                pageSize == null ? 20 : pageSize);
        Page<AssetScrap> res = scrapMapper.selectPage(p, w);

        // 补资产与人员信息
        Map<String, Asset> assetMap = new HashMap<>();
        for (Asset a : assetMapper.selectList(null)) {
            assetMap.put(a.getAssetId(), a);
        }
        Map<String, String> empMap = queryEmpNames();

        List<Map<String, Object>> rows = new ArrayList<>();
        for (AssetScrap s : res.getRecords()) {
            Asset a = assetMap.get(s.getAssetId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("scrapId", s.getScrapId());
            m.put("assetId", s.getAssetId());
            m.put("assetName", a == null ? "-" : a.getAssetName());
            m.put("assetNo", a == null ? "-" : a.getAssetNo());
            m.put("origValue", a == null ? null : a.getOrigValue());
            m.put("assetStatus", a == null ? "-" : a.getAssetStatus());
            m.put("assetStatusText", assetStatusText(a == null ? null : a.getAssetStatus()));
            m.put("applyEmpId", s.getApplyEmpId());
            m.put("applyEmpName", empMap.getOrDefault(s.getApplyEmpId(), s.getApplyEmpId()));
            m.put("applyTime", s.getApplyTime());
            m.put("scrapReason", s.getScrapReason());
            m.put("auditStatus", s.getAuditStatus());
            m.put("auditStatusText", STATUS_TEXT.getOrDefault(s.getAuditStatus(), "未知"));
            m.put("auditorId", s.getAuditorId());
            m.put("auditorName", s.getAuditorId() == null ? null
                    : empMap.getOrDefault(s.getAuditorId(), s.getAuditorId()));
            m.put("auditTime", s.getAuditTime());
            m.put("auditOpinion", s.getAuditOpinion());
            rows.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", res.getTotal());
        out.put("pages", res.getPages());
        out.put("records", rows);
        return out;
    }

    /** 我提交的报废申请 */
    public Map<String, Object> myScraps(Integer pageNum, Integer pageSize) {
        LoginUserInfo login = Permission.requireLogin();

        Page<AssetScrap> p = new Page<>(pageNum == null ? 1 : pageNum,
                pageSize == null ? 20 : pageSize);
        Page<AssetScrap> res = scrapMapper.selectPage(p,
                new LambdaQueryWrapper<AssetScrap>()
                        .eq(AssetScrap::getApplyEmpId, login.empId())
                        .orderByDesc(AssetScrap::getScrapId));

        Map<String, Asset> assetMap = new HashMap<>();
        for (Asset a : assetMapper.selectList(null)) {
            assetMap.put(a.getAssetId(), a);
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (AssetScrap s : res.getRecords()) {
            Asset a = assetMap.get(s.getAssetId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("scrapId", s.getScrapId());
            m.put("assetId", s.getAssetId());
            m.put("assetName", a == null ? "-" : a.getAssetName());
            m.put("assetNo", a == null ? "-" : a.getAssetNo());
            m.put("origValue", a == null ? null : a.getOrigValue());
            m.put("applyTime", s.getApplyTime());
            m.put("scrapReason", s.getScrapReason());
            m.put("auditStatus", s.getAuditStatus());
            m.put("auditStatusText", STATUS_TEXT.getOrDefault(s.getAuditStatus(), "未知"));
            m.put("auditTime", s.getAuditTime());
            m.put("auditOpinion", s.getAuditOpinion());
            rows.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", res.getTotal());
        out.put("records", rows);
        return out;
    }

    /** 报废统计 */
    public Map<String, Object> stat() {
        Permission.requireLogin();

        long pending = scrapMapper.selectCount(new LambdaQueryWrapper<AssetScrap>()
                .eq(AssetScrap::getAuditStatus, "0"));
        long passed = scrapMapper.selectCount(new LambdaQueryWrapper<AssetScrap>()
                .eq(AssetScrap::getAuditStatus, "1"));
        long rejected = scrapMapper.selectCount(new LambdaQueryWrapper<AssetScrap>()
                .eq(AssetScrap::getAuditStatus, "2"));
        long scrapped = assetMapper.selectCount(new LambdaQueryWrapper<Asset>()
                .eq(Asset::getAssetStatus, "3"));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pending", pending);
        m.put("passed", passed);
        m.put("rejected", rejected);
        m.put("scrappedAssets", scrapped);
        return m;
    }

    /**
     * 可申请报废的资产列表。
     * <p>
     * 管理员：返回全部在用/闲置资产；
     * 普通教师：只返回与其本人相关的资产（本人保管、借用过、或同办公室）。
     * 两种情况都排除：有未归还借用的、已有待审核申请在流程中的。
     */
    public List<Map<String, Object>> scrapableAssets(String keyword) {
        LoginUserInfo login = Permission.requireLogin();
        boolean manager = login.isManager();

        LambdaQueryWrapper<Asset> w = new LambdaQueryWrapper<>();
        w.in(Asset::getAssetStatus, "1", "2");   // 在用、闲置
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(Asset::getAssetName, keyword)
                    .or().like(Asset::getAssetNo, keyword));
        }
        w.orderByAsc(Asset::getAssetNo);

        List<Map<String, Object>> out = new ArrayList<>();
        for (Asset a : assetMapper.selectList(w)) {
            // 普通教师：只保留与自己相关的资产
            if (!manager && !isRelated(login.empId(), a)) {
                continue;
            }
            // 排除有未归还借用的
            Long pending = borrowMapper.selectCount(new LambdaQueryWrapper<AssetBorrow>()
                    .eq(AssetBorrow::getAssetId, a.getAssetId())
                    .in(AssetBorrow::getBorrowStatus, "1", "2", "3")
                    .isNull(AssetBorrow::getReturnDate));
            if (pending != null && pending > 0) {
                continue;
            }
            // 排除已有待审核报废申请的
            Long applying = scrapMapper.selectCount(new LambdaQueryWrapper<AssetScrap>()
                    .eq(AssetScrap::getAssetId, a.getAssetId())
                    .eq(AssetScrap::getAuditStatus, "0"));
            if (applying != null && applying > 0) {
                continue;
            }

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("assetId", a.getAssetId());
            m.put("assetNo", a.getAssetNo());
            m.put("assetName", a.getAssetName());
            m.put("assetCategory", a.getAssetCategory());
            m.put("origValue", a.getOrigValue());
            m.put("purchaseDate", a.getPurchaseDate());
            m.put("assetStatus", a.getAssetStatus());
            m.put("assetStatusText", assetStatusText(a.getAssetStatus()));
            out.add(m);
        }
        return out;
    }

    /**
     * 资产是否与某人相关：本人保管、本人借用过、或与本人在同一房间。
     */
    private boolean isRelated(String empId, Asset a) {
        if (empId.equals(a.getCustodianEmpId())) {
            return true;
        }
        Long borrowCount = borrowMapper.selectCount(new LambdaQueryWrapper<AssetBorrow>()
                .eq(AssetBorrow::getAssetId, a.getAssetId())
                .eq(AssetBorrow::getEmpId, empId));
        if (borrowCount != null && borrowCount > 0) {
            return true;
        }
        Long roomCount = assetInEmpRoom(empId, a.getAssetId());
        return roomCount != null && roomCount > 0;
    }

    // ========================================================================

    private String assetStatusText(String s) {
        if (s == null) return "-";
        return switch (s) {
            case "1" -> "在用";
            case "2" -> "闲置";
            case "3" -> "报废";
            case "4" -> "借出";
            default -> s;
        };
    }

    /**
     * 判断资产是否与某人处在同一房间。
     * <p>
     * 用途：普通教师申请报废时，除了本人保管的资产，
     * 也允许申请与本人在同一办公室的资产（比如共用的桌子、柜子）。
     *
     * @return 命中条数（>0 表示在同一房间）
     */
    private Long assetInEmpRoom(String empId, String assetId) {
        try {
            Long n = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ast_asset a "
                            + "JOIN ast_space_usage u ON u.room_id = a.room_id AND u.end_date IS NULL "
                            + "WHERE a.asset_id = ? AND u.emp_id = ?",
                    Long.class, assetId, empId);
            return n == null ? 0L : n;
        } catch (Exception e) {
            log.warn("查询资产房间归属失败 assetId={}", assetId, e);
            return 0L;
        }
    }

    private Map<String, String> queryEmpNames() {
        Map<String, String> map = new HashMap<>();
        try {
            for (Map<String, Object> r : jdbc.queryForList(
                    "SELECT emp_id, emp_name FROM ast_employee")) {
                map.put(String.valueOf(r.get("emp_id")), String.valueOf(r.get("emp_name")));
            }
        } catch (Exception e) {
            log.warn("查询人员姓名失败，将显示工号", e);
        }
        return map;
    }
}